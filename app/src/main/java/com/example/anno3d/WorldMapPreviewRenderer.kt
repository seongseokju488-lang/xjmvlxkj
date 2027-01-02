package com.example.anno3d

import android.graphics.Bitmap
import android.graphics.Color
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * High-definition aerial 3D satellite/relief world map renderer for MapSelectionScreen.
 *
 * Replaces low-resolution pixelated minimap upscaling with a two-pass super-resolution pipeline:
 * 1) Samples exact WorldGeography elevation, signed coastline mask, biome albedos, rivers, reefs,
 *    and rock/snow/lava weights on a compact base grid, then dilates land albedo across shorelines
 *    to eliminate dark ocean color bleeding.
 * 2) Synthesizes a razor-sharp 2.5x–3x HD map (900x720 / 960x640 / 1000x500) using Catmull-Rom
 *    bicubic elevation & coastline interpolation, sub-pixel anti-aliased shorelines, 3D directional
 *    sunlight + sky-fill relief shading, 4-step terrain cast shadows, ridged alpine micro-detail,
 *    forest canopy & meadow micro-textures, multi-depth sunlit ocean bathymetry with coastal surf,
 *    and delicate high-altitude atmospheric perspective.
 */
object WorldMapPreviewRenderer {

    fun generateHdPreviewBitmap(pool: ExecutorService? = null): Bitmap {
        val isRealEarth = WorldGeography.isRealEarthMode
        val isCentralSea = WorldGeography.isCentralSeaMode
        val isFourContinents = WorldGeography.isFourContinentsMode
        val isDonutContinent = WorldGeography.isDonutContinentMode
        val isTemperateUnified = WorldGeography.isTemperateUnifiedStyle

        val sw: Int
        val sh: Int
        val outW: Int
        val outH: Int
        when {
            isRealEarth -> {
                sw = 400; sh = 200
                outW = 1000; outH = 500
            }
            isDonutContinent -> {
                sw = 300; sh = 300
                outW = 760; outH = 760
            }
            isCentralSea || isFourContinents -> {
                sw = 360; sh = 240
                outW = 960; outH = 640
            }
            else -> {
                sw = 300; sh = 240
                outW = 900; outH = 720
            }
        }

        val gridCount = sw * sh
        val gHeight = FloatArray(gridCount)
        val gCoast = FloatArray(gridCount)
        val gR = FloatArray(gridCount)
        val gG = FloatArray(gridCount)
        val gB = FloatArray(gridCount)
        val gRiver = FloatArray(gridCount)
        val gRock = FloatArray(gridCount)
        val gSandSnow = FloatArray(gridCount)
        val gLava = FloatArray(gridCount)
        val gReef = FloatArray(gridCount)
        val gLandFlag = ByteArray(gridCount)

        val worldW = WorldGeography.activeWorldWidth
        val worldD = WorldGeography.activeWorldDepth
        val reefSitesSnap = WorldGeography.coralReefSites

        fun sampleBaseRows(yStart: Int, yEnd: Int) {
            for (py in yStart until yEnd) {
                val wz = ((py + 0.5f) / sh - 0.5f) * worldD
                val rowOff = py * sw
                for (px in 0 until sw) {
                    val wx = ((px + 0.5f) / sw - 0.5f) * worldW
                    val i = rowOff + px
                    val mask = WorldGeography.continentMask(wx, wz)
                    val s = WorldGeography.sampleTerrain(wx, wz)
                    gCoast[i] = mask
                    gHeight[i] = s.height

                    val isFreshWater = mask > 0f && s.biome == WorldBiome.RIVER_LAKE && s.waterDepth > 0.18f
                    if (mask > 0f) {
                        gLandFlag[i] = 1
                        gR[i] = s.r
                        gG[i] = s.g
                        gB[i] = s.b
                        gRock[i] = s.rockWeight
                        gSandSnow[i] = s.sandSnowWeight
                        gLava[i] = s.lavaGlow
                        gRiver[i] = if (isFreshWater) {
                            (s.waterDepth * 0.22f).coerceIn(0.45f, 1.0f)
                        } else {
                            0f
                        }
                    } else {
                        gLandFlag[i] = 0
                        gR[i] = 0.34f
                        gG[i] = 0.44f
                        gB[i] = 0.24f
                        // Compute coastal tropical/coral reef glow for turquoise shallows
                        val depthNorm = (-mask * 2.25f).coerceIn(0f, 1f)
                        var reef = 0f
                        if (depthNorm < 0.45f) {
                            if (!isTemperateUnified && s.biome == WorldBiome.CORAL_REEF) {
                                reef = (1f - smoothstep(0.02f, 0.38f, depthNorm)) * 0.85f
                            }
                            if (mask > -0.35f) {
                                for (cr in reefSitesSnap) {
                                    val dx = wx - cr.x
                                    val dz = wz - cr.z
                                    val bound = cr.radius * 3.4f
                                    if (abs(dx) < bound && abs(dz) < bound) {
                                        val d = sqrt(dx * dx + dz * dz)
                                        val g = 1f - smoothstep(cr.radius * 0.7f, bound, d)
                                        if (g > reef) reef = g
                                    }
                                }
                            }
                        }
                        gReef[i] = reef.coerceIn(0f, 1f)
                    }
                }
            }
        }

        if (pool != null) {
            val strips = 4
            val futs = ArrayList<java.util.concurrent.Future<Unit>>(strips)
            for (s in 0 until strips) {
                val y0 = (sh * s) / strips
                val y1 = (sh * (s + 1)) / strips
                futs.add(pool.submit(Callable { sampleBaseRows(y0, y1) }))
            }
            for (f in futs) f.get()
        } else {
            sampleBaseRows(0, sh)
        }

        // Morphological 2-pass dilation of land albedo & weights into adjacent ocean cells
        // so bicubic/bilinear filtering across coastlines never bleeds ocean dark blue onto beaches!
        val dilFlag = gLandFlag.copyOf()
        val nextFlag = ByteArray(gridCount)
        repeat(2) {
            System.arraycopy(dilFlag, 0, nextFlag, 0, gridCount)
            for (y in 0 until sh) {
                val row = y * sw
                val yPrev = max(0, y - 1) * sw
                val yNext = min(sh - 1, y + 1) * sw
                for (x in 0 until sw) {
                    val idx = row + x
                    if (dilFlag[idx].toInt() != 0) continue
                    var sr = 0f
                    var sg = 0f
                    var sb = 0f
                    var sRock = 0f
                    var sSand = 0f
                    var cnt = 0
                    val xPrev = max(0, x - 1)
                    val xNext = min(sw - 1, x + 1)
                    val n0 = row + xPrev
                    val n1 = row + xNext
                    val n2 = yPrev + x
                    val n3 = yNext + x
                    if (dilFlag[n0].toInt() != 0) {
                        sr += gR[n0]; sg += gG[n0]; sb += gB[n0]; sRock += gRock[n0]; sSand += gSandSnow[n0]; cnt++
                    }
                    if (dilFlag[n1].toInt() != 0) {
                        sr += gR[n1]; sg += gG[n1]; sb += gB[n1]; sRock += gRock[n1]; sSand += gSandSnow[n1]; cnt++
                    }
                    if (dilFlag[n2].toInt() != 0) {
                        sr += gR[n2]; sg += gG[n2]; sb += gB[n2]; sRock += gRock[n2]; sSand += gSandSnow[n2]; cnt++
                    }
                    if (dilFlag[n3].toInt() != 0) {
                        sr += gR[n3]; sg += gG[n3]; sb += gB[n3]; sRock += gRock[n3]; sSand += gSandSnow[n3]; cnt++
                    }
                    if (cnt > 0) {
                        val inv = 1f / cnt
                        gR[idx] = sr * inv
                        gG[idx] = sg * inv
                        gB[idx] = sb * inv
                        gRock[idx] = sRock * inv
                        gSandSnow[idx] = sSand * inv
                        nextFlag[idx] = 1
                    }
                }
            }
            System.arraycopy(nextFlag, 0, dilFlag, 0, gridCount)
        }

        val outPixels = IntArray(outW * outH)
        val scaleX = sw.toFloat() / outW.toFloat()
        val scaleY = sh.toFloat() / outH.toFloat()
        // Keep real Earth coastlines faithful while adding crisp organic detail on fantasy continents
        val coastPerturbAmp = if (isRealEarth) 0.0022f else 0.0052f
        val reliefScale = when {
            isRealEarth -> 0.048f
            isCentralSea -> 0.056f
            else -> 0.052f
        }

        // Golden NW Anno-1800 afternoon sun direction (normalized)
        val sunX = -0.58f
        val sunY = 0.56f
        val sunZ = -0.59f

        fun renderHdRows(yStart: Int, yEnd: Int) {
            val invOutW = 1f / outW.toFloat()
            val invOutH = 1f / outH.toFloat()
            for (py in yStart until yEnd) {
                val vNorm = (py + 0.5f) * invOutH
                val gy = (py + 0.5f) * scaleY - 0.5f
                val rowOut = py * outW
                val edgeDy = abs(vNorm - 0.5f) * 2f

                for (px in 0 until outW) {
                    val uNorm = (px + 0.5f) * invOutW
                    val gx = (px + 0.5f) * scaleX - 0.5f

                    // High-frequency organic coordinates for crisp aerial micro-detail
                    val fx = uNorm * 46f
                    val fy = vNorm * 34f
                    val microFbm = fbm2(fx, fy)
                    val fineNoise = valueNoise(fx * 2.8f + 13.7f, fy * 2.8f - 9.1f)
                    val ridgedMicro = 1f - abs(fbm2(fx * 1.45f + 5.1f, fy * 1.45f + 3.4f) * 2f - 1f)

                    // Smooth Catmull-Rom elevation & signed coastline SDF
                    val baseCoast = sampleCatmullRom(gCoast, sw, sh, gx, gy)
                    val coastDetail = (microFbm - 0.5f) * 2f * coastPerturbAmp
                    val coast = baseCoast + coastDetail

                    val hC = sampleCatmullRom(gHeight, sw, sh, gx, gy)
                    val hL = sampleBilinear(gHeight, sw, sh, gx - 0.65f, gy)
                    val hR = sampleBilinear(gHeight, sw, sh, gx + 0.65f, gy)
                    val hU = sampleBilinear(gHeight, sw, sh, gx, gy - 0.65f)
                    val hD = sampleBilinear(gHeight, sw, sh, gx, gy + 0.65f)

                    // Sub-pixel anti-aliased shoreline blend (0 = ocean, 1 = land)
                    val landAlpha = smoothstep(-0.0028f, 0.0028f, coast)

                    // ==================== 1. OCEAN / BATHYMETRY SHADING ====================
                    var seaR = 0f
                    var seaG = 0f
                    var seaB = 0f
                    if (landAlpha < 0.998f) {
                        val depthRaw = (-coast).coerceAtLeast(0f)
                        val shallowT = (depthRaw * 11.5f).coerceIn(0f, 1f)
                        val midT = (depthRaw * 3.1f).coerceIn(0f, 1f)
                        val abyssT = (depthRaw * 1.35f).coerceIn(0f, 1f)
                        val reef = sampleBilinear(gReef, sw, sh, gx, gy)

                        // Multi-band realistic Mediterranean/Anno-1800 ocean palette
                        var r = lerp(0.18f, 0.078f, shallowT)
                        var g = lerp(0.62f, 0.355f, shallowT)
                        var b = lerp(0.68f, 0.525f, shallowT)

                        r = lerp(r, 0.044f, midT)
                        g = lerp(g, 0.215f, midT)
                        b = lerp(b, 0.395f, midT)

                        r = lerp(r, 0.025f, abyssT * 0.85f)
                        g = lerp(g, 0.118f, abyssT * 0.85f)
                        b = lerp(b, 0.258f, abyssT * 0.85f)

                        // Luminous turquoise coral reef & lagoon shelves
                        val lagoonMask = (1f - smoothstep(0.01f, 0.16f, depthRaw))
                        val turquoise = max(reef * 0.85f, lagoonMask * 0.42f).coerceIn(0f, 1f)
                        r = lerp(r, 0.19f, turquoise * 0.58f)
                        g = lerp(g, 0.72f, turquoise * 0.62f)
                        b = lerp(b, 0.74f, turquoise * 0.58f)

                        // Subtle 3D seabed bathymetric slope relief
                        val seaDx = (hR - hL) * 0.010f
                        val seaDz = (hD - hU) * 0.010f
                        val bathyShade = (1f + (-seaDx * sunX - seaDz * sunZ) * 0.28f).coerceIn(0.84f, 1.18f)
                        r *= bathyShade
                        g *= bathyShade
                        b *= bathyShade

                        // Fine sunlit ocean swell micro-shimmer + broad NW solar glint
                        val wave = valueNoise(uNorm * 140f + microFbm * 2.4f, vNorm * 185f)
                        val swell = (wave - 0.5f) * 0.045f
                        val glintDist = hypot2((uNorm - 0.26f) * 1.1f, (vNorm - 0.24f) * 1.35f)
                        val sunGlint = (1f - smoothstep(0.05f, 0.78f, glintDist)) * (0.095f + wave * 0.055f)
                        r += swell * 0.45f + sunGlint * 0.88f
                        g += swell * 0.75f + sunGlint * 0.95f
                        b += swell * 0.88f + sunGlint * 0.92f

                        // Delicate crisp white coastal surf foam + secondary offshore swell ring
                        val surf1 = (1f - smoothstep(0.0f, 0.0115f, depthRaw)) * (0.68f + fineNoise * 0.32f)
                        val surf2 = smoothstep(0.014f, 0.022f, depthRaw) *
                            (1f - smoothstep(0.022f, 0.032f, depthRaw)) *
                            (0.24f + fineNoise * 0.16f)
                        val foam = (surf1 * 0.62f + surf2 * 0.45f).coerceIn(0f, 0.76f)
                        seaR = lerp(r, 0.90f, foam)
                        seaG = lerp(g, 0.96f, foam)
                        seaB = lerp(b, 0.99f, foam)
                    }

                    // ==================== 2. LAND 3D AERIAL RELIEF SHADING ====================
                    var landR = 0f
                    var landG = 0f
                    var landB = 0f
                    if (landAlpha > 0.002f) {
                        var ar = sampleBilinear(gR, sw, sh, gx, gy)
                        var ag = sampleBilinear(gG, sw, sh, gx, gy)
                        var ab = sampleBilinear(gB, sw, sh, gx, gy)
                        val river = sampleBilinear(gRiver, sw, sh, gx, gy)
                        val rock = sampleBilinear(gRock, sw, sh, gx, gy)
                        val sandSnow = sampleBilinear(gSandSnow, sw, sh, gx, gy)
                        val lava = sampleBilinear(gLava, sw, sh, gx, gy)

                        // Compute 3D terrain normal + high-frequency alpine ridge micro-normal
                        val elevPos = hC.coerceAtLeast(0f)
                        val mtnFactor = smoothstep(18f, 115f, elevPos)
                        val microRidgeGrad = (ridgedMicro - 0.5f) * mtnFactor * 0.42f
                        val dx = (hR - hL) * reliefScale + microRidgeGrad * 0.55f
                        val dz = (hD - hU) * reliefScale + (fineNoise - 0.5f) * mtnFactor * 0.28f
                        val invLen = 1f / sqrt(dx * dx + 1f + dz * dz)
                        val nx = -dx * invLen
                        val ny = invLen
                        val nz = -dz * invLen
                        val slope = 1f - ny

                        // Warm coastal golden beach rim on gentle shorelines; rocky sea-cliff on steep coasts
                        val beachBand = (1f - smoothstep(0.002f, 0.024f, coast)) * (1f - smoothstep(0.09f, 0.28f, slope))
                        if (beachBand > 0.01f && river < 0.25f) {
                            ar = lerp(ar, 0.85f, beachBand * 0.52f)
                            ag = lerp(ag, 0.78f, beachBand * 0.52f)
                            ab = lerp(ab, 0.58f, beachBand * 0.48f)
                        }

                        // Organic 3D micro-detail: lush forest canopy mottling, pastoral fields & rocky cliff strata
                        val greenness = (ag - max(ar, ab) * 0.85f).coerceIn(0f, 1f)
                        val canopyDapple = (microFbm - 0.5f) * 0.16f + (fineNoise - 0.5f) * 0.10f
                        if (greenness > 0.02f) {
                            // Sunlit Anno-1800 pastoral & emerald canopy richness
                            ar = (ar * 1.04f + canopyDapple * 0.65f).coerceIn(0f, 1f)
                            ag = (ag * 1.09f + canopyDapple * 0.92f).coerceIn(0f, 1f)
                            ab = (ab * 0.96f + canopyDapple * 0.45f).coerceIn(0f, 1f)
                        } else {
                            // Desert ripples, red canyon strata, tundra/glacier texture
                            val grain = (fineNoise - 0.5f) * 0.09f + (ridgedMicro - 0.5f) * 0.08f
                            ar = (ar + grain).coerceIn(0f, 1f)
                            ag = (ag + grain * 0.95f).coerceIn(0f, 1f)
                            ab = (ab + grain * 0.88f).coerceIn(0f, 1f)
                        }

                        // Exposed sunlit limestone/granite rock on steep slopes
                        val cliffMix = max(rock * 0.45f, smoothstep(0.20f, 0.52f, slope) * 0.65f).coerceIn(0f, 0.75f)
                        if (cliffMix > 0.02f) {
                            val rockTone = 0.48f + ridgedMicro * 0.16f
                            ar = lerp(ar, rockTone * 1.04f, cliffMix * 0.55f)
                            ag = lerp(ag, rockTone * 1.00f, cliffMix * 0.55f)
                            ab = lerp(ab, rockTone * 0.94f, cliffMix * 0.52f)
                        }

                        // Crisp snow-dusted alpine peaks on high elevations
                        val snowMask = max(
                            smoothstep(165f, 255f, elevPos + ridgedMicro * 24f) * (1f - slope * 0.7f),
                            if (sandSnow > 0.65f && ab > 0.68f) (sandSnow - 0.65f) * 1.4f else 0f
                        ).coerceIn(0f, 0.88f)
                        if (snowMask > 0.01f) {
                            ar = lerp(ar, 0.93f, snowMask)
                            ag = lerp(ag, 0.96f, snowMask)
                            ab = lerp(ab, 0.99f, snowMask)
                        }

                        // 4-step directional NW cast shadow raymarch along heightfield for genuine 3D mountain depth!
                        var shadow = 1.0f
                        if (elevPos > 4f) {
                            var maxAngle = 0f
                            // Step toward NW sun (-0.85, -0.75) in base-grid cells
                            val h1 = sampleBilinear(gHeight, sw, sh, gx - 1.0f, gy - 0.9f)
                            val h2 = sampleBilinear(gHeight, sw, sh, gx - 2.2f, gy - 2.0f)
                            val h3 = sampleBilinear(gHeight, sw, sh, gx - 3.8f, gy - 3.4f)
                            val h4 = sampleBilinear(gHeight, sw, sh, gx - 5.6f, gy - 5.0f)
                            maxAngle = max(maxAngle, (h1 - elevPos) * 0.032f)
                            maxAngle = max(maxAngle, (h2 - elevPos) * 0.017f)
                            maxAngle = max(maxAngle, (h3 - elevPos) * 0.011f)
                            maxAngle = max(maxAngle, (h4 - elevPos) * 0.008f)
                            shadow = (1f - smoothstep(0.18f, 1.05f, maxAngle) * 0.34f)
                        }

                        // Valley ambient occlusion from local Laplacian curvature
                        val avgNeighbors = (hL + hR + hU + hD) * 0.25f
                        val curvature = ((elevPos - avgNeighbors) * 0.018f).coerceIn(-0.14f, 0.14f)
                        val ao = (1f + curvature).coerceIn(0.86f, 1.12f)

                        // Physical key sunlight + cool sky-blue hemisphere ambient fill
                        val ndl = (nx * sunX + ny * sunY + nz * sunZ).coerceIn(0f, 1f)
                        val direct = ndl * shadow
                        val amb = 0.44f * ao
                        val litR = amb * 0.78f + direct * 1.18f
                        val litG = amb * 0.88f + direct * 1.11f
                        val litB = amb * 1.06f + direct * 0.97f

                        landR = (ar * litR).coerceIn(0f, 1f)
                        landG = (ag * litG).coerceIn(0f, 1f)
                        landB = (ab * litB).coerceIn(0f, 1f)

                        // Crisp sunlit freshwater rivers & lakes with dark emerald riparian banks
                        val riverSoft = smoothstep(0.16f, 0.62f, river)
                        val bankHalo = smoothstep(0.05f, 0.22f, river) * (1f - riverSoft)
                        if (bankHalo > 0.01f) {
                            landR *= (1f - bankHalo * 0.18f)
                            landG *= (1f - bankHalo * 0.05f)
                            landB *= (1f - bankHalo * 0.14f)
                        }
                        if (riverSoft > 0.01f) {
                            val riverSheen = 0.88f + fineNoise * 0.16f
                            landR = lerp(landR, 0.10f * riverSheen, riverSoft)
                            landG = lerp(landG, 0.49f * riverSheen, riverSoft)
                            landB = lerp(landB, 0.62f * riverSheen, riverSoft)
                        }

                        // Active volcanic caldera glow
                        if (lava > 0.04f) {
                            landR = lerp(landR, 1.00f, lava * 0.85f)
                            landG = lerp(landG, 0.42f, lava * 0.85f)
                            landB = lerp(landB, 0.08f, lava * 0.85f)
                        }
                    }

                    // Composite anti-aliased land over sunlit ocean
                    var outR = lerp(seaR, landR, landAlpha)
                    var outG = lerp(seaG, landG, landAlpha)
                    var outB = lerp(seaB, landB, landAlpha)

                    // Delicate high-altitude wispy cumulus clouds over open outer oceans only (never obscuring landmarks)
                    val openOceanFactor = (1f - landAlpha) * smoothstep(0.05f, 0.28f, (-coast).coerceAtLeast(0f))
                    if (openOceanFactor > 0.05f) {
                        val cloudNoise = fbm2(uNorm * 7.2f + 1.8f, vNorm * 5.6f - 2.3f)
                        val cloudPuff = smoothstep(0.61f, 0.82f, cloudNoise) * openOceanFactor * 0.17f
                        if (cloudPuff > 0.004f) {
                            outR = lerp(outR, 0.96f, cloudPuff)
                            outG = lerp(outG, 0.98f, cloudPuff)
                            outB = lerp(outB, 1.00f, cloudPuff)
                        }
                    }

                    // Subtle aerial atmospheric edge vignette for premium globe depth
                    val edgeDx = abs(uNorm - 0.5f) * 2f
                    val radial = hypot2(edgeDx * 0.92f, edgeDy * 0.92f)
                    val vignette = (1f - smoothstep(0.76f, 1.38f, radial) * 0.24f)
                    // Gentle filmic saturation & contrast lift
                    val r8 = (outR * vignette * 255f).toInt().coerceIn(0, 255)
                    val g8 = (outG * vignette * 255f).toInt().coerceIn(0, 255)
                    val b8 = (outB * vignette * 255f).toInt().coerceIn(0, 255)
                    outPixels[rowOut + px] = Color.argb(255, r8, g8, b8)
                }
            }
        }

        if (pool != null) {
            val strips = 4
            val futs = ArrayList<java.util.concurrent.Future<Unit>>(strips)
            for (s in 0 until strips) {
                val y0 = (outH * s) / strips
                val y1 = (outH * (s + 1)) / strips
                futs.add(pool.submit(Callable { renderHdRows(y0, y1) }))
            }
            for (f in futs) f.get()
        } else {
            renderHdRows(0, outH)
        }

        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(outPixels, 0, outW, 0, 0, outW, outH)
        return bitmap
    }

