package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldFortressWallData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray
)

/**
 * Procedural 3D builder for the Aurelia Royal Citadel Perimeter Fortress Wall ("아우렐리아 왕립 외성벽")
 * enclosing the locked central village (±72 x ±62), its 4 immediate suburbs, and all 25 surrounding
 * Anno 1800 buildings & estates.
 *
 * Uses the exact 11-float indexed WorldMatChunk (MatId PBR textures) + 5-float ground shadow format
 * matching AnnoVillageBuilder & WorldTerrainZonesBuilder.
 *
 * Strictly obeys all 4 construction rules via [WorldGeography.citadelWallPlan]:
 *  1. Mudflat crossings: builds directly ON TOP of mudflats with extra-deep battered stone footings
 *     and dark oak timber piling cribbing seated into the mud.
 *  2. Forest crossings: cuts straight through the woodland (trees cleared via isNearCitadelWall).
 *  3. Water crossings: ZERO masonry over water — terminates cleanly at each dry shoreline with a
 *     monumental fortified Water-Abutment Bastion Tower and resumes across the water on the far bank.
 *  4. Iron Mines & Stone Quarries: cleanly routed around them by the detour solver.
 */
object WorldFortressWallBuilder {

    private const val VERTEX_FLOATS = WorldSettlementBuilder.VERTEX_FLOATS
    private const val TWO_PI = (PI * 2.0).toFloat()
    private val SRGB_TO_LIN_LUT = FloatArray(257) { i -> (i / 256f).pow(2.2f) }

    private fun lin(c: Float): Float {
        if (c <= 0f) return 0f
        if (c >= 1f) return 1f
        val f = c * 256f
        val i = f.toInt()
        val v0 = SRGB_TO_LIN_LUT[i]
        return v0 + (SRGB_TO_LIN_LUT[i + 1] - v0) * (f - i)
    }

    private fun terrainY(x: Float, z: Float): Float = WorldGeography.renderedTerrainY(x, z)

    private class WallMeshBuilder {
        private class Bucket {
            var verts = FloatArray(512 * VERTEX_FLOATS)
            var vertCount = 0
            var indices = ShortArray(1024)
            var idxCount = 0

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
                return id
            }

            fun pushTri(a: Int, b: Int, c: Int) {
                indices[idxCount++] = a.toShort()
                indices[idxCount++] = b.toShort()
                indices[idxCount++] = c.toShort()
            }
        }

        private val chunks = ArrayList<WorldMatChunk>(48)
        private val buckets = LinkedHashMap<MatId, Bucket>()
        private var shadowData = FloatArray(4096)
        private var shadowSize = 0

        private fun bucketFor(mat: MatId): Bucket = buckets.getOrPut(mat) { Bucket() }

        fun flushChunk() {
            for ((mat, bk) in buckets) {
                if (bk.vertCount == 0 || bk.idxCount == 0) continue
                val vArr = bk.verts.copyOf(bk.vertCount * VERTEX_FLOATS)
                val iArr = bk.indices.copyOf(bk.idxCount)
                var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
                var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
                var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY
                var o = 0
                while (o < vArr.size) {
                    val vx = vArr[o]; val vy = vArr[o + 1]; val vz = vArr[o + 2]
                    if (vx < minX) minX = vx; if (vx > maxX) maxX = vx
                    if (vy < minY) minY = vy; if (vy > maxY) maxY = vy
                    if (vz < minZ) minZ = vz; if (vz > maxZ) maxZ = vz
                    o += VERTEX_FLOATS
                }
                val cx = (minX + maxX) * 0.5f
                val cy = (minY + maxY) * 0.5f
                val cz = (minZ + maxZ) * 0.5f
                val hx = (maxX - minX) * 0.5f
                val hy = (maxY - minY) * 0.5f
                val hz = (maxZ - minZ) * 0.5f
                val rad = sqrt(hx * hx + hy * hy + hz * hz) + 0.5f
                chunks.add(WorldMatChunk(mat, vArr, iArr, cx, cy, cz, rad))
            }
            buckets.clear()
        }

