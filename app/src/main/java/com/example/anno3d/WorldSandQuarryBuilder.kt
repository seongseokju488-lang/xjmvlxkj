package com.example.anno3d

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldSandQuarryData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Ultra-Detailed Anno 1800 Coastal Sand Quarry ("아노 모래 채굴장")
 *
 * Sited on Aurelia's sunlit South-Southeast golden sandy seashore (`WorldGeography.sandQuarrySite`,
 * `WorldBiome.SANDY_BEACH`), naturally oriented with its local frame:
 *   - `u`: parallel to the golden shoreline (`site.alongX, site.alongZ`)
 *   - `v`: seaward (`site.toSeaX, site.toSeaZ`, so `v < 0` = inland sand dunes, `v > 0` = surf & pier)
 *
 * Keeps all tower & crane heights well below Town Hall (`아노 시청`) so Town Hall stays #1 tallest & largest.
 *
 * Features:
 * 1. Terraced golden coastal sand excavation pit with oak shoring walls, benches & sculpted dunes
 * 2. Heavy timber Sand-Dredging & Vibrating Sifting Tower (`채사·선별탑`) with overhead hopper & inclined bucket conveyor
 * 3. Twin timber Derrick Cranes (`쌍둥이 채굴 기중기`) with jib booms, iron pulleys, cables & sand scoop buckets
 * 4. 3 graded conical silica sand stockpiles (coarse beach sand, washed construction sand, fine glassmaking silica)
 * 5. Twin-chamber stone & timber Sand-Washing Settling Basin (`모래 세척조`) with live animated water & sluice flume
 * 6. Narrow-gauge minecart rail line with crossties & 3 iron-bound sand hopper carts
 * 7. Flemish-brick & half-timber Foreman's Quarry Office (`채굴장 관리소`) with linen awning, sandbags & sand cart
 * 8. Coastal timber loading jetty extending into the shallow surf + moored flat-bottomed Sand Barge (`모래 바지선`)
 * 9. 7 sculpted Anno-scale quarry laborers in straw sun-hats working the pit, tower, shed & barge
 */
object WorldSandQuarryBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()

    private fun groundY(px: Float, pz: Float): Float = WorldGeography.renderedTerrainY(px, pz)

    fun buildSandQuarry(): WorldSandQuarryData {
        val site = WorldGeography.sandQuarrySite
        val ox = site.centerX
        val oz = site.centerZ
        val alongX = site.alongX
        val alongZ = site.alongZ
        val toSeaX = site.toSeaX
        val toSeaZ = site.toSeaZ
        // In TextileMeshBuilder.addRotBoxW: local +X maps to (cos, sin) = (alongX, alongZ),
        // local +Z maps to (-sin, cos) = (-alongZ, alongX) = (-toSeaX, -toSeaZ) (inland),
        // local -Z maps to (+toSeaX, +toSeaZ) (seaward). Right-handed!
        val beachRot = atan2(alongZ.toDouble(), alongX.toDouble()).toFloat()

        val mb = WorldTextileCommon.TextileMeshBuilder(ox, oz)

        fun wx(u: Float, v: Float): Float = ox + alongX * u + toSeaX * v
        fun wz(u: Float, v: Float): Float = oz + alongZ * u + toSeaZ * v
        fun wy(u: Float, v: Float): Float = groundY(wx(u, v), wz(u, v))
        fun lcx(u: Float, v: Float): Float = alongX * u + toSeaX * v
        fun lcz(u: Float, v: Float): Float = alongZ * u + toSeaZ * v

        /** Oriented box in local beach coordinates (u along beach, v seaward, y0 world Y). */
        fun boxL(
            mat: MatId,
            u: Float, y0: Float, v: Float,
            sizeU: Float, sizeY: Float, sizeV: Float,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            extraRot: Float = 0f,
            uvScale: Float = 0.36f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            mb.addRotBoxW(
                mat = mat,
                cx = wx(u, v), y0 = y0, cz = wz(u, v),
                w = sizeU, h = sizeY, d = sizeV,
                rotY = beachRot + extraRot,
                sr = sr, sg = sg, sb = sb,
                uvScale = uvScale,
                custom = custom
            )
        }

        /** Oriented 3D structural beam / cable / jib boom between two world points. */
        fun addBeamW(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            rad: Float,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = sqrt(dx * dx + dy * dy + dz * dz)
            if (len < 1e-4f) return
            val dirX = dx / len; val dirY = dy / len; val dirZ = dz / len
            // Pick perpendicular basis vectors (px, py, pz) and (qx, qy, qz)
            val upX = if (kotlin.math.abs(dirY) > 0.92f) 1f else 0f
            val upY = if (kotlin.math.abs(dirY) > 0.92f) 0f else 1f
            val upZ = 0f
            var px = dirY * upZ - dirZ * upY
            var py = dirZ * upX - dirX * upZ
            var pz = dirX * upY - dirY * upX
            val pLen = max(1e-5f, sqrt(px * px + py * py + pz * pz))
            px = (px / pLen) * rad; py = (py / pLen) * rad; pz = (pz / pLen) * rad
            val qx = (dirY * pz - dirZ * py) / rad * rad
            val qy = (dirZ * px - dirX * pz) / rad * rad
            val qz = (dirX * py - dirY * px) / rad * rad
            // Normalize q to exact rad
            val qLen = max(1e-5f, sqrt(qx * qx + qy * qy + qz * qz))
            val rx = (qx / qLen) * rad; val ry = (qy / qLen) * rad; val rz = (qz / qLen) * rad

            val corners0 = arrayOf(
                floatArrayOf(x0 - px - rx, y0 - py - ry, z0 - pz - rz),
                floatArrayOf(x0 + px - rx, y0 + py - ry, z0 + pz - rz),
                floatArrayOf(x0 + px + rx, y0 + py + ry, z0 + pz + rz),
                floatArrayOf(x0 - px + rx, y0 - py + ry, z0 - pz + rz)
            )
            val corners1 = arrayOf(
                floatArrayOf(x1 - px - rx, y1 - py - ry, z1 - pz - rz),
                floatArrayOf(x1 + px - rx, y1 + py - ry, z1 + pz - rz),
                floatArrayOf(x1 + px + rx, y1 + py + ry, z1 + pz + rz),
                floatArrayOf(x1 - px + rx, y1 - py + ry, z1 - pz + rz)
            )
            val uvLen = max(0.4f, len * 0.45f)
            for (i in 0 until 4) {
                val j = (i + 1) % 4
                val a0 = corners0[i]; val b0 = corners0[j]
                val a1 = corners1[i]; val b1 = corners1[j]
                val shade = if (i == 0 || i == 2) 1.0f else 0.90f
                mb.addQuadW(
                    mat,
                    a0[0], a0[1], a0[2],
                    b0[0], b0[1], b0[2],
                    b1[0], b1[1], b1[2],
                    a1[0], a1[1], a1[2],
                    0f, 0f, 1f, uvLen,
                    sr * shade, sg * shade, sb * shade,
                    custom = custom
                )
            }
        }

        /** Sculpted conical multi-tier golden sand heap using the 1024px PBR sand texture. */
        fun addSandPile(
            u: Float, v: Float,
            rad: Float, height: Float,
            sr: Float, sg: Float, sb: Float,
            yExtra: Float = 0f,
            withShadow: Boolean = true
        ) {
            val px = wx(u, v); val pz = wz(u, v)
            val py = groundY(px, pz) + yExtra
            if (withShadow) mb.addShadowQuad(lcx(u, v), lcz(u, v), rad * 1.10f, rad * 1.10f)
            // Organic 3-tier sand cone for natural repose-angle silhouette
            mb.addCylinderW(
                MatId.DIRT_ROAD, px, py - 0.14f, pz,
                rad * 1.04f, rad * 0.64f, height * 0.44f,
                segs = 10, sr = sr * 0.94f, sg = sg * 0.94f, sb = sb * 0.94f,
                capTop = false, custom = CustomWorldMat.STABLE_SAND
            )
            mb.addCylinderW(
                MatId.DIRT_ROAD, px, py - 0.14f + height * 0.42f, pz,
                rad * 0.66f, rad * 0.28f, height * 0.36f,
                segs = 10, sr = sr, sg = sg, sb = sb,
                capTop = false, custom = CustomWorldMat.STABLE_SAND
            )
            mb.addCylinderW(
                MatId.DIRT_ROAD, px, py - 0.14f + height * 0.76f, pz,
                rad * 0.30f, 0.08f, height * 0.28f,
                segs = 8, sr = min(1f, sr * 1.04f), sg = min(1f, sg * 1.04f), sb = min(1f, sb * 1.04f),
                capTop = true, custom = CustomWorldMat.STABLE_SAND
            )
        }

        /** Oriented gable roof in local beach coordinates. */
        fun addGableRoofL(
            roofMat: MatId,
            gableMat: MatId,
            u: Float, y0: Float, v: Float,
            sizeU: Float, sizeV: Float, ridgeH: Float,
            ridgeAlongU: Boolean = true,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            gr: Float = 0.94f, gg: Float = 0.90f, gb: Float = 0.82f,
            roofCustom: CustomWorldMat = CustomWorldMat.NONE,
            gableCustom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val hu = sizeU * 0.5f; val hv = sizeV * 0.5f
            val yTop = y0 + ridgeH
            if (ridgeAlongU) {
                val x00 = wx(u - hu, v - hv); val z00 = wz(u - hu, v - hv)
                val x10 = wx(u + hu, v - hv); val z10 = wz(u + hu, v - hv)
                val x11 = wx(u + hu, v + hv); val z11 = wz(u + hu, v + hv)
                val x01 = wx(u - hu, v + hv); val z01 = wz(u - hu, v + hv)
                val xr0 = wx(u - hu, v); val zr0 = wz(u - hu, v)
                val xr1 = wx(u + hu, v); val zr1 = wz(u + hu, v)
                // Seaward slope (+v)
                mb.addQuadW(roofMat, xr0, yTop, zr0, x01, y0, z01, x11, y0, z11, xr1, yTop, zr1, 0f, 0f, sizeU * 0.35f, sizeV * 0.35f, sr, sg, sb, roofCustom, doubleSided = true)
                // Inland slope (-v)
                mb.addQuadW(roofMat, xr1, yTop, zr1, x10, y0, z10, x00, y0, z00, xr0, yTop, zr0, 0f, 0f, sizeU * 0.35f, sizeV * 0.35f, sr * 0.90f, sg * 0.90f, sb * 0.90f, roofCustom, doubleSided = true)
                // Gable triangles
                mb.addTriW(gableMat, x11, y0, z11, x10, y0, z10, xr1, yTop, zr1, gr, gg, gb, gableCustom)
                mb.addTriW(gableMat, x00, y0, z00, x01, y0, z01, xr0, yTop, zr0, gr * 0.92f, gg * 0.92f, gb * 0.92f, gableCustom)
                // Ridge cap beam
                boxL(MatId.TIMBER_DARK, u, yTop - 0.10f, v, sizeU + 0.18f, 0.22f, 0.24f, 0.42f, 0.30f, 0.18f)
            } else {
                val x00 = wx(u - hu, v - hv); val z00 = wz(u - hu, v - hv)
                val x10 = wx(u + hu, v - hv); val z10 = wz(u + hu, v - hv)
                val x11 = wx(u + hu, v + hv); val z11 = wz(u + hu, v + hv)
                val x01 = wx(u - hu, v + hv); val z01 = wz(u - hu, v + hv)
                val xr0 = wx(u, v - hv); val zr0 = wz(u, v - hv)
                val xr1 = wx(u, v + hv); val zr1 = wz(u, v + hv)
                mb.addQuadW(roofMat, xr1, yTop, zr1, x11, y0, z11, x10, y0, z10, xr0, yTop, zr0, 0f, 0f, sizeV * 0.35f, sizeU * 0.35f, sr, sg, sb, roofCustom, doubleSided = true)
                mb.addQuadW(roofMat, xr0, yTop, zr0, x00, y0, z00, x01, y0, z01, xr1, yTop, zr1, 0f, 0f, sizeV * 0.35f, sizeU * 0.35f, sr * 0.90f, sg * 0.90f, sb * 0.90f, roofCustom, doubleSided = true)
                mb.addTriW(gableMat, x01, y0, z01, x11, y0, z11, xr1, yTop, zr1, gr, gg, gb, gableCustom)
                mb.addTriW(gableMat, x10, y0, z10, x00, y0, z00, xr0, yTop, zr0, gr * 0.92f, gg * 0.92f, gb * 0.92f, gableCustom)
                boxL(MatId.TIMBER_DARK, u, yTop - 0.10f, v, 0.24f, 0.22f, sizeV + 0.18f, 0.42f, 0.30f, 0.18f)
            }
        }

        // =====================================================================
        // 1. SUNLIT GOLDEN SAND QUARRY APRON, TERRACED EXCAVATION PIT & DUNES
        // =====================================================================
        run {
            // Terrain-conforming high-res PBR golden sand apron across the entire quarry footprint
            val uMin = -22.5f; val uMax = 21.5f
            val vMin = -16.5f; val vMax = 15.5f
            val cols = 12; val rows = 9
            val du = (uMax - uMin) / cols
            val dv = (vMax - vMin) / rows
            for (ir in 0 until rows) {
                val va = vMin + ir * dv; val vb = va + dv
                for (ic in 0 until cols) {
                    val ua = uMin + ic * du; val ub = ua + du
                    // Subtle excavation scoop dip in the western mining pit (u in -19..-6, v in -10..+8)
                    fun sandHeight(uu: Float, vv: Float): Float {
                        val base = wy(uu, vv) + 0.06f
                        val duPit = (uu + 12.8f) / 7.5f
                        val dvPit = (vv + 1.2f) / 8.5f
                        val d2 = duPit * duPit + dvPit * dvPit
                        val duneBump = if (vv < -11.5f) (1f - ((vv + 16.5f) / 5.0f).coerceIn(0f, 1f)) * 0.65f else 0f
                        return base + duneBump - (if (d2 < 0.85f) 0.03f else 0f)
                    }
                    val x00 = wx(ua, va); val z00 = wz(ua, va); val y00 = sandHeight(ua, va)
                    val x01 = wx(ua, vb); val z01 = wz(ua, vb); val y01 = sandHeight(ua, vb)
                    val x11 = wx(ub, vb); val z11 = wz(ub, vb); val y11 = sandHeight(ub, vb)
                    val x10 = wx(ub, va); val z10 = wz(ub, va); val y10 = sandHeight(ub, va)
                    // Slightly richer golden-wet sand near seaward edge, brighter pale silica inland
                    val seaT = ((va + vb) * 0.5f - vMin) / (vMax - vMin)
                    val sr = 0.96f - seaT * 0.07f
                    val sg = 0.88f - seaT * 0.09f
                    val sb = 0.65f - seaT * 0.11f
                    mb.addQuadW(
                        MatId.DIRT_ROAD,
                        x00, y00, z00,
                        x01, y01, z01,
                        x11, y11, z11,
                        x10, y10, z10,
                        0f, 0f, du * 0.34f, dv * 0.34f,
                        sr, sg, sb,
                        custom = CustomWorldMat.STABLE_SAND
                    )
                }
            }

            // Terraced Sand Excavation Benches ("계단식 모래 채굴 단") on the inland & western pit edge
            // Upper inland sand dune bench (u = -20.5..-4.5, v = -14.2..-10.6)
            for (seg in 0 until 5) {
                val su = -19.2f + seg * 3.3f
                val sv = -12.2f
                val by = wy(su, sv)
                // Sculpted exposed golden sand cut-bank
                boxL(MatId.DIRT_ROAD, su, by - 0.20f, sv - 1.1f, 3.45f, 2.35f, 2.85f, 0.95f, 0.84f, 0.58f, custom = CustomWorldMat.STABLE_SAND)
                // Timber plank shoring retaining wall holding back the cut sand bank
                boxL(MatId.TIMBER_BARN, su, by - 0.10f, sv + 0.42f, 3.32f, 1.85f, 0.28f, 0.64f, 0.48f, 0.30f)
                // Heavy oak retaining posts + angled buttress struts
                boxL(MatId.TIMBER_DARK, su - 1.55f, by - 0.18f, sv + 0.62f, 0.28f, 2.25f, 0.28f, 0.44f, 0.30f, 0.18f)
                addBeamW(
                    MatId.TIMBER_DARK,
                    wx(su - 1.55f, sv + 0.65f), by + 1.55f, wz(su - 1.55f, sv + 0.65f),
                    wx(su - 1.55f, sv + 2.05f), wy(su - 1.55f, sv + 2.05f) + 0.05f, wz(su - 1.55f, sv + 2.05f),
                    0.10f, 0.44f, 0.30f, 0.18f
                )
            }
            // Western pit retaining wall & stepped sand shelf (u = -20.8, v = -10.0..+6.5)
            for (seg in 0 until 5) {
                val su = -20.5f
                val sv = -8.2f + seg * 3.4f
                val by = wy(su, sv)
                boxL(MatId.DIRT_ROAD, su - 1.2f, by - 0.20f, sv, 2.65f, 1.95f, 3.55f, 0.94f, 0.83f, 0.57f, custom = CustomWorldMat.STABLE_SAND)
                boxL(MatId.TIMBER_BARN, su + 0.22f, by - 0.10f, sv, 0.28f, 1.55f, 3.42f, 0.64f, 0.48f, 0.30f)
                boxL(MatId.TIMBER_DARK, su + 0.42f, by - 0.16f, sv - 1.55f, 0.28f, 1.95f, 0.28f, 0.44f, 0.30f, 0.18f)
            }

            // Sculpted natural golden coastal sand dunes framing the inland rim of the quarry
            addSandPile(-21.0f, -14.8f, 4.4f, 2.85f, 0.94f, 0.84f, 0.58f, withShadow = false)
            addSandPile(-13.8f, -15.4f, 4.8f, 3.15f, 0.96f, 0.86f, 0.60f, withShadow = false)
            addSandPile(-6.5f, -14.8f, 4.0f, 2.55f, 0.95f, 0.85f, 0.59f, withShadow = false)
            addSandPile(-21.8f, 8.2f, 3.5f, 1.95f, 0.92f, 0.81f, 0.54f, withShadow = false)
            // Freshly dug sand heaps inside the active pit floor
            addSandPile(-15.5f, -5.8f, 2.55f, 1.85f, 0.96f, 0.86f, 0.60f)
            addSandPile(-10.8f, -7.2f, 2.35f, 1.65f, 0.94f, 0.83f, 0.56f)
            addSandPile(-14.2f, 1.2f, 2.20f, 1.55f, 0.95f, 0.85f, 0.58f)

            // Timber pit boundary guardrail posts along the seaward beach edge (left of pier)
            for (i in 0 until 7) {
                val pu = -19.5f + i * 3.8f
                val pv = 13.8f
                val py = wy(pu, pv)
                boxL(MatId.TIMBER_DARK, pu, py - 0.14f, pv, 0.24f, 1.15f, 0.24f, 0.44f, 0.31f, 0.19f)
                if (i < 6) {
                    val nu = pu + 3.8f
                    addBeamW(
                        MatId.TIMBER_BARN,
                        wx(pu, pv), py + 0.82f, wz(pu, pv),
                        wx(nu, pv), wy(nu, pv) + 0.82f, wz(nu, pv),
                        0.065f, 0.68f, 0.54f, 0.36f
                    )
                }
            }
        }

        // =====================================================================
        // 2. HERO TIMBER SAND-DREDGING & SIFTING TOWER ("채사·선별탑")
        // Center at (u = -3.6, v = -2.4), peak height ~10.6m (strictly < Town Hall!)
        // =====================================================================
        run {
            val tu = -3.6f; val tv = -2.4f
            val ty = wy(tu, tv)
            mb.addShadowQuad(lcx(tu, tv), lcz(tu, tv), 5.6f, 5.2f)

            val halfU = 2.65f; val halfV = 2.45f
            // 4 Limestone masonry footing piers
            for (su in floatArrayOf(-halfU, halfU)) {
                for (sv in floatArrayOf(-halfV, halfV)) {
                    val py = wy(tu + su, tv + sv)
                    boxL(MatId.STONE_LIGHT, tu + su, py - 0.45f, tv + sv, 1.15f, 1.35f, 1.15f, 0.90f, 0.88f, 0.82f, custom = CustomWorldMat.PALACE_LIMESTONE)
                    // Heavy vertical oak trestle legs rising to y = +7.4m
                    boxL(MatId.TIMBER_DARK, tu + su, py + 0.85f, tv + sv, 0.42f, 6.65f, 0.42f, 0.42f, 0.29f, 0.17f)
                }
            }
            // Mid-height horizontal tie beams & diagonal X-bracing on the 3 non-track sides
            val midY = ty + 4.35f
            val topY = ty + 7.25f
            boxL(MatId.TIMBER_DARK, tu, midY, tv - halfV, halfU * 2f + 0.45f, 0.32f, 0.34f, 0.44f, 0.30f, 0.18f)
            boxL(MatId.TIMBER_DARK, tu, midY, tv + halfV, halfU * 2f + 0.45f, 0.32f, 0.34f, 0.44f, 0.30f, 0.18f)
            boxL(MatId.TIMBER_DARK, tu - halfU, midY, tv, 0.34f, 0.32f, halfV * 2f + 0.45f, 0.44f, 0.30f, 0.18f)
            boxL(MatId.TIMBER_DARK, tu + halfU, midY, tv, 0.34f, 0.32f, halfV * 2f + 0.45f, 0.44f, 0.30f, 0.18f)
            // Diagonal oak X-braces on back (-v) and side (-u) bays
            addBeamW(MatId.TIMBER_DARK, wx(tu - halfU, tv - halfV), ty + 1.1f, wz(tu - halfU, tv - halfV), wx(tu + halfU, tv - halfV), midY, wz(tu + halfU, tv - halfV), 0.11f, 0.45f, 0.31f, 0.19f)
            addBeamW(MatId.TIMBER_DARK, wx(tu + halfU, tv - halfV), ty + 1.1f, wz(tu + halfU, tv - halfV), wx(tu - halfU, tv - halfV), midY, wz(tu - halfU, tv - halfV), 0.11f, 0.45f, 0.31f, 0.19f)
            addBeamW(MatId.TIMBER_DARK, wx(tu - halfU, tv - halfV), midY, wz(tu - halfU, tv - halfV), wx(tu + halfU, tv - halfV), topY, wz(tu + halfU, tv - halfV), 0.10f, 0.45f, 0.31f, 0.19f)
            addBeamW(MatId.TIMBER_DARK, wx(tu + halfU, tv - halfV), midY, wz(tu + halfU, tv - halfV), wx(tu - halfU, tv - halfV), topY, wz(tu - halfU, tv - halfV), 0.10f, 0.45f, 0.31f, 0.19f)

            // Mid operator plank deck + safety railings (y = +4.65m)
            boxL(MatId.TIMBER_BARN, tu, midY + 0.28f, tv, halfU * 2f + 1.55f, 0.24f, halfV * 2f + 1.45f, 0.66f, 0.50f, 0.32f)
            for (ru in floatArrayOf(-halfU - 0.65f, 0f, halfU + 0.65f)) {
                boxL(MatId.TIMBER_DARK, tu + ru, midY + 0.50f, tv + halfV + 0.62f, 0.14f, 1.05f, 0.14f, 0.44f, 0.30f, 0.18f)
                boxL(MatId.TIMBER_DARK, tu + ru, midY + 0.50f, tv - halfV - 0.62f, 0.14f, 1.05f, 0.14f, 0.44f, 0.30f, 0.18f)
            }
            boxL(MatId.TIMBER_BARN, tu, midY + 1.45f, tv + halfV + 0.62f, halfU * 2f + 1.45f, 0.12f, 0.12f, 0.64f, 0.48f, 0.30f)
            boxL(MatId.TIMBER_BARN, tu, midY + 1.45f, tv - halfV - 0.62f, halfU * 2f + 1.45f, 0.12f, 0.12f, 0.64f, 0.48f, 0.30f)

            // Wooden access staircase / ladder on inland-east corner
            val ladU = tu + halfU + 0.95f; val ladV = tv - halfV + 0.4f
            addBeamW(MatId.TIMBER_DARK, wx(ladU + 1.4f, ladV), ty + 0.05f, wz(ladU + 1.4f, ladV), wx(ladU - 0.35f, ladV), midY + 0.55f, wz(ladU - 0.35f, ladV), 0.08f, 0.44f, 0.30f, 0.18f)
            addBeamW(MatId.TIMBER_DARK, wx(ladU + 1.4f, ladV + 0.72f), ty + 0.05f, wz(ladU + 1.4f, ladV + 0.72f), wx(ladU - 0.35f, ladV + 0.72f), midY + 0.55f, wz(ladU - 0.35f, ladV + 0.72f), 0.08f, 0.44f, 0.30f, 0.18f)
            for (step in 0 until 9) {
                val frac = (step + 0.5f) / 9f
                val su = (ladU + 1.4f) + ((ladU - 0.35f) - (ladU + 1.4f)) * frac
                val sy = (ty + 0.15f) + ((midY + 0.45f) - (ty + 0.15f)) * frac
                boxL(MatId.TIMBER_BARN, su, sy, ladV + 0.36f, 0.28f, 0.08f, 0.78f, 0.68f, 0.52f, 0.34f)
            }

            // MASSIVE OVERHEAD SAND HOPPER BIN (y = +4.95..+7.65m) with riveted dark-iron corners & brimming golden sand!
            // Lower tapered funnel belly
            boxL(MatId.TIMBER_BARN, tu, midY + 0.52f, tv, 3.1f, 0.95f, 2.8f, 0.56f, 0.40f, 0.24f)
            // Upper wide hopper box
            boxL(MatId.TIMBER_BARN, tu, midY + 1.42f, tv, 4.65f, 1.72f, 4.25f, 0.64f, 0.48f, 0.30f)
            // Dark iron reinforcing strapping bands around the hopper
            boxL(MatId.ROOF_SLATE, tu, midY + 1.62f, tv, 4.78f, 0.16f, 4.38f, 0.24f, 0.25f, 0.27f)
            boxL(MatId.ROOF_SLATE, tu, midY + 2.82f, tv, 4.78f, 0.16f, 4.38f, 0.24f, 0.25f, 0.27f)
            // Overflowing golden silica sand mound inside the top of the hopper!
            mb.addCylinderW(
                MatId.DIRT_ROAD, wx(tu, tv), midY + 3.10f, wz(tu, tv),
                1.95f, 0.25f, 1.15f, segs = 8,
                sr = 0.97f, sg = 0.88f, sb = 0.60f,
                capTop = true, custom = CustomWorldMat.STABLE_SAND
            )

            // Upper shelter posts & compact slate gable roof over hopper machinery (peak ~10.6m)
            for (su in floatArrayOf(-2.25f, 2.25f)) {
                for (sv in floatArrayOf(-2.05f, 2.05f)) {
                    boxL(MatId.TIMBER_DARK, tu + su, midY + 3.05f, tv + sv, 0.24f, 1.65f, 0.24f, 0.40f, 0.28f, 0.16f)
                }
            }
            addGableRoofL(
                roofMat = MatId.ROOF_SLATE,
                gableMat = MatId.TIMBER_BARN,
                u = tu, y0 = midY + 4.62f, v = tv,
                sizeU = 5.65f, sizeV = 5.15f, ridgeH = 1.62f,
                ridgeAlongU = true,
                sr = 0.56f, sg = 0.60f, sb = 0.66f,
                gr = 0.58f, gg = 0.44f, gb = 0.28f,
                roofCustom = CustomWorldMat.PALACE_MANSARD
            )

            // INCLINED DUAL-DECK VIBRATING SAND-SIFTING SCREEN CHUTE ("모래 선별 체")
            // Angles east (+u) from tower hopper down toward the graded sand stockpiles
            val scStartU = tu + 2.1f; val scEndU = tu + 6.9f
            val scV = tv - 0.8f
            val scY0 = midY + 1.15f; val scY1 = wy(scEndU, scV) + 1.85f
            for (svOff in floatArrayOf(-0.92f, 0.92f)) {
                addBeamW(MatId.TIMBER_DARK, wx(scStartU, scV + svOff), scY0, wz(scStartU, scV + svOff), wx(scEndU, scV + svOff), scY1, wz(scEndU, scV + svOff), 0.12f, 0.42f, 0.29f, 0.17f)
            }
            // Sloped iron-mesh sifting bed & golden falling sand stream
            mb.addQuadW(
                MatId.ROOF_SLATE,
                wx(scStartU, scV - 0.86f), scY0 - 0.05f, wz(scStartU, scV - 0.86f),
                wx(scStartU, scV + 0.86f), scY0 - 0.05f, wz(scStartU, scV + 0.86f),
                wx(scEndU, scV + 0.86f), scY1 - 0.05f, wz(scEndU, scV + 0.86f),
                wx(scEndU, scV - 0.86f), scY1 - 0.05f, wz(scEndU, scV - 0.86f),
                0f, 0f, 3.2f, 1.4f, 0.34f, 0.35f, 0.38f, doubleSided = true
            )
            // Golden sifted sand layer sliding down the screen chute
            mb.addQuadW(
                MatId.DIRT_ROAD,
                wx(scStartU + 0.2f, scV - 0.68f), scY0 + 0.08f, wz(scStartU + 0.2f, scV - 0.68f),
                wx(scStartU + 0.2f, scV + 0.68f), scY0 + 0.08f, wz(scStartU + 0.2f, scV + 0.68f),
                wx(scEndU - 0.1f, scV + 0.68f), scY1 + 0.08f, wz(scEndU - 0.1f, scV + 0.68f),
                wx(scEndU - 0.1f, scV - 0.68f), scY1 + 0.08f, wz(scEndU - 0.1f, scV - 0.68f),
                0f, 0f, 2.8f, 1.1f, 0.97f, 0.88f, 0.60f, custom = CustomWorldMat.STABLE_SAND, doubleSided = true
            )
            // Support A-frame under the end of the sifting screen
            boxL(MatId.TIMBER_DARK, scEndU - 0.3f, wy(scEndU - 0.3f, scV) - 0.15f, scV - 0.90f, 0.24f, scY1 - wy(scEndU - 0.3f, scV) + 0.25f, 0.24f, 0.42f, 0.30f, 0.18f)
            boxL(MatId.TIMBER_DARK, scEndU - 0.3f, wy(scEndU - 0.3f, scV) - 0.15f, scV + 0.90f, 0.24f, scY1 - wy(scEndU - 0.3f, scV) + 0.25f, 0.24f, 0.42f, 0.30f, 0.18f)

            // GRAVITY MINECART LOADING CHUTE hanging seaward (+v) directly over the narrow-gauge track (v = +1.8)
            val chV0 = tv + 1.4f; val chV1 = 1.85f
            val chY0 = midY + 0.55f; val chY1 = wy(tu, chV1) + 2.35f
            for (suOff in floatArrayOf(-0.62f, 0.62f)) {
                addBeamW(MatId.TIMBER_BARN, wx(tu + suOff, chV0), chY0, wz(tu + suOff, chV0), wx(tu + suOff, chV1), chY1, wz(tu + suOff, chV1), 0.11f, 0.60f, 0.44f, 0.26f)
            }
            mb.addQuadW(
                MatId.DIRT_ROAD,
                wx(tu - 0.52f, chV0), chY0 - 0.06f, wz(tu - 0.52f, chV0),
                wx(tu + 0.52f, chV0), chY0 - 0.06f, wz(tu + 0.52f, chV0),
                wx(tu + 0.52f, chV1), chY1 - 0.06f, wz(tu + 0.52f, chV1),
                wx(tu - 0.52f, chV1), chY1 - 0.06f, wz(tu - 0.52f, chV1),
                0f, 0f, 1.2f, 2.0f, 0.96f, 0.86f, 0.58f, custom = CustomWorldMat.STABLE_SAND, doubleSided = true
            )

            // INCLINED BUCKET-ELEVATOR CONVEYOR TRESTLE descending west (-u) into the excavation pit!
            val cvStartU = -14.2f; val cvEndU = tu - 1.8f
            val cvV = tv - 0.4f
            val cvY0 = wy(cvStartU, cvV) + 0.72f
            val cvY1 = midY + 3.35f
            // Twin heavy sloped timber stringers
            for (svOff in floatArrayOf(-0.68f, 0.68f)) {
                addBeamW(MatId.TIMBER_DARK, wx(cvStartU, cvV + svOff), cvY0, wz(cvStartU, cvV + svOff), wx(cvEndU, cvV + svOff), cvY1, wz(cvEndU, cvV + svOff), 0.13f, 0.44f, 0.30f, 0.18f)
            }
            // Conveyor timber plank trough bed
            mb.addQuadW(
                MatId.TIMBER_BARN,
                wx(cvStartU, cvV - 0.60f), cvY0 + 0.04f, wz(cvStartU, cvV - 0.60f),
                wx(cvStartU, cvV + 0.60f), cvY0 + 0.04f, wz(cvStartU, cvV + 0.60f),
                wx(cvEndU, cvV + 0.60f), cvY1 + 0.04f, wz(cvEndU, cvV + 0.60f),
                wx(cvEndU, cvV - 0.60f), cvY1 + 0.04f, wz(cvEndU, cvV - 0.60f),
                0f, 0f, 4.2f, 0.9f, 0.62f, 0.46f, 0.28f, doubleSided = true
            )
            // 2 Intermediate timber trestle support bents under the conveyor
            for (frac in floatArrayOf(0.32f, 0.66f)) {
                val bu = cvStartU + (cvEndU - cvStartU) * frac
                val byTop = cvY0 + (cvY1 - cvY0) * frac
                val byBot = wy(bu, cvV)
                boxL(MatId.TIMBER_DARK, bu, byBot - 0.16f, cvV - 0.72f, 0.24f, (byTop - byBot) + 0.16f, 0.24f, 0.42f, 0.29f, 0.17f)
                boxL(MatId.TIMBER_DARK, bu, byBot - 0.16f, cvV + 0.72f, 0.24f, (byTop - byBot) + 0.16f, 0.24f, 0.42f, 0.29f, 0.17f)
                boxL(MatId.TIMBER_DARK, bu, byTop - 0.32f, cvV, 0.22f, 0.22f, 1.75f, 0.42f, 0.29f, 0.17f)
            }
            // Lower sand intake hopper box right in the quarry pit
            boxL(MatId.TIMBER_BARN, cvStartU - 0.5f, wy(cvStartU - 0.5f, cvV) - 0.10f, cvV, 2.25f, 1.25f, 2.15f, 0.60f, 0.44f, 0.26f)
            addSandPile(cvStartU - 0.5f, cvV, 1.05f, 0.85f, 0.96f, 0.86f, 0.58f, yExtra = 0.85f, withShadow = false)
            // 7 Iron-bound wooden sand buckets riding up the conveyor carrying golden sand!
            for (bi in 0 until 7) {
                val frac = 0.10f + bi * 0.13f
                val bu = cvStartU + (cvEndU - cvStartU) * frac
                val by = cvY0 + (cvY1 - cvY0) * frac + 0.12f
                boxL(MatId.ROOF_SLATE, bu, by, cvV, 0.56f, 0.36f, 0.98f, 0.28f, 0.30f, 0.33f)
                boxL(MatId.DIRT_ROAD, bu, by + 0.28f, cvV, 0.46f, 0.22f, 0.84f, 0.97f, 0.88f, 0.60f, custom = CustomWorldMat.STABLE_SAND)
            }
        }

        // =====================================================================
        // 3. TWIN TIMBER SAND-MINING DERRICK CRANES ("쌍둥이 채굴 기중기")
        // =====================================================================
        fun buildDerrickCrane(
            cu: Float, cv: Float,
            mastH: Float, jibLen: Float,
            jibDirU: Float, jibDirV: Float,
            bucketDrop: Float
        ) {
            val baseY = wy(cu, cv)
            mb.addShadowQuad(lcx(cu, cv), lcz(cu, cv), 3.4f, 3.4f)
            // Heavy octagonal timber-and-stone slewing plinth
            mb.addCylinderW(MatId.STONE_LIGHT, wx(cu, cv), baseY - 0.22f, wz(cu, cv), 1.55f, 1.32f, 0.92f, 8, 0.86f, 0.84f, 0.78f, custom = CustomWorldMat.PALACE_LIMESTONE)
            // Vertical crane kingpost mast
            mb.addCylinderW(MatId.TIMBER_DARK, wx(cu, cv), baseY + 0.65f, wz(cu, cv), 0.28f, 0.22f, mastH, 8, 0.42f, 0.29f, 0.17f)
            // Iron masthead cap & winch drum at base
            mb.addCylinderW(MatId.ROOF_SLATE, wx(cu, cv), baseY + 0.65f + mastH, wz(cu, cv), 0.32f, 0.28f, 0.32f, 8, 0.24f, 0.26f, 0.28f)
            boxL(MatId.ROOF_SLATE, cu - jibDirU * 0.75f, baseY + 0.95f, cv - jibDirV * 0.75f, 0.78f, 0.68f, 0.78f, 0.26f, 0.28f, 0.30f)

            // Twin diagonal timber backstays anchored to limestone counterweight blocks behind the mast
            val perpU = -jibDirV; val perpV = jibDirU
            for (side in floatArrayOf(-1f, 1f)) {
                val au = cu - jibDirU * 3.4f + perpU * side * 2.1f
                val av = cv - jibDirV * 3.4f + perpV * side * 2.1f
                val ay = wy(au, av)
                boxL(MatId.STONE_LIGHT, au, ay - 0.16f, av, 1.25f, 0.88f, 1.25f, 0.84f, 0.82f, 0.76f, custom = CustomWorldMat.PALACE_LIMESTONE)
                addBeamW(
                    MatId.TIMBER_DARK,
                    wx(cu, cv), baseY + mastH + 0.45f, wz(cu, cv),
                    wx(au, av), ay + 0.62f, wz(au, av),
                    0.12f, 0.44f, 0.30f, 0.18f
                )
            }

            // Angled jib boom reaching out over the sand pit / barge
            val tipU = cu + jibDirU * jibLen
            val tipV = cv + jibDirV * jibLen
            val tipY = baseY + mastH + 1.35f
            addBeamW(
                MatId.TIMBER_BARN,
                wx(cu, cv), baseY + 1.45f, wz(cu, cv),
                wx(tipU, tipV), tipY, wz(tipU, tipV),
                0.16f, 0.64f, 0.48f, 0.30f
            )
            // Upper topping-lift cable from masthead to jib tip
            addBeamW(
                MatId.ROOF_SLATE,
                wx(cu, cv), baseY + mastH + 0.75f, wz(cu, cv),
                wx(tipU, tipV), tipY, wz(tipU, tipV),
                0.045f, 0.30f, 0.30f, 0.32f
            )
            // Hanging hoist cable + pulley block + suspended iron-bound wooden sand scoop bucket!
            val bktY = (tipY - bucketDrop).coerceAtLeast(wy(tipU, tipV) + 1.25f)
            addBeamW(
                MatId.ROOF_SLATE,
                wx(tipU, tipV), tipY - 0.12f, wz(tipU, tipV),
                wx(tipU, tipV), bktY + 0.88f, wz(tipU, tipV),
                0.04f, 0.28f, 0.28f, 0.30f
            )
            // Pulley block & hook
            boxL(MatId.ROOF_SLATE, tipU, bktY + 0.68f, tipV, 0.34f, 0.42f, 0.26f, 0.24f, 0.26f, 0.28f)
            // Suspended wooden clamshell / dredge scoop overflowing with golden sand
            boxL(MatId.TIMBER_DARK, tipU, bktY, tipV, 1.32f, 0.72f, 1.05f, 0.44f, 0.31f, 0.19f)
            mb.addCylinderW(
                MatId.DIRT_ROAD, wx(tipU, tipV), bktY + 0.65f, wz(tipU, tipV),
                0.58f, 0.12f, 0.42f, 7,
                0.97f, 0.88f, 0.60f, capTop = true, custom = CustomWorldMat.STABLE_SAND
            )
        }

        // West Pit Dredge Crane swinging over the excavation pit
        buildDerrickCrane(
            cu = -13.2f, cv = 6.4f,
            mastH = 7.4f, jibLen = 6.2f,
            jibDirU = -0.35f, jibDirV = -0.94f,
            bucketDrop = 4.2f
        )
        // East Pier Loading Crane swinging out over the coastal sand barge
        buildDerrickCrane(
            cu = 11.4f, cv = 13.6f,
            mastH = 6.8f, jibLen = 5.8f,
            jibDirU = 0.48f, jibDirV = 0.88f,
            bucketDrop = 3.8f
        )

        // =====================================================================
        // 4. THREE GRADED CONICAL GOLDEN SILICA SAND STOCKPILES ("등급별 모래 야적장")
        // =====================================================================
        run {
            // Timber divider walls creating 3 tidy industrial grading bays along the inland-east apron
            for (divU in floatArrayOf(1.2f, 7.6f, 13.8f)) {
                val dy = wy(divU, -8.4f)
                boxL(MatId.TIMBER_BARN, divU, dy - 0.14f, -8.4f, 0.34f, 1.55f, 7.2f, 0.62f, 0.46f, 0.28f)
                for (pv in floatArrayOf(-11.8f, -8.4f, -5.0f)) {
                    boxL(MatId.TIMBER_DARK, divU, wy(divU, pv) - 0.16f, pv, 0.26f, 1.95f, 0.26f, 0.42f, 0.30f, 0.18f)
                }
            }
            // Back timber retaining bunker wall behind the 3 sand bays
            boxL(MatId.TIMBER_BARN, 7.5f, wy(7.5f, -12.0f) - 0.14f, -12.0f, 12.8f, 1.75f, 0.36f, 0.62f, 0.46f, 0.28f)

            // Bay 1 (u = 4.4, v = -8.2): Coarse Golden Beach Sand
            addSandPile(4.4f, -8.2f, 3.05f, 3.15f, 0.93f, 0.80f, 0.50f)
            // Bay 2 (u = 10.7, v = -8.2): Washed Sunlit Construction Sand (tallest bright golden heap!)
            addSandPile(10.7f, -8.2f, 3.25f, 3.55f, 0.97f, 0.88f, 0.61f)
            // Bay 3 (u = 5.4, v = -2.2): Fine Refined Glassmaking White-Gold Silica Sand right under the sifting screen!
            addSandPile(5.4f, -2.2f, 2.85f, 2.95f, 0.99f, 0.95f, 0.78f)

            // 2 Handheld wooden inclined sand-sifting riddles ("수동 모래 체") + leaning shovels
            for (rIdx in 0 until 2) {
                val ru = 1.8f + rIdx * 6.8f
                val rv = -4.2f
                val ry = wy(ru, rv)
                // Inclined timber frame with wire mesh
                addBeamW(MatId.TIMBER_DARK, wx(ru - 0.65f, rv), ry + 0.04f, wz(ru - 0.65f, rv), wx(ru - 0.65f, rv - 0.85f), ry + 1.52f, wz(ru - 0.65f, rv - 0.85f), 0.06f, 0.44f, 0.30f, 0.18f)
                addBeamW(MatId.TIMBER_DARK, wx(ru + 0.65f, rv), ry + 0.04f, wz(ru + 0.65f, rv), wx(ru + 0.65f, rv - 0.85f), ry + 1.52f, wz(ru + 0.65f, rv - 0.85f), 0.06f, 0.44f, 0.30f, 0.18f)
                mb.addQuadW(
                    MatId.ROOF_SLATE,
                    wx(ru - 0.60f, rv), ry + 0.10f, wz(ru - 0.60f, rv),
                    wx(ru + 0.60f, rv), ry + 0.10f, wz(ru + 0.60f, rv),
                    wx(ru + 0.60f, rv - 0.80f), ry + 1.46f, wz(ru + 0.60f, rv - 0.80f),
                    wx(ru - 0.60f, rv - 0.80f), ry + 1.46f, wz(ru - 0.60f, rv - 0.80f),
                    0f, 0f, 2f, 2f, 0.40f, 0.42f, 0.45f, doubleSided = true
                )
                // Small pile of freshly sifted sand behind the riddle
                addSandPile(ru, rv - 0.95f, 0.95f, 0.68f, 0.98f, 0.92f, 0.72f, withShadow = false)
            }
        }

        // =====================================================================
        // 5. SAND-WASHING & SETTLING BASIN ("모래 세척·침전 수조") WITH LIVE WATER
        // =====================================================================
        run {
            val bu = 3.2f; val bv = 7.2f
            val by = wy(bu, bv)
            val bw = 7.4f; val bd = 4.4f
            mb.addShadowQuad(lcx(bu, bv), lcz(bu, bv), 4.2f, 2.8f)

            // Raised limestone masonry washing basin perimeter walls + center baffle weir
            boxL(MatId.STONE_LIGHT, bu, by - 0.22f, bv - bd * 0.5f, bw + 0.55f, 0.96f, 0.52f, 0.88f, 0.86f, 0.80f, custom = CustomWorldMat.PALACE_LIMESTONE)
            boxL(MatId.STONE_LIGHT, bu, by - 0.22f, bv + bd * 0.5f, bw + 0.55f, 0.96f, 0.52f, 0.88f, 0.86f, 0.80f, custom = CustomWorldMat.PALACE_LIMESTONE)
            boxL(MatId.STONE_LIGHT, bu - bw * 0.5f, by - 0.22f, bv, 0.52f, 0.96f, bd, 0.88f, 0.86f, 0.80f, custom = CustomWorldMat.PALACE_LIMESTONE)
            boxL(MatId.STONE_LIGHT, bu + bw * 0.5f, by - 0.22f, bv, 0.52f, 0.96f, bd, 0.88f, 0.86f, 0.80f, custom = CustomWorldMat.PALACE_LIMESTONE)
            // Center settling divider weir
            boxL(MatId.TIMBER_DARK, bu, by - 0.14f, bv, 0.28f, 0.76f, bd - 0.45f, 0.44f, 0.30f, 0.18f)
            // Golden submerged sand bed lining the wash basin
            boxL(MatId.DIRT_ROAD, bu, by + 0.04f, bv, bw - 0.48f, 0.16f, bd - 0.48f, 0.88f, 0.78f, 0.54f, custom = CustomWorldMat.STABLE_SAND)

            // Live animated water inside the washing basin (approximate world-axis disk/quads cleanly inside walls)
            val wLx = lcx(bu, bv); val wLz = lcz(bu, bv)
            mb.addWaterDisk(wLx - alongX * 1.65f, wLz - alongZ * 1.65f, 1.65f, yOff = 0.54f, depth = 0.46f, segs = 12)
            mb.addWaterDisk(wLx + alongX * 1.65f, wLz + alongZ * 1.65f, 1.65f, yOff = 0.52f, depth = 0.30f, segs = 12)
            mb.addWaterDisk(wLx, wLz, 1.55f, yOff = 0.53f, depth = 0.38f, segs = 12)

            // Wooden sand-washing agitator paddle wheel straddling the west wash chamber
            val pwU = bu - 1.75f
            boxL(MatId.TIMBER_DARK, pwU, by + 0.65f, bv - bd * 0.5f, 0.26f, 1.35f, 0.26f, 0.42f, 0.29f, 0.17f)
            boxL(MatId.TIMBER_DARK, pwU, by + 0.65f, bv + bd * 0.5f, 0.26f, 1.35f, 0.26f, 0.42f, 0.29f, 0.17f)
            addBeamW(MatId.TIMBER_DARK, wx(pwU, bv - bd * 0.52f), by + 1.72f, wz(pwU, bv - bd * 0.52f), wx(pwU, bv + bd * 0.52f), by + 1.72f, wz(pwU, bv + bd * 0.52f), 0.13f, 0.42f, 0.29f, 0.17f)
            for (p in 0 until 6) {
                val ang = p * (TWO_PI / 6f)
                val pyOff = sin(ang) * 1.05f
                val puOff = cos(ang) * 1.05f
                addBeamW(
                    MatId.TIMBER_BARN,
                    wx(pwU + puOff, bv - 1.35f), by + 1.72f + pyOff, wz(pwU + puOff, bv - 1.35f),
                    wx(pwU + puOff, bv + 1.35f), by + 1.72f + pyOff, wz(pwU + puOff, bv + 1.35f),
                    0.09f, 0.64f, 0.48f, 0.30f
                )
            }
            // Elevated timber intake flume leading from a small wooden coastal pump post into the wash basin
            val pumpU = bu - 4.8f; val pumpV = bv + 1.8f
            val pumpY = wy(pumpU, pumpV)
            boxL(MatId.TIMBER_DARK, pumpU, pumpY - 0.16f, pumpV, 0.95f, 2.35f, 0.95f, 0.44f, 0.30f, 0.18f)
            addBeamW(MatId.TIMBER_BARN, wx(pumpU, pumpV), pumpY + 1.85f, wz(pumpU, pumpV), wx(bu - bw * 0.46f, bv + 0.6f), by + 1.15f, wz(bu - bw * 0.46f, bv + 0.6f), 0.22f, 0.62f, 0.46f, 0.28f)
        }

        // =====================================================================
        // 6. NARROW-GAUGE MINECART RAIL LINE & 3 SAND-LADEN HOPPER CARTS
        // =====================================================================
        run {
            val railV = 1.95f
            val trackGauge = 0.88f

            // Segment A: Main quarry rail along beach (u = -16.8 .. +10.2, v = railV) passing right under the sifting tower chute!
            val segsA = 16
            val uStartA = -16.8f; val uEndA = 10.2f
            val stepA = (uEndA - uStartA) / segsA
            for (i in 0 until segsA) {
                val u0 = uStartA + i * stepA
                val u1 = u0 + stepA
                val um = (u0 + u1) * 0.5f
                val ym = wy(um, railV)
                // Wooden oak crosstie sleepers
                boxL(MatId.TIMBER_DARK, um, ym + 0.02f, railV, 0.24f, 0.11f, 1.55f, 0.42f, 0.30f, 0.18f)
                boxL(MatId.TIMBER_DARK, u0 + stepA * 0.25f, wy(u0 + stepA * 0.25f, railV) + 0.02f, railV, 0.22f, 0.11f, 1.52f, 0.44f, 0.31f, 0.19f)
                // Twin forged-iron rails
                for (svOff in floatArrayOf(-trackGauge * 0.5f, trackGauge * 0.5f)) {
                    addBeamW(
                        MatId.ROOF_SLATE,
                        wx(u0, railV + svOff), wy(u0, railV + svOff) + 0.16f, wz(u0, railV + svOff),
                        wx(u1, railV + svOff), wy(u1, railV + svOff) + 0.16f, wz(u1, railV + svOff),
                        0.055f, 0.34f, 0.36f, 0.40f
                    )
                }
            }
            // Timber rail turntable deck at junction (u = 10.2, v = railV)
            mb.addCylinderW(MatId.TIMBER_BARN, wx(10.2f, railV), wy(10.2f, railV) + 0.02f, wz(10.2f, railV), 1.65f, 1.65f, 0.16f, 10, 0.58f, 0.43f, 0.26f)

            // Segment B: Pier feeder rail running seaward (u = 10.2, v = railV .. +15.0, then continues on jetty!)
            val segsB = 8
            val vStartB = railV; val vEndB = 15.0f
            val stepB = (vEndB - vStartB) / segsB
            for (i in 0 until segsB) {
                val v0 = vStartB + i * stepB
                val v1 = v0 + stepB
                val vm = (v0 + v1) * 0.5f
                boxL(MatId.TIMBER_DARK, 10.2f, wy(10.2f, vm) + 0.02f, vm, 1.55f, 0.11f, 0.24f, 0.42f, 0.30f, 0.18f)
                for (suOff in floatArrayOf(-trackGauge * 0.5f, trackGauge * 0.5f)) {
                    addBeamW(
                        MatId.ROOF_SLATE,
                        wx(10.2f + suOff, v0), wy(10.2f + suOff, v0) + 0.16f, wz(10.2f + suOff, v0),
                        wx(10.2f + suOff, v1), wy(10.2f + suOff, v1) + 0.16f, wz(10.2f + suOff, v1),
                        0.055f, 0.34f, 0.36f, 0.40f
                    )
                }
            }

            /** Detailed 4-wheeled iron-bound sand minecart brimming with golden silica sand. */
            fun addSandMinecart(mu: Float, mv: Float, alongBeach: Boolean, yOverride: Float? = null) {
                val my = yOverride ?: (wy(mu, mv) + 0.18f)
                val rotOff = if (alongBeach) 0f else (PI * 0.5).toFloat()
                mb.addShadowQuad(lcx(mu, mv), lcz(mu, mv), 1.35f, 1.05f)
                // Chassis frame
                boxL(MatId.ROOF_SLATE, mu, my + 0.26f, mv, 2.05f, 0.16f, 1.15f, 0.24f, 0.26f, 0.28f, extraRot = rotOff)
                // Timber-and-iron hopper body
                boxL(MatId.TIMBER_BARN, mu, my + 0.42f, mv, 1.92f, 0.88f, 1.18f, 0.58f, 0.42f, 0.24f, extraRot = rotOff)
                // Iron rim band
                boxL(MatId.ROOF_SLATE, mu, my + 1.24f, mv, 2.02f, 0.10f, 1.26f, 0.26f, 0.28f, 0.32f, extraRot = rotOff)
                // 4 flanged iron wheels
                for (wu in floatArrayOf(-0.62f, 0.62f)) {
                    for (wv in floatArrayOf(-0.56f, 0.56f)) {
                        val duW = if (alongBeach) wu else -wv
                        val dvW = if (alongBeach) wv else wu
                        mb.addCylinderW(MatId.ROOF_SLATE, wx(mu + duW, mv + dvW), my + 0.04f, wz(mu + duW, mv + dvW), 0.28f, 0.28f, 0.14f, 8, 0.24f, 0.26f, 0.30f)
                    }
                }
                // Overflowing golden sand mound inside the minecart!
                mb.addCylinderW(
                    MatId.DIRT_ROAD, wx(mu, mv), my + 1.22f, wz(mu, mv),
                    0.78f, 0.18f, 0.56f, 8,
                    0.97f, 0.88f, 0.60f, capTop = true, custom = CustomWorldMat.STABLE_SAND
                )
            }

            // Cart 1: Filling directly beneath the Sifting Tower loading chute!
            addSandMinecart(-3.6f, railV, alongBeach = true)
            // Cart 2: Loaded in the western excavation pit waiting to roll out
            addSandMinecart(-12.2f, railV, alongBeach = true)
            // Cart 3: Rolling down the pier feeder track toward the coastal barge!
            addSandMinecart(10.2f, 9.2f, alongBeach = false)
        }

        // =====================================================================
        // 7. FOREMAN'S QUARRY OFFICE & SANDBAG WEIGHING SHED ("채굴장 관리소·포장 창고")
        // Center at (u = 16.4, v = -4.2), height ~7.6m (strictly compact & subordinate to Town Hall)
        // =====================================================================
        run {
            val hu = 16.4f; val hv = -4.2f
            val hy = wy(hu, hv)
            mb.addShadowQuad(lcx(hu, hv), lcz(hu, hv), 5.6f, 4.8f)

            // Raised limestone foundation plinth
            boxL(MatId.STONE_LIGHT, hu, hy - 0.35f, hv, 8.8f, 0.96f, 7.2f, 0.90f, 0.88f, 0.82f, custom = CustomWorldMat.PALACE_LIMESTONE)
            // Ground floor: warm Flemish-bond brick walls (CustomWorldMat.MARKET_BRICK)
            boxL(MatId.WALL_BRICK, hu, hy + 0.58f, hv, 8.2f, 2.75f, 6.6f, 0.94f, 0.88f, 0.82f, custom = CustomWorldMat.MARKET_BRICK)
            // Upper half-story: cream plaster with dark oak corner & fascia timbers
            boxL(MatId.WALL_CREAM, hu, hy + 3.30f, hv, 8.35f, 1.35f, 6.75f, 0.96f, 0.93f, 0.86f)
            boxL(MatId.TIMBER_DARK, hu, hy + 3.24f, hv, 8.55f, 0.22f, 6.95f, 0.40f, 0.28f, 0.16f)
            for (su in floatArrayOf(-4.05f, 0f, 4.05f)) {
                for (sv in floatArrayOf(-3.25f, 3.25f)) {
                    boxL(MatId.TIMBER_DARK, hu + su, hy + 0.58f, hv + sv, 0.28f, 4.08f, 0.28f, 0.40f, 0.28f, 0.16f)
                }
            }
            // Slate gable roof (PALACE_MANSARD) + brick corner chimney
            addGableRoofL(
                roofMat = MatId.ROOF_SLATE,
                gableMat = MatId.WALL_CREAM,
                u = hu, y0 = hy + 4.58f, v = hv,
                sizeU = 9.2f, sizeV = 7.6f, ridgeH = 2.65f,
                ridgeAlongU = true,
                sr = 0.58f, sg = 0.62f, sb = 0.68f,
                gr = 0.95f, gg = 0.92f, gb = 0.85f,
                roofCustom = CustomWorldMat.PALACE_MANSARD
            )
            // Warm brick chimney
            boxL(MatId.WALL_BRICK, hu + 2.6f, hy + 4.55f, hv - 1.6f, 0.95f, 3.15f, 0.95f, 0.92f, 0.84f, 0.78f, custom = CustomWorldMat.MARKET_BRICK)
            boxL(MatId.STONE_LIGHT, hu + 2.6f, hy + 7.68f, hv - 1.6f, 1.15f, 0.22f, 1.15f, 0.88f, 0.86f, 0.80f, custom = CustomWorldMat.PALACE_LIMESTONE)

            // Warm glowing office windows facing seaward (+v) and quarry (-u)
            for (wu in floatArrayOf(-2.2f, 2.2f)) {
                boxL(MatId.CANVAS_COLOR, hu + wu, hy + 1.55f, hv + 3.34f, 1.15f, 1.25f, 0.14f, 1.00f, 0.86f, 0.52f)
                boxL(MatId.TIMBER_DARK, hu + wu, hy + 1.48f, hv + 3.39f, 1.32f, 0.12f, 0.16f, 0.40f, 0.28f, 0.16f)
            }
            // Wide barn door facing the quarry (-u)
            boxL(MatId.TIMBER_BARN, hu - 4.14f, hy + 0.66f, hv, 0.16f, 2.35f, 2.15f, 0.56f, 0.40f, 0.24f)

            // Covered Weighing Porch & Striped Linen Awning (CustomWorldMat.MARKET_AWNING) facing the quarry (-u)
            val pu = hu - 5.45f
            boxL(MatId.TIMBER_BARN, pu, hy + 0.28f, hv, 2.45f, 0.34f, 6.2f, 0.64f, 0.48f, 0.30f)
            for (sv in floatArrayOf(-2.8f, 0f, 2.8f)) {
                boxL(MatId.TIMBER_DARK, pu - 1.05f, hy + 0.58f, hv + sv, 0.20f, 2.48f, 0.20f, 0.42f, 0.30f, 0.18f)
            }
            // Sloped woven linen awning canopy over the weighing deck
            mb.addQuadW(
                MatId.CANVAS_COLOR,
                wx(hu - 4.10f, hv - 3.05f), hy + 3.38f, wz(hu - 4.10f, hv - 3.05f),
                wx(hu - 4.10f, hv + 3.05f), hy + 3.38f, wz(hu - 4.10f, hv + 3.05f),
                wx(pu - 1.28f, hv + 3.05f), hy + 2.86f, wz(pu - 1.28f, hv + 3.05f),
                wx(pu - 1.28f, hv - 3.05f), hy + 2.86f, wz(pu - 1.28f, hv - 3.05f),
                0f, 0f, 2.4f, 1.4f, 0.98f, 0.94f, 0.84f,
                custom = CustomWorldMat.MARKET_AWNING, doubleSided = true
            )

            // Stacks of plump tied white/burlap silica sandbags on the porch!
            for (si in 0 until 5) {
                val sv = hv - 2.1f + si * 1.02f
                mb.addEllipsoidW(MatId.CANVAS_COLOR, wx(pu, sv), hy + 0.95f, wz(pu, sv), 0.44f, 0.34f, 0.48f, 3, 6, 0.94f, 0.90f, 0.78f)
                if (si % 2 == 0) {
                    mb.addEllipsoidW(MatId.CANVAS_COLOR, wx(pu + 0.15f, sv + 0.2f), hy + 1.48f, wz(pu + 0.15f, sv + 0.2f), 0.38f, 0.30f, 0.42f, 3, 6, 0.97f, 0.94f, 0.84f)
                }
            }

            // Parked 4-Wheeled Sand Delivery Wagon on the seaward apron of the office
            val wu = hu - 0.8f; val wv = hv + 6.4f
            val wgy = wy(wu, wv)
            mb.addShadowQuad(lcx(wu, wv), lcz(wu, wv), 2.15f, 1.45f)
            boxL(MatId.TIMBER_BARN, wu, wgy + 0.62f, wv, 3.15f, 0.78f, 1.65f, 0.58f, 0.42f, 0.24f)
            for (duW in floatArrayOf(-1.05f, 1.05f)) {
                for (dvW in floatArrayOf(-0.92f, 0.92f)) {
                    mb.addCylinderW(MatId.TIMBER_DARK, wx(wu + duW, wv + dvW), wgy + 0.04f, wz(wu + duW, wv + dvW), 0.46f, 0.46f, 0.14f, 8, 0.38f, 0.26f, 0.16f)
                }
            }
            // Heaped golden sand & burlap sacks inside the delivery wagon
            mb.addCylinderW(MatId.DIRT_ROAD, wx(wu - 0.35f, wv), wgy + 1.32f, wz(wu - 0.35f, wv), 0.88f, 0.22f, 0.62f, 8, 0.97f, 0.88f, 0.60f, capTop = true, custom = CustomWorldMat.STABLE_SAND)
            mb.addEllipsoidW(MatId.CANVAS_COLOR, wx(wu + 0.85f, wv), wgy + 1.56f, wz(wu + 0.85f, wv), 0.52f, 0.36f, 0.56f, 3, 6, 0.95f, 0.91f, 0.80f)
        }

        // =====================================================================
        // 8. COASTAL TIMBER LOADING JETTY & MOORED FLAT-BOTTOMED SAND BARGE
        // Jetty extends seaward from (u = 10.2, v = 14.5 .. 31.8) directly into the surf!
        // =====================================================================
        run {
            val pierU = 10.2f
            val deckY = (wy(pierU, 14.5f) + 0.78f).coerceAtLeast(1.75f)
            val pierHalfW = 2.25f

            for (seg in 0 until 6) {
                val pv = 15.6f + seg * 3.1f
                val bedY = wy(pierU, pv).coerceAtLeast(-2.4f)
                // Twin heavy oak pilings driven deep into the sandy seabed
                for (suOff in floatArrayOf(-pierHalfW + 0.28f, pierHalfW - 0.28f)) {
                    mb.addCylinderW(
                        MatId.TIMBER_DARK,
                        wx(pierU + suOff, pv), bedY - 1.4f, wz(pierU + suOff, pv),
                        0.26f, 0.23f, (deckY - bedY) + 1.95f,
                        7, 0.40f, 0.28f, 0.17f
                    )
                }
                // Cross-cap beam & weathered timber plank deck
                boxL(MatId.TIMBER_DARK, pierU, deckY - 0.26f, pv, pierHalfW * 2f + 0.25f, 0.26f, 0.34f, 0.42f, 0.30f, 0.18f)
                boxL(MatId.TIMBER_BARN, pierU, deckY, pv, pierHalfW * 2f, 0.22f, 3.18f, 0.66f, 0.50f, 0.32f)
                // Narrow-gauge iron rails continuing straight out along the jetty deck!
                for (suOff in floatArrayOf(-0.44f, 0.44f)) {
                    boxL(MatId.ROOF_SLATE, pierU + suOff, deckY + 0.22f, pv, 0.10f, 0.09f, 3.16f, 0.34f, 0.36f, 0.40f)
                }
                // Timber mooring bollards along the barge-facing (+u) pier edge
                if (seg == 1 || seg == 3 || seg == 5) {
                    mb.addCylinderW(MatId.TIMBER_DARK, wx(pierU + pierHalfW - 0.32f, pv), deckY + 0.22f, wz(pierU + pierHalfW - 0.32f, pv), 0.18f, 0.16f, 0.72f, 7, 0.34f, 0.24f, 0.14f)
                }
            }
            // End-of-pier timber rail bumper stop & overhanging wooden barge-loading chute
            boxL(MatId.TIMBER_DARK, pierU, deckY + 0.22f, 32.5f, 2.15f, 0.85f, 0.36f, 0.42f, 0.29f, 0.17f)

            // MOORED FLAT-BOTTOMED WOODEN SAND BARGE ("모래 운반 바지선") beside the pier!
            val bu = pierU + 5.15f; val bv = 24.8f
            val waterY = 0.05f
            // Flat-bottomed oak barge hull floating at sea level
            boxL(MatId.TIMBER_DARK, bu, waterY - 0.55f, bv, 4.15f, 1.38f, 10.6f, 0.44f, 0.30f, 0.18f)
            // Tapered bow (+v) & stern (-v) prows
            boxL(MatId.TIMBER_DARK, bu, waterY - 0.35f, bv + 5.85f, 3.05f, 1.18f, 1.55f, 0.42f, 0.29f, 0.17f)
            boxL(MatId.TIMBER_DARK, bu, waterY - 0.35f, bv - 5.85f, 3.25f, 1.22f, 1.45f, 0.42f, 0.29f, 0.17f)
            // Deck rim & raised timber cargo-hold coaming walls
            boxL(MatId.TIMBER_BARN, bu, waterY + 0.82f, bv, 4.35f, 0.20f, 10.8f, 0.64f, 0.48f, 0.30f)
            boxL(MatId.TIMBER_BARN, bu - 1.72f, waterY + 1.02f, bv + 0.4f, 0.26f, 0.72f, 7.2f, 0.58f, 0.42f, 0.25f)
            boxL(MatId.TIMBER_BARN, bu + 1.72f, waterY + 1.02f, bv + 0.4f, 0.26f, 0.72f, 7.2f, 0.58f, 0.42f, 0.25f)
            boxL(MatId.TIMBER_BARN, bu, waterY + 1.02f, bv + 4.0f, 3.70f, 0.72f, 0.26f, 0.58f, 0.42f, 0.25f)
            boxL(MatId.TIMBER_BARN, bu, waterY + 1.02f, bv - 3.2f, 3.70f, 0.72f, 0.26f, 0.58f, 0.42f, 0.25f)
            // HUGE DOUBLE-PEAKED GOLDEN SAND CARGO PILED HIGH INSIDE THE BARGE!
            for (svOff in floatArrayOf(-1.2f, 1.85f)) {
                mb.addCylinderW(
                    MatId.DIRT_ROAD,
                    wx(bu, bv + svOff), waterY + 1.05f, wz(bu, bv + svOff),
                    1.62f, 0.24f, 1.78f, 10,
                    0.97f, 0.88f, 0.59f, capTop = true, custom = CustomWorldMat.STABLE_SAND
                )
            }
            // Small aft crew wheelhouse cabin on stern (-v)
            boxL(MatId.WALL_CREAM, bu, waterY + 1.02f, bv - 4.75f, 2.35f, 1.68f, 2.05f, 0.94f, 0.90f, 0.82f)
            boxL(MatId.ROOF_TERRACOTTA, bu, waterY + 2.68f, bv - 4.75f, 2.65f, 0.26f, 2.35f, 0.84f, 0.42f, 0.26f)
            boxL(MatId.CANVAS_COLOR, bu, waterY + 1.62f, bv - 3.70f, 1.15f, 0.65f, 0.12f, 1.00f, 0.86f, 0.52f)
            // Taut hemp mooring lines tying the sand barge to the wooden pier bollards
            addBeamW(MatId.CANVAS_COLOR, wx(pierU + pierHalfW - 0.32f, 18.7f), deckY + 0.65f, wz(pierU + pierHalfW - 0.32f, 18.7f), wx(bu - 1.95f, bv - 4.2f), waterY + 1.08f, wz(bu - 1.95f, bv - 4.2f), 0.045f, 0.80f, 0.72f, 0.54f)
            addBeamW(MatId.CANVAS_COLOR, wx(pierU + pierHalfW - 0.32f, 28.0f), deckY + 0.65f, wz(pierU + pierHalfW - 0.32f, 28.0f), wx(bu - 1.95f, bv + 3.8f), waterY + 1.08f, wz(bu - 1.95f, bv + 3.8f), 0.045f, 0.80f, 0.72f, 0.54f)
        }

        // =====================================================================
        // 9. SEVEN SCULPTED ANNO-SCALE SAND QUARRY WORKERS ("모래 채굴 인부")
        // =====================================================================
        fun addQuarryWorker(
            wu: Float, wv: Float,
            shirtR: Float, shirtG: Float, shirtB: Float,
            hasShovel: Boolean = true,
            yOverride: Float? = null
        ) {
            val px = wx(wu, wv); val pz = wz(wu, wv)
            val py = yOverride ?: wy(wu, wv)
            // Boots & trousers
            mb.addCylinderW(MatId.TIMBER_DARK, px - 0.12f, py, pz, 0.11f, 0.10f, 0.74f, 6, 0.32f, 0.28f, 0.24f)
            mb.addCylinderW(MatId.TIMBER_DARK, px + 0.12f, py, pz, 0.11f, 0.10f, 0.74f, 6, 0.32f, 0.28f, 0.24f)
            // Linen work tunic / vest
            mb.addCylinderW(MatId.CANVAS_COLOR, px, py + 0.72f, pz, 0.24f, 0.22f, 0.62f, 7, shirtR, shirtG, shirtB)
            // Head
            mb.addEllipsoidW(MatId.WALL_CREAM, px, py + 1.50f, pz, 0.16f, 0.18f, 0.16f, 4, 6, 0.92f, 0.78f, 0.64f)
            // Wide-brimmed golden coastal straw sun-hat!
            mb.addCylinderW(MatId.CANVAS_COLOR, px, py + 1.62f, pz, 0.36f, 0.34f, 0.06f, 8, 0.90f, 0.78f, 0.46f)
            mb.addCylinderW(MatId.CANVAS_COLOR, px, py + 1.68f, pz, 0.19f, 0.15f, 0.14f, 8, 0.88f, 0.74f, 0.42f)
            // Wooden sand shovel held upright beside the worker
            if (hasShovel) {
                addBeamW(MatId.TIMBER_DARK, px + 0.30f, py + 0.08f, pz + 0.10f, px + 0.46f, py + 1.42f, pz + 0.22f, 0.038f, 0.50f, 0.36f, 0.20f)
                boxL(MatId.ROOF_SLATE, wu + 0.30f, py + 0.04f, wv + 0.10f, 0.28f, 0.32f, 0.08f, 0.42f, 0.44f, 0.48f)
            }
        }

        // Workers across the pit, sifting deck, sand stockpiles, washing basin, office & pier
        addQuarryWorker(-15.8f, -3.4f, 0.88f, 0.82f, 0.68f, hasShovel = true)   // Pit shoveler 1
        addQuarryWorker(-11.4f, -4.8f, 0.42f, 0.58f, 0.76f, hasShovel = true)   // Pit shoveler 2
        addQuarryWorker(-3.6f, 0.4f, 0.76f, 0.42f, 0.30f, hasShovel = false, yOverride = wy(-3.6f, -2.4f) + 4.88f) // Sifting tower operator on catwalk
        addQuarryWorker(2.8f, -3.5f, 0.86f, 0.76f, 0.52f, hasShovel = true)     // Silica sifter
        addQuarryWorker(4.8f, 4.4f, 0.38f, 0.64f, 0.56f, hasShovel = false)     // Wash basin tender
        addQuarryWorker(10.6f, -2.2f, 0.72f, 0.34f, 0.34f, hasShovel = false)   // Foreman at weighing porch
        val pierDeckY = (wy(10.2f, 14.5f) + 0.78f).coerceAtLeast(1.75f) + 0.22f
        addQuarryWorker(9.0f, 23.2f, 0.36f, 0.52f, 0.74f, hasShovel = true, yOverride = pierDeckY) // Pier barge loader

        // Pair of wooden wheelbarrows overflowing with golden sand near the grading bays
        for (wbIdx in 0 until 2) {
            val bu = if (wbIdx == 0) 0.5f else 8.8f
            val bv = if (wbIdx == 0) -6.2f else -3.8f
            val by = wy(bu, bv)
            boxL(MatId.TIMBER_BARN, bu, by + 0.32f, bv, 1.05f, 0.44f, 0.68f, 0.60f, 0.44f, 0.26f)
            mb.addCylinderW(MatId.DIRT_ROAD, wx(bu, bv), by + 0.70f, wz(bu, bv), 0.38f, 0.08f, 0.28f, 7, 0.97f, 0.88f, 0.60f, capTop = true, custom = CustomWorldMat.STABLE_SAND)
            mb.addCylinderW(MatId.TIMBER_DARK, wx(bu + 0.65f, bv), by + 0.04f, wz(bu + 0.65f, bv), 0.26f, 0.26f, 0.10f, 8, 0.38f, 0.26f, 0.16f)
        }

        val (chunks, shadows, water) = mb.build()
        return WorldSandQuarryData(chunks, shadows, water)
    }
}