    private fun sampleBilinear(arr: FloatArray, w: Int, h: Int, x: Float, y: Float): Float {
        val cx = x.coerceIn(0f, (w - 1).toFloat())
        val cy = y.coerceIn(0f, (h - 1).toFloat())
        val x0 = cx.toInt()
        val y0 = cy.toInt()
        val x1 = min(x0 + 1, w - 1)
        val y1 = min(y0 + 1, h - 1)
        val tx = cx - x0
        val ty = cy - y0
        val r0 = y0 * w
        val r1 = y1 * w
        val a = arr[r0 + x0] + (arr[r0 + x1] - arr[r0 + x0]) * tx
        val b = arr[r1 + x0] + (arr[r1 + x1] - arr[r1 + x0]) * tx
        return a + (b - a) * ty
    }

    private fun cubicHermite(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
        val a = -0.5f * p0 + 1.5f * p1 - 1.5f * p2 + 0.5f * p3
        val b = p0 - 2.5f * p1 + 2.0f * p2 - 0.5f * p3
        val c = -0.5f * p0 + 0.5f * p2
        return ((a * t + b) * t + c) * t + p1
    }

    private fun sampleCatmullRom(arr: FloatArray, w: Int, h: Int, x: Float, y: Float): Float {
        val cx = x.coerceIn(0f, (w - 1).toFloat())
        val cy = y.coerceIn(0f, (h - 1).toFloat())
        val ix = floor(cx).toInt()
        val iy = floor(cy).toInt()
        val tx = cx - ix
        val ty = cy - iy

        val x0 = (ix - 1).coerceIn(0, w - 1)
        val x1 = ix.coerceIn(0, w - 1)
        val x2 = (ix + 1).coerceIn(0, w - 1)
        val x3 = (ix + 2).coerceIn(0, w - 1)

        val y0 = (iy - 1).coerceIn(0, h - 1) * w
        val y1 = iy.coerceIn(0, h - 1) * w
        val y2 = (iy + 1).coerceIn(0, h - 1) * w
        val y3 = (iy + 2).coerceIn(0, h - 1) * w

        val v0 = cubicHermite(arr[y0 + x0], arr[y0 + x1], arr[y0 + x2], arr[y0 + x3], tx)
        val v1 = cubicHermite(arr[y1 + x0], arr[y1 + x1], arr[y1 + x2], arr[y1 + x3], tx)
        val v2 = cubicHermite(arr[y2 + x0], arr[y2 + x1], arr[y2 + x2], arr[y2 + x3], tx)
        val v3 = cubicHermite(arr[y3 + x0], arr[y3 + x1], arr[y3 + x2], arr[y3 + x3], tx)
        return cubicHermite(v0, v1, v2, v3, ty)
    }

    private fun hash2(ix: Int, iy: Int): Float {
        var n = ix * 374761393 + iy * 668265263
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) and 0x7FFFFFFF) * (1f / 2147483647f)
    }

    private fun valueNoise(x: Float, y: Float): Float {
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        val fx = x - ix
        val fy = y - iy
        val u = fx * fx * (3f - 2f * fx)
        val v = fy * fy * (3f - 2f * fy)
        val a = hash2(ix, iy)
        val b = hash2(ix + 1, iy)
        val c = hash2(ix, iy + 1)
        val d = hash2(ix + 1, iy + 1)
        val ab = a + (b - a) * u
        val cd = c + (d - c) * u
        return ab + (cd - ab) * v
    }

    private fun fbm2(x: Float, y: Float): Float {
        val n1 = valueNoise(x, y)
        val n2 = valueNoise(x * 2.03f + 17.3f, y * 2.03f - 11.7f)
        val n3 = valueNoise(x * 4.07f - 7.9f, y * 4.07f + 23.1f)
        return n1 * 0.56f + n2 * 0.30f + n3 * 0.14f
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    private fun hypot2(x: Float, y: Float): Float = sqrt(x * x + y * y)
}