        fun build(): WorldFortressWallData {
            flushChunk()
            return WorldFortressWallData(chunks, shadowData.copyOf(shadowSize))
        }

        fun addGroundShadow(cx: Float, cz: Float, rx: Float, rz: Float, rotY: Float) {
            val need = shadowSize + 30
            if (need > shadowData.size) {
                var next = shadowData.size * 2
                while (next < need) next *= 2
                shadowData = shadowData.copyOf(next)
            }
            val c = cos(rotY); val s = sin(rotY)
            fun sx(lx: Float, lz: Float) = cx + lx * c - lz * s
            fun sz(lx: Float, lz: Float) = cz + lx * s + lz * c
            val x0 = sx(-rx, -rz); val z0 = sz(-rx, -rz); val y0 = terrainY(x0, z0) + 0.055f
            val x1 = sx(rx, -rz);  val z1 = sz(rx, -rz);  val y1 = terrainY(x1, z1) + 0.055f
            val x2 = sx(rx, rz);   val z2 = sz(rx, rz);   val y2 = terrainY(x2, z2) + 0.055f
            val x3 = sx(-rx, rz);  val z3 = sz(-rx, rz);  val y3 = terrainY(x3, z3) + 0.055f
            fun push(px: Float, py: Float, pz: Float, u: Float, v: Float) {
                shadowData[shadowSize++] = px
                shadowData[shadowSize++] = py
                shadowData[shadowSize++] = pz
                shadowData[shadowSize++] = u
                shadowData[shadowSize++] = v
            }
            push(x0, y0, z0, -1f, -1f)
            push(x1, y1, z1, 1f, -1f)
            push(x2, y2, z2, 1f, 1f)
            push(x0, y0, z0, -1f, -1f)
            push(x2, y2, z2, 1f, 1f)
            push(x3, y3, z3, -1f, 1f)
        }

        fun addRotBox(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            w: Float, h: Float, d: Float,
            rotY: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            uvScale: Float = 0.25f
        ) {
            val bk = bucketFor(mat)
            if (bk.vertCount + 24 >= 32000) flushChunk()
            val target = bucketFor(mat)
            target.ensure(24, 36)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val hw = w * 0.5f; val hd = d * 0.5f
            val y1 = y0 + h
            val c = cos(rotY); val s = sin(rotY)
            fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
            fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c
            fun quad(
                ax: Float, ay: Float, az: Float,
                bx: Float, by: Float, bz: Float,
                cxp: Float, cyp: Float, czp: Float,
                dx: Float, dy: Float, dz: Float,
                nx: Float, ny: Float, nz: Float,
                uw: Float, vh: Float,
                shade: Float
            ) {
                val sr = lr * shade; val sg = lg * shade; val sb = lb * shade
                val i0 = target.pushVert(ax, ay, az, nx, ny, nz, 0f, 0f, sr, sg, sb)
                val i1 = target.pushVert(bx, by, bz, nx, ny, nz, uw, 0f, sr, sg, sb)
                val i2 = target.pushVert(cxp, cyp, czp, nx, ny, nz, uw, vh, sr, sg, sb)
                val i3 = target.pushVert(dx, dy, dz, nx, ny, nz, 0f, vh, sr, sg, sb)
                target.pushTri(i0, i1, i2)
                target.pushTri(i0, i2, i3)
            }
            val p0x = wx(-hw, -hd); val p0z = wz(-hw, -hd)
            val p1x = wx(hw, -hd);  val p1z = wz(hw, -hd)
            val p2x = wx(hw, hd);   val p2z = wz(hw, hd)
            val p3x = wx(-hw, hd);  val p3z = wz(-hw, hd)
            // +Z face
            quad(p3x, y0, p3z, p2x, y0, p2z, p2x, y1, p2z, p3x, y1, p3z, -s, 0f, c, w * uvScale, h * uvScale, 0.96f)
            // -Z face
            quad(p1x, y0, p1z, p0x, y0, p0z, p0x, y1, p0z, p1x, y1, p1z, s, 0f, -c, w * uvScale, h * uvScale, 0.90f)
            // +X face
            quad(p2x, y0, p2z, p1x, y0, p1z, p1x, y1, p1z, p2x, y1, p2z, c, 0f, s, d * uvScale, h * uvScale, 0.93f)
            // -X face
            quad(p0x, y0, p0z, p3x, y0, p3z, p3x, y1, p3z, p0x, y1, p0z, -c, 0f, -s, d * uvScale, h * uvScale, 0.87f)
            // Top face
            quad(p0x, y1, p0z, p3x, y1, p3z, p2x, y1, p2z, p1x, y1, p1z, 0f, 1f, 0f, w * uvScale, d * uvScale, 1.03f)
        }

        /** Terrain-sloping trapezoid prism spanning cleanly from endpoint A(ax, az) to B(bx, bz). */
        fun addSlopedWallPrism(
            mat: MatId,
            ax: Float, az: Float, ay0: Float, ay1: Float,
            bx: Float, bz: Float, by0: Float, by1: Float,
            halfWidth: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            uvScale: Float = 0.24f
        ) {
            val dx = bx - ax; val dz = bz - az
            val segLen = hypot(dx, dz)
            if (segLen < 0.05f) return
            val tx = dx / segLen; val tz = dz / segLen
            val nx = -tz; val nz = tx
            val bk = bucketFor(mat)
            if (bk.vertCount + 24 >= 32000) flushChunk()
            val target = bucketFor(mat)
            target.ensure(24, 36)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)

            val alx = ax + nx * halfWidth; val alz = az + nz * halfWidth
            val arx = ax - nx * halfWidth; val arz = az - nz * halfWidth
            val blx = bx + nx * halfWidth; val blz = bz + nz * halfWidth
            val brx = bx - nx * halfWidth; val brz = bz - nz * halfWidth

            val avgH = ((ay1 - ay0) + (by1 - by0)) * 0.5f
            val uLen = segLen * uvScale
            val vH = max(0.25f, avgH * uvScale)
            val uW = (halfWidth * 2f) * uvScale

            fun quad(
                x0: Float, y0: Float, z0: Float,
                x1: Float, y1: Float, z1: Float,
                x2: Float, y2: Float, z2: Float,
                x3: Float, y3: Float, z3: Float,
                fnx: Float, fny: Float, fnz: Float,
                uw: Float, vh: Float,
                shade: Float
            ) {
                val sr = lr * shade; val sg = lg * shade; val sb = lb * shade
                val i0 = target.pushVert(x0, y0, z0, fnx, fny, fnz, 0f, 0f, sr, sg, sb)
                val i1 = target.pushVert(x1, y1, z1, fnx, fny, fnz, uw, 0f, sr, sg, sb)
                val i2 = target.pushVert(x2, y2, z2, fnx, fny, fnz, uw, vh, sr, sg, sb)
                val i3 = target.pushVert(x3, y3, z3, fnx, fny, fnz, 0f, vh, sr, sg, sb)
                target.pushTri(i0, i1, i2)
                target.pushTri(i0, i2, i3)
            }
            // Left (+N) face
            quad(alx, ay0, alz, blx, by0, blz, blx, by1, blz, alx, ay1, alz, nx, 0f, nz, uLen, vH, 0.96f)
            // Right (-N) face
            quad(brx, by0, brz, arx, ay0, arz, arx, ay1, arz, brx, by1, brz, -nx, 0f, -nz, uLen, vH, 0.89f)
            // Top walkway face
            quad(alx, ay1, alz, blx, by1, blz, brx, by1, brz, arx, ay1, arz, 0f, 1f, 0f, uLen, uW, 1.03f)
            // End caps (closes joints cleanly across bends & gates)
            quad(arx, ay0, arz, alx, ay0, alz, alx, ay1, alz, arx, ay1, arz, -tx, 0f, -tz, uW, vH, 0.91f)
            quad(blx, by0, blz, brx, by0, brz, brx, by1, brz, blx, by1, blz, tx, 0f, tz, uW, vH, 0.91f)
        }

        fun addPyramidRoof(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            w: Float, d: Float, h: Float,
            rotY: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val bk = bucketFor(mat)
            if (bk.vertCount + 12 >= 32000) flushChunk()
            val target = bucketFor(mat)
            target.ensure(12, 12)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val hw = w * 0.5f; val hd = d * 0.5f
            val c = cos(rotY); val s = sin(rotY)
            fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
            fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c
            val pts = arrayOf(
                floatArrayOf(wx(-hw, -hd), wz(-hw, -hd)),
                floatArrayOf(wx(hw, -hd), wz(hw, -hd)),
                floatArrayOf(wx(hw, hd), wz(hw, hd)),
                floatArrayOf(wx(-hw, hd), wz(-hw, hd))
            )
            val ay = y0 + h
            val shades = floatArrayOf(0.92f, 0.97f, 1.02f, 0.88f)
            for (k in 0 until 4) {
                val p0 = pts[k]
                val p1 = pts[(k + 1) % 4]
                val ex = p1[0] - p0[0]; val ez = p1[1] - p0[1]
                val sx = cx - p0[0]; val sy = h; val sz = cz - p0[1]
                var fnx = -(ez * sy); var fny = (ez * sx - ex * sz); var fnz = (ex * sy)
                val fl = max(1e-4f, sqrt(fnx * fnx + fny * fny + fnz * fnz))
                fnx /= fl; fny /= fl; fnz /= fl
                val sh = shades[k]
                val i0 = target.pushVert(p0[0], y0, p0[1], fnx, fny, fnz, 0f, 0f, lr * sh, lg * sh, lb * sh)
                val i1 = target.pushVert(p1[0], y0, p1[1], fnx, fny, fnz, 2f, 0f, lr * sh, lg * sh, lb * sh)
                val i2 = target.pushVert(cx, ay, cz, fnx, fny, fnz, 1f, 2f, lr * sh, lg * sh, lb * sh)
                target.pushTri(i0, i1, i2)
            }
        }

        fun addCylinder(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            sides: Int = 8,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val bk = bucketFor(mat)
            if (bk.vertCount + sides * 4 + 4 >= 32000) flushChunk()
            val target = bucketFor(mat)
            target.ensure((sides + 1) * 2, sides * 6)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val y1 = y0 + h
            val ringBot = IntArray(sides + 1)
            val ringTop = IntArray(sides + 1)
            for (i in 0..sides) {
                val a = (i.toFloat() / sides) * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val u = i.toFloat() / sides * 2f
                val shade = 0.88f + 0.14f * (ca * 0.5f + 0.5f)
                ringBot[i] = target.pushVert(cx + ca * rBot, y0, cz + sa * rBot, ca, 0f, sa, u, 0f, lr * shade, lg * shade, lb * shade)
                ringTop[i] = target.pushVert(cx + ca * rTop, y1, cz + sa * rTop, ca, 0f, sa, u, h * 0.25f, lr * shade, lg * shade, lb * shade)
            }
            for (i in 0 until sides) {
                target.pushTri(ringBot[i], ringBot[i + 1], ringTop[i + 1])
                target.pushTri(ringBot[i], ringTop[i + 1], ringTop[i])
            }
        }
    }

    /** Monumental fortified watchtower / bastion / water-abutment tower. */
    private fun addBastionTower(
        m: WallMeshBuilder,
        cx: Float, cz: Float,
        rotY: Float,
        isWaterBastion: Boolean,
        isMudflat: Boolean,
        useCopperRoof: Boolean
    ) {
        val gy = terrainY(cx, cz)
        val baseW = if (isWaterBastion) 8.8f else 7.4f
        val bodyH = if (isWaterBastion) 13.6f else 12.2f
        val footDepth = if (isMudflat || isWaterBastion) 7.6f else 5.8f
        val plinthTop = gy + 2.4f

        // 1. Heavy battered dark-stone foundation plinth seated deep into terrain / mudflat / riverbank
        m.addRotBox(MatId.STONE_LIGHT, cx, gy - footDepth, cz, baseW + 1.4f, footDepth + 2.4f, baseW + 1.4f, rotY, 0.70f, 0.68f, 0.65f)
        if (isMudflat) {
            // Timber foundation pilings bracing the stone tower base in the wet mudflat!
            val c = cos(rotY); val s = sin(rotY)
            val off = baseW * 0.5f + 0.95f
            for (sx in floatArrayOf(-off, 0f, off)) {
                for (sz in floatArrayOf(-off, off)) {
                    val px = cx + sx * c - sz * s
                    val pz = cz + sx * s + sz * c
                    m.addCylinder(MatId.TIMBER_DARK, px, gy - 4.5f, pz, 0.42f, 0.36f, 6.2f, 6, 0.72f, 0.64f, 0.54f)
                }
            }
        }

        // 2. Main dressed ashlar limestone tower shaft
        m.addRotBox(MatId.STONE_LIGHT, cx, plinthTop, cz, baseW, bodyH - 2.4f, baseW, rotY, 0.90f, 0.87f, 0.81f)

        // 3. Mid-height stone stringcourse belt + recessed dark arrow-slit windows
        m.addRotBox(MatId.STONE_LIGHT, cx, gy + bodyH * 0.54f, cz, baseW + 0.55f, 0.62f, baseW + 0.55f, rotY, 0.78f, 0.75f, 0.70f)
        val c = cos(rotY); val s = sin(rotY)
        val slitY = gy + bodyH * 0.66f
        val slitHalf = baseW * 0.5f + 0.06f
        for (side in floatArrayOf(-1f, 1f)) {
            m.addRotBox(MatId.TIMBER_DARK, cx + (-slitHalf * side) * s, slitY, cz + (slitHalf * side) * c, 0.58f, 2.2f, 0.24f, rotY, 0.28f, 0.26f, 0.24f)
            m.addRotBox(MatId.TIMBER_DARK, cx + (slitHalf * side) * c, slitY, cz + (slitHalf * side) * s, 0.24f, 2.2f, 0.58f, rotY, 0.28f, 0.26f, 0.24f)
        }

        // 4. Overhanging corbeled machicolation parapet crown + corner merlons
        val crownY = gy + bodyH
        val crownW = baseW + 1.15f
        m.addRotBox(MatId.STONE_LIGHT, cx, crownY - 0.55f, cz, crownW, 1.35f, crownW, rotY, 0.84f, 0.81f, 0.76f)
        val mOff = crownW * 0.5f - 0.55f
        for (mx in floatArrayOf(-mOff, 0f, mOff)) {
            for (mz in floatArrayOf(-mOff, mOff)) {
                val px = cx + mx * c - mz * s
                val pz = cz + mx * s + mz * c
                m.addRotBox(MatId.STONE_LIGHT, px, crownY + 0.80f, pz, 1.35f, 1.45f, 1.15f, rotY, 0.92f, 0.89f, 0.83f)
            }
        }
        for (mz in floatArrayOf(0f)) {
            for (mx in floatArrayOf(-mOff, mOff)) {
                val px = cx + mx * c - mz * s
                val pz = cz + mx * s + mz * c
                m.addRotBox(MatId.STONE_LIGHT, px, crownY + 0.80f, pz, 1.15f, 1.45f, 1.35f, rotY, 0.92f, 0.89f, 0.83f)
            }
        }

        // 5. Steep European hipped/pyramidal spire roof + gold finial + waving crimson banner
        val roofMat = if (useCopperRoof) MatId.ROOF_COPPER else MatId.ROOF_SLATE
        val roofH = if (isWaterBastion) 6.6f else 5.6f
        val rr = if (useCopperRoof) 0.76f else 0.74f
        val rg = if (useCopperRoof) 0.96f else 0.78f
        val rb = if (useCopperRoof) 0.88f else 0.85f
        m.addPyramidRoof(roofMat, cx, crownY + 0.95f, cz, crownW - 0.4f, crownW - 0.4f, roofH, rotY, rr, rg, rb)

        // Flagpole & fluttering royal crimson pennant
        val tipY = crownY + 0.95f + roofH
        m.addCylinder(MatId.TIMBER_DARK, cx, tipY - 0.4f, cz, 0.14f, 0.10f, 3.6f, 6, 0.86f, 0.72f, 0.36f)
        val flagX = cx + c * 1.45f
        val flagZ = cz + s * 1.45f
        m.addRotBox(MatId.CANVAS_COLOR, flagX, tipY + 1.55f, flagZ, 2.75f, 1.30f, 0.16f, rotY, 0.88f, 0.18f, 0.18f)

        m.addGroundShadow(cx, cz, baseW * 0.82f, baseW * 0.82f, rotY)
    }

    /** Grand Anno 1800 Twin-Tower Arched Stone Gatehouse spanning cleanly OVER a road. */
    private fun addGrandGatehouse(
        m: WallMeshBuilder,
        cx: Float, cz: Float,
        rotY: Float,
        isMudflat: Boolean
    ) {
        val gy = terrainY(cx, cz)
        val c = cos(rotY); val s = sin(rotY)
        fun gx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun gz(lx: Float, lz: Float) = cz + lx * s + lz * c

        // Twin flanking monumental stone gate towers positioned cleanly OUTSIDE the 8.8u road opening!
        val towerHalfSpan = 7.4f
        for (side in floatArrayOf(-1f, 1f)) {
            val tx = gx(side * towerHalfSpan, 0f)
            val tz = gz(side * towerHalfSpan, 0f)
            addBastionTower(m, tx, tz, rotY, isWaterBastion = false, isMudflat = isMudflat, useCopperRoof = true)
        }

        // Overhead stone arch bridgehouse & crenellated watch gallery (7.4u vertical road clearance!)
        val archBottom = gy + 7.4f
        val archBridgeH = 3.8f
        m.addRotBox(MatId.STONE_LIGHT, cx, archBottom, cz, towerHalfSpan * 2f - 4.0f, archBridgeH, 5.8f, rotY, 0.92f, 0.89f, 0.83f)
        // Dark-stone beveled archway voussoir lintel trim
        m.addRotBox(MatId.STONE_LIGHT, cx, archBottom - 0.45f, cz, towerHalfSpan * 2f - 4.2f, 0.65f, 6.2f, rotY, 0.74f, 0.71f, 0.66f)
        // Raised heavy oak-and-iron portcullis grille beneath the arch lintel
        for (px in floatArrayOf(-3.2f, -2.1f, -1.05f, 0f, 1.05f, 2.1f, 3.2f)) {
            m.addRotBox(MatId.TIMBER_DARK, gx(px, 0f), archBottom - 1.75f, gz(px, 0f), 0.22f, 1.85f, 0.26f, rotY, 0.34f, 0.32f, 0.30f)
        }
        m.addRotBox(MatId.TIMBER_DARK, cx, archBottom - 1.35f, cz, 7.6f, 0.24f, 0.30f, rotY, 0.36f, 0.33f, 0.30f)

        // Bridgehouse parapet merlons & golden heraldic crown emblem on both faces
        val topY = archBottom + archBridgeH
        for (mx in floatArrayOf(-3.2f, -1.1f, 1.1f, 3.2f)) {
            for (mz in floatArrayOf(-2.45f, 2.45f)) {
                m.addRotBox(MatId.STONE_LIGHT, gx(mx, mz), topY, gz(mx, mz), 1.35f, 1.45f, 0.85f, rotY, 0.94f, 0.91f, 0.85f)
            }
        }
        // Warm brick & gold royal crest plaque centered above the archway
        for (faceZ in floatArrayOf(-3.05f, 3.05f)) {
            m.addRotBox(MatId.CANVAS_COLOR, gx(0f, faceZ), archBottom + 1.05f, gz(0f, faceZ), 2.3f, 2.1f, 0.24f, rotY, 0.88f, 0.20f, 0.18f)
            m.addRotBox(MatId.TIMBER_BARN, gx(0f, faceZ * 1.04f), archBottom + 1.55f, gz(0f, faceZ * 1.04f), 1.05f, 1.05f, 0.22f, rotY, 0.98f, 0.82f, 0.32f)
        }
    }

    /** Terrain-hugging stone curtain wall section with plinth, stringcourse, parapet walk, merlons & buttresses. */
    private fun addCurtainWallSegment(
        m: WallMeshBuilder,
        a: WorldGeography.CitadelWallNode,
        b: WorldGeography.CitadelWallNode,
        segIndex: Int
    ) {
        val dx = b.x - a.x; val dz = b.z - a.z
        val segLen = hypot(dx, dz)
        if (segLen < 0.25f) return
        val rotY = atan2(dz, dx)
        val ay = terrainY(a.x, a.z)
        val by = terrainY(b.x, b.z)

        val wallH = 7.8f
        val onMud = a.isMudflat || b.isMudflat
        val footDepth = if (onMud) 7.4f else 5.6f

        // 1. Deep battered stone plinth foundation (plunges deep into slopes & mudflats — zero floating!)
        m.addSlopedWallPrism(
            MatId.STONE_LIGHT,
            a.x, a.z, ay - footDepth, ay + 2.1f,
            b.x, b.z, by - footDepth, by + 2.1f,
            halfWidth = 2.75f,
            r = 0.72f, g = 0.70f, b = 0.66f
        )

        // 2. Main dressed ashlar limestone curtain wall body
        m.addSlopedWallPrism(
            MatId.STONE_LIGHT,
            a.x, a.z, ay + 2.0f, ay + wallH,
            b.x, b.z, by + 2.0f, by + wallH,
            halfWidth = 2.12f,
            r = 0.90f, g = 0.87f, b = 0.81f
        )

        // 3. Corbeled stone parapet walkway ledge (chemin de ronde) along the top
        m.addSlopedWallPrism(
            MatId.STONE_LIGHT,
            a.x, a.z, ay + wallH - 0.55f, ay + wallH + 0.25f,
            b.x, b.z, by + wallH - 0.55f, by + wallH + 0.25f,
            halfWidth = 2.42f,
            r = 0.82f, g = 0.79f, b = 0.74f
        )

        // 4. Rhythmic crenellated battlements (merlons & embrasures) along BOTH parapet edges
        val tx = dx / segLen; val tz = dz / segLen
        val nx = -tz; val nz = tx
        val merlonStep = 3.25f
        val merlonCount = max(1, (segLen / merlonStep).toInt())
        for (k in 0 until merlonCount) {
            val t = (k + 0.5f) / merlonCount
            val mx = a.x + dx * t
            val mz = a.z + dz * t
            val my = ay + (by - ay) * t + wallH + 0.22f
            for (side in floatArrayOf(-1f, 1f)) {
                val px = mx + nx * side * 2.05f
                val pz = mz + nz * side * 2.05f
                m.addRotBox(MatId.STONE_LIGHT, px, my, pz, 1.55f, 1.48f, 0.72f, rotY, 0.93f, 0.90f, 0.84f)
            }
        }

        // 5. Exterior stone buttresses every 2nd segment (plus mudflat timber foundation pilings!)
        if (segIndex % 2 == 0) {
            val mx = (a.x + b.x) * 0.5f
            val mz = (a.z + b.z) * 0.5f
            val my = (ay + by) * 0.5f
            for (side in floatArrayOf(-1f, 1f)) {
                val bx = mx + nx * side * 2.55f
                val bz = mz + nz * side * 2.55f
                m.addRotBox(MatId.STONE_LIGHT, bx, my - footDepth * 0.8f, bz, 1.45f, footDepth * 0.8f + wallH - 0.6f, 1.05f, rotY, 0.79f, 0.76f, 0.71f)
            }
            if (onMud) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val px = mx + nx * side * 3.20f
                    val pz = mz + nz * side * 3.20f
                    m.addCylinder(MatId.TIMBER_DARK, px, my - 4.2f, pz, 0.36f, 0.32f, 5.6f, 6, 0.72f, 0.64f, 0.54f)
                }
            }
        }

        // 6. Soft ground contact shadow strip
        m.addGroundShadow((a.x + b.x) * 0.5f, (a.z + b.z) * 0.5f, segLen * 0.56f, 3.65f, rotY)
    }

    fun buildCitadelWall(): WorldFortressWallData {
        val plan = WorldGeography.citadelWallPlan
        val m = WallMeshBuilder()
        var towerCounter = 0

        for (span in plan.drySpans) {
            val nodes = span.nodes
            if (nodes.size < 2) continue

            // Identify indices covered by a gatehouse opening (±1 node around gate node)
            val gateIndices = HashSet<Int>()
            val gateSkipSegs = HashSet<Int>()
            for (i in nodes.indices) {
                if (nodes[i].isGate) {
                    gateIndices.add(i)
                    if (i - 1 >= 0) gateSkipSegs.add(i - 1)
                    if (i < nodes.size - 1) gateSkipSegs.add(i)
                }
            }

            // 1. Place monumental Water-Abutment Bastion Towers at dry water-edge endpoints (Condition 3!)
            if (span.startsAtWater) {
                val n0 = nodes[0]; val n1 = nodes[1]
                val rot = atan2(n1.z - n0.z, n1.x - n0.x)
                addBastionTower(m, n0.x, n0.z, rot, isWaterBastion = true, isMudflat = n0.isMudflat, useCopperRoof = true)
            }
            if (span.endsAtWater) {
                val nl = nodes[nodes.size - 1]; val np = nodes[nodes.size - 2]
                val rot = atan2(nl.z - np.z, nl.x - np.x)
                addBastionTower(m, nl.x, nl.z, rot, isWaterBastion = true, isMudflat = nl.isMudflat, useCopperRoof = true)
            }

            // 2. Build continuous curtain wall segments, gatehouses, and rhythmic watchtowers
            var distSinceTower = 0f
            for (i in 0 until nodes.size - 1) {
                val a = nodes[i]
                val b = nodes[i + 1]
                val segLen = hypot(b.x - a.x, b.z - a.z)

                if (i in gateIndices) {
                    val prev = nodes[max(0, i - 1)]
                    val next = nodes[min(nodes.size - 1, i + 1)]
                    val gateRot = atan2(next.z - prev.z, next.x - prev.x)
                    addGrandGatehouse(m, a.x, a.z, gateRot, isMudflat = a.isMudflat)
                    distSinceTower = 0f
                }

                if (i !in gateSkipSegs) {
                    addCurtainWallSegment(m, a, b, i)
                }

                distSinceTower += segLen

                // Place a fortified watchtower every ~82u (or at strong wall corners), staying well clear of gates & endpoints
                val nearEndpoint = (i < 3) || (i > nodes.size - 5)
                val nearGate = gateIndices.any { abs(it - (i + 1)) <= 3 }
                if (!nearEndpoint && !nearGate && i + 2 < nodes.size) {
                    val cNode = nodes[i + 2]
                    val ang1 = atan2(b.z - a.z, b.x - a.x)
                    val ang2 = atan2(cNode.z - b.z, cNode.x - b.x)
                    var dAng = abs(ang2 - ang1)
                    if (dAng > PI.toFloat()) dAng = TWO_PI - dAng
                    val sharpCorner = dAng > 0.36f && distSinceTower > 36f
                    if (distSinceTower >= 82f || sharpCorner) {
                        val avgRot = atan2(cNode.z - a.z, cNode.x - a.x)
                        addBastionTower(
                            m, b.x, b.z, avgRot,
                            isWaterBastion = false,
                            isMudflat = b.isMudflat,
                            useCopperRoof = (towerCounter % 3 == 0)
                        )
                        towerCounter++
                        distSinceTower = 0f
                    }
                }

                // Periodically flush chunks for tight per-section Gribb-Hartmann frustum culling
                if (i > 0 && i % 24 == 0) {
                    m.flushChunk()
                }
            }
            m.flushChunk()
        }

        return m.build()
    }
}
