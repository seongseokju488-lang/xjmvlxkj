package com.example.anno3d

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real-time 60 FPS GPU-animated 3D volumetric furnace fire, pulsing hearth glow,
 * and swirling rising glowing embers/sparks for the Anno Victorian Smelter ("아노 제련소").
 *
 * Replaces static fire-image slabs with:
 *  - Multi-layer subdivided 3D intersecting curved flame ribbons that physically sway,
 *    billow, curl, and surge in the vertex shader while procedural multi-octave FBM
 *    blackbody turbulence renders organic leaping flames in the fragment shader.
 *  - Pulsing warm orange-gold firelight halos illuminating the hearth floor & arch apron.
 *  - 72 GPU-animated rising & splashing glowing sparks/embers with helical updrafts
 *    and parabolic crucible splash arcs.
 *
 * Zero per-frame heap allocations; only 2 draw calls total when the Smelter is in view.
 */
class SmelterFireRenderer {

    private var flameProgram = 0
    private var uFlameVp = -1
    private var uFlameTime = -1
    private var uFlameWind = -1
    private var aFlamePos = -1
    private var aFlameUv = -1
    private var aFlameParams = -1

    private var emberProgram = 0
    private var uEmberVp = -1
    private var uEmberTime = -1
    private var uEmberRight = -1
    private var uEmberUp = -1
    private var uEmberWind = -1
    private var aEmberOrigin = -1
    private var aEmberCorner = -1
    private var aEmberSeed = -1

    private var flameVbo = 0
    private var smelterFlameStart = 0; private var smelterFlameCount = 0
    private var brickFlameStart = 0; private var brickFlameCount = 0
    private var scoutFlameStart = 0; private var scoutFlameCount = 0
    private var tavernFlameStart = 0; private var tavernFlameCount = 0
    private var cannonFlameStart = 0; private var cannonFlameCount = 0
    private var emberVbo = 0
    private var smelterEmberStart = 0; private var smelterEmberCount = 0
    private var brickEmberStart = 0; private var brickEmberCount = 0
    private var scoutEmberStart = 0; private var scoutEmberCount = 0
    private var tavernEmberStart = 0; private var tavernEmberCount = 0
    private var cannonEmberStart = 0; private var cannonEmberCount = 0

    private var builtMapMode: WorldMapMode? = null
    private var smelterCenterX = WorldGeography.SMELTER_X
    private var smelterCenterY = 0f
    private var smelterCenterZ = WorldGeography.SMELTER_Z
    private var brickCenterX = WorldGeography.BRICK_FACTORY_X
    private var brickCenterY = 0f
    private var brickCenterZ = WorldGeography.BRICK_FACTORY_Z
    private var scoutCenterX = WorldGeography.SCOUT_CAMP_X
    private var scoutCenterY = 0f
    private var scoutCenterZ = WorldGeography.SCOUT_CAMP_Z
    private var tavernCenterX = WorldGeography.TAVERN_X
    private var tavernCenterY = 0f
    private var tavernCenterZ = WorldGeography.TAVERN_Z
    private var cannonCenterX = WorldGeography.CANNON_WORKSHOP_X
    private var cannonCenterY = 0f
    private var cannonCenterZ = WorldGeography.CANNON_WORKSHOP_Z

    fun onSurfaceCreated() {
        flameProgram = 0
        emberProgram = 0
        flameVbo = 0
        smelterFlameStart = 0; smelterFlameCount = 0
        brickFlameStart = 0; brickFlameCount = 0
        scoutFlameStart = 0; scoutFlameCount = 0
        tavernFlameStart = 0; tavernFlameCount = 0
        cannonFlameStart = 0; cannonFlameCount = 0
        emberVbo = 0
        smelterEmberStart = 0; smelterEmberCount = 0
        brickEmberStart = 0; brickEmberCount = 0
        scoutEmberStart = 0; scoutEmberCount = 0
        tavernEmberStart = 0; tavernEmberCount = 0
        cannonEmberStart = 0; cannonEmberCount = 0
        builtMapMode = null
    }

    private fun ensureReady() {
        if (flameProgram == 0) {
            flameProgram = compileAndLink(FLAME_VS, FLAME_FS)
            uFlameVp = GLES20.glGetUniformLocation(flameProgram, "uVP")
            uFlameTime = GLES20.glGetUniformLocation(flameProgram, "uTime")
            uFlameWind = GLES20.glGetUniformLocation(flameProgram, "uWind")
            aFlamePos = GLES20.glGetAttribLocation(flameProgram, "aPos")
            aFlameUv = GLES20.glGetAttribLocation(flameProgram, "aUv")
            aFlameParams = GLES20.glGetAttribLocation(flameProgram, "aParams")
        }
        if (emberProgram == 0) {
            emberProgram = compileAndLink(EMBER_VS, EMBER_FS)
            uEmberVp = GLES20.glGetUniformLocation(emberProgram, "uVP")
            uEmberTime = GLES20.glGetUniformLocation(emberProgram, "uTime")
            uEmberRight = GLES20.glGetUniformLocation(emberProgram, "uCamRight")
            uEmberUp = GLES20.glGetUniformLocation(emberProgram, "uCamUp")
            uEmberWind = GLES20.glGetUniformLocation(emberProgram, "uWind")
            aEmberOrigin = GLES20.glGetAttribLocation(emberProgram, "aOrigin")
            aEmberCorner = GLES20.glGetAttribLocation(emberProgram, "aCorner")
            aEmberSeed = GLES20.glGetAttribLocation(emberProgram, "aSeed")
        }
        val mode = WorldGeography.currentMapMode
        if (builtMapMode != mode || flameVbo == 0 || emberVbo == 0) {
            rebuildGeometry(mode)
        }
    }

    /**
     * Maps a Smelter-local coordinate `(lx, ly, lz)` (in the exact same space as
     * `WorldSmelterBuilder.SmelterMeshBuilder`) through BOTH the internal
     * `OUTER_LANDMARK_SCALE` and `WorldTerrainZonesBuilder.scaleLandmarkChunks`
     * so every flame ribbon and spark aligns to the sub-millimeter with the furnace arch!
     */
    private class LandmarkFireTransform(
        val cx: Float,
        val cz: Float,
        val internalScale: Float
    ) {
        val s = WorldGeography.OUTER_LANDMARK_SCALE
        val effScale = internalScale * s
        val baseY = WorldGeography.renderedTerrainY(cx, cz)

        fun gy(lx: Float, lz: Float): Float =
            (WorldGeography.renderedTerrainY(cx + lx * internalScale, cz + lz * internalScale) - baseY) / internalScale

        fun toWorld(lx: Float, ly: Float, lz: Float, out: FloatArray) {
            val wx1 = cx + lx * internalScale
            val wz1 = cz + lz * internalScale
            val wy1 = baseY + ly * internalScale
            val nx = cx + (wx1 - cx) * s
            val nz = cz + (wz1 - cz) * s
            val hAbove = wy1 - WorldGeography.renderedTerrainY(wx1, wz1)
            val scaledH = if (hAbove in 0.015f..0.10f) max(hAbove * s, min(hAbove, 0.032f)) else hAbove * s
            val ny = WorldGeography.renderedTerrainY(nx, nz) + scaledH
            out[0] = nx
            out[1] = ny
            out[2] = nz
        }
    }

    private fun rebuildGeometry(mode: WorldMapMode) {
        if (flameVbo != 0) {
            GLES20.glDeleteBuffers(1, intArrayOf(flameVbo), 0)
            flameVbo = 0
        }
        if (emberVbo != 0) {
            GLES20.glDeleteBuffers(1, intArrayOf(emberVbo), 0)
            emberVbo = 0
        }

        val tf = LandmarkFireTransform(WorldGeography.SMELTER_X, WorldGeography.SMELTER_Z, WorldGeography.OUTER_LANDMARK_SCALE)
        smelterCenterX = tf.cx
        smelterCenterZ = tf.cz
        smelterCenterY = tf.baseY
        val es = tf.effScale

        val flameList = FloatArrayBuilder(49152)
        val pTmp = FloatArray(3)

        /**
         * Adds a subdivided curved 3D volumetric flame sheet (6×10 grid) anchored at local
         * `(cx, yBot, cz)`, rotated by `yawRad`, curving slightly forward by `forwardCurl`
         * so flames naturally lick out of the blast furnace arch!
         */
        fun addFlameRibbon(
            lx: Float, lyBot: Float, lz: Float,
            widthLocal: Float, heightLocal: Float,
            yawRad: Float,
            forwardCurlX: Float, forwardCurlZ: Float,
            bowOutLocal: Float,
            phase: Float, speed: Float, swayLocal: Float,
            cols: Int = 5, rows: Int = 9
        ) {
            val cosY = cos(yawRad)
            val sinY = sin(yawRad)
            // Ribbon tangent along width = (cosY, 0, sinY), normal = (-sinY, 0, cosY)
            val normX = -sinY
            val normZ = cosY
            val swayWorld = swayLocal * es

            fun emitVert(u: Float, v: Float) {
                val su = (u - 0.5f) * widthLocal
                // Gentle cylindrical bow so the flame has natural 3D curvature
                val bow = (1f - 4f * (u - 0.5f) * (u - 0.5f)) * bowOutLocal * (0.35f + 0.65f * sin(v * PI.toFloat()))
                // Slight natural draft arch licking outward as flame rises
                val curlT = v * v
                val px = lx + cosY * su + normX * bow + forwardCurlX * curlT
                val py = lyBot + v * heightLocal
                val pz = lz + sinY * su + normZ * bow + forwardCurlZ * curlT
                tf.toWorld(px, py, pz, pTmp)
                flameList.push9(
                    pTmp[0], pTmp[1], pTmp[2],
                    u, v,
                    phase, speed, swayWorld, 0f
                )
            }

            for (r in 0 until rows) {
                val v0 = r.toFloat() / rows
                val v1 = (r + 1).toFloat() / rows
                for (c in 0 until cols) {
                    val u0 = c.toFloat() / cols
                    val u1 = (c + 1).toFloat() / cols
                    emitVert(u0, v0); emitVert(u1, v0); emitVert(u1, v1)
                    emitVert(u0, v0); emitVert(u1, v1); emitVert(u0, v1)
                }
            }
        }

        /**
         * Adds a soft pulsing horizontal firelight glow halo just above the hearth/apron
         * so the surrounding firebox floor & bricks feel warmly lit by the flickering fire.
         */
        fun addGlowDisc(
            lx: Float, ly: Float, lz: Float,
            rxLocal: Float, rzLocal: Float,
            phase: Float, speed: Float, intensity: Float
        ) {
            fun pushCorner(u: Float, v: Float) {
                val px = lx + (u * 2f - 1f) * rxLocal
                val pz = lz + (v * 2f - 1f) * rzLocal
                tf.toWorld(px, ly, pz, pTmp)
                flameList.push9(pTmp[0], pTmp[1], pTmp[2], u, v, phase, speed, intensity, 1f)
            }
            pushCorner(0f, 0f); pushCorner(1f, 0f); pushCorner(1f, 1f)
            pushCorner(0f, 0f); pushCorner(1f, 1f); pushCorner(0f, 1f)
        }

        /** Adds a vertical radiant core halo inside the arched firebox cavity. */
        fun addVerticalGlow(
            lx: Float, lyCenter: Float, lz: Float,
            rxLocal: Float, ryLocal: Float,
            phase: Float, speed: Float, intensity: Float
        ) {
            fun pushCorner(u: Float, v: Float) {
                val px = lx + (u * 2f - 1f) * rxLocal
                val py = lyCenter + (v * 2f - 1f) * ryLocal
                tf.toWorld(px, py, lz, pTmp)
                flameList.push9(pTmp[0], pTmp[1], pTmp[2], u, v, phase, speed, intensity, 1f)
            }
            pushCorner(0f, 0f); pushCorner(1f, 0f); pushCorner(1f, 1f)
            pushCorner(0f, 0f); pushCorner(1f, 1f); pushCorner(0f, 1f)
        }

        // =====================================================================
        // 1. PRIMARY CENTERPIECE: BLAST FURNACE FRONT TAPPING ARCH FIRE!
        //    Local coords match WorldSmelterBuilder.buildBlastFurnaceAndCowperStove:
        //    fx = -4.2, fz = -2.8, opening z = fz + 2.18 .. fz + 2.94, x = fx ± 0.86
        // =====================================================================
        val fx = -4.2f
        val fz = -2.8f
        val fy0 = tf.gy(fx, fz) - 0.08f
        val hearthZ = fz + 2.58f
        val hearthY = fy0 + 0.22f

        // 8 multi-angled intersecting curved 3D flame ribbons filling the arched firebox & licking out!
        // Deep roaring central flames
        addFlameRibbon(fx, hearthY, hearthZ - 0.14f, 1.48f, 1.86f, 0.08f, 0.00f, 0.34f, 0.18f, 0.4f, 2.05f, 0.14f)
        addFlameRibbon(fx, hearthY, hearthZ - 0.04f, 1.38f, 1.76f, 0.92f, 0.04f, 0.28f, 0.16f, 1.9f, 2.25f, 0.15f)
        addFlameRibbon(fx, hearthY, hearthZ - 0.04f, 1.38f, 1.78f, -0.88f, -0.04f, 0.28f, 0.16f, 3.6f, 2.15f, 0.15f)
        // Front licking tongues bursting out past the iron grate bars & curling up the arch hood!
        addFlameRibbon(fx, hearthY + 0.06f, hearthZ + 0.22f, 1.24f, 1.62f, -0.18f, 0.02f, 0.44f, 0.20f, 5.1f, 2.45f, 0.18f)
        addFlameRibbon(fx - 0.36f, hearthY + 0.04f, hearthZ + 0.12f, 0.92f, 1.54f, 0.46f, -0.10f, 0.36f, 0.14f, 2.7f, 2.35f, 0.16f)
        addFlameRibbon(fx + 0.36f, hearthY + 0.04f, hearthZ + 0.12f, 0.92f, 1.58f, -0.48f, 0.10f, 0.36f, 0.14f, 4.3f, 2.50f, 0.16f)
        // Side cross-view volumetric sheets so viewing strictly from East/West looks equally rich & 3D!
        addFlameRibbon(fx - 0.18f, hearthY + 0.02f, hearthZ + 0.06f, 1.05f, 1.66f, 1.48f, -0.06f, 0.30f, 0.12f, 6.0f, 2.18f, 0.14f)
        addFlameRibbon(fx + 0.18f, hearthY + 0.02f, hearthZ + 0.06f, 1.05f, 1.68f, -1.46f, 0.06f, 0.30f, 0.12f, 0.9f, 2.30f, 0.14f)

        // Pulsing warm orange-gold hearth light-spill on stone apron & inside firebox arch!
        addGlowDisc(fx, fy0 + 0.26f, hearthZ + 0.72f, 1.95f, 1.65f, 0.8f, 2.1f, 0.42f)
        addVerticalGlow(fx, fy0 + 1.05f, hearthZ + 0.14f, 1.15f, 1.02f, 1.4f, 2.3f, 0.46f)

        // =====================================================================
        // 2. BLAST FURNACE TOP THROAT INDUSTRIAL FLARE FLAMES (beneath hood!)
        // =====================================================================
        val throatY = fy0 + 9.56f
        for (k in 0 until 4) {
            val ang = k * (PI.toFloat() * 0.25f) + 0.15f
            addFlameRibbon(
                fx, throatY, fz,
                widthLocal = 1.68f, heightLocal = 1.56f,
                yawRad = ang,
                forwardCurlX = 0f, forwardCurlZ = 0f,
                bowOutLocal = 0.16f,
                phase = k * 1.65f + 2.2f,
                speed = 2.35f + (k % 2) * 0.30f,
                swayLocal = 0.20f,
                cols = 4, rows = 8
            )
        }
        addGlowDisc(fx, throatY + 0.12f, fz, 1.55f, 1.55f, 2.6f, 2.4f, 0.45f)

        // =====================================================================
        // 3. MAIN FOUNDRY HALL PARTED STEEL BLAST-DOOR HEARTH FIRE
        // =====================================================================
        val hz1 = -7.0f
        val hy0 = tf.gy(0f, -10.9f) - 0.10f
        val doorZ = hz1 + 0.14f
        val doorY = hy0 + 0.24f
        addFlameRibbon(0.0f, doorY, doorZ, 1.72f, 2.18f, 0.06f, 0.00f, 0.24f, 0.15f, 1.1f, 1.95f, 0.14f, cols = 5, rows = 8)
        addFlameRibbon(-0.34f, doorY, doorZ + 0.05f, 1.15f, 1.92f, 0.62f, -0.05f, 0.22f, 0.12f, 3.2f, 2.20f, 0.14f, cols = 4, rows = 8)
        addFlameRibbon(0.34f, doorY, doorZ + 0.05f, 1.15f, 1.96f, -0.58f, 0.05f, 0.22f, 0.12f, 4.9f, 2.12f, 0.14f, cols = 4, rows = 8)
        addFlameRibbon(0.0f, doorY, doorZ + 0.08f, 1.32f, 1.84f, 1.48f, 0.00f, 0.18f, 0.10f, 2.4f, 2.08f, 0.12f, cols = 4, rows = 7)
        addGlowDisc(0.0f, hy0 + 0.26f, doorZ + 0.65f, 1.75f, 1.35f, 3.7f, 1.9f, 0.34f)

        // =====================================================================
        // 4. CRUCIBLE POURING PIT MOLTEN SPLASH FLARE (East Casting Bay)
        // =====================================================================
        val pourX = 8.6f + 0.86f
        val pourZ = 1.8f
        val pourY = tf.gy(pourX, pourZ) + 0.72f
        addFlameRibbon(pourX, pourY, pourZ, 0.56f, 0.64f, 0.35f, 0f, 0f, 0.06f, 0.7f, 3.2f, 0.08f, cols = 3, rows = 5)
        addFlameRibbon(pourX, pourY, pourZ, 0.56f, 0.60f, -1.22f, 0f, 0f, 0.06f, 2.9f, 3.4f, 0.08f, cols = 3, rows = 5)
        addGlowDisc(pourX, pourY + 0.04f, pourZ, 0.88f, 0.88f, 4.1f, 3.0f, 0.38f)

        smelterFlameStart = 0
        smelterFlameCount = flameList.vertCount()

        // =====================================================================
        // 5. VICTORIAN BRICK FACTORY ("아노 벽돌 공장") — 3 HOFFMANN KILN ARCHES!
        //    Built at 1:1 local scale in WorldBrickFactoryBuilder -> internalScale = 1f
        // =====================================================================
        val btf = LandmarkFireTransform(WorldGeography.BRICK_FACTORY_X, WorldGeography.BRICK_FACTORY_Z, 1.0f)
        brickCenterX = btf.cx
        brickCenterZ = btf.cz
        brickCenterY = btf.baseY
        val bes = btf.effScale
        val brickKilnY0 = btf.gy(5.4f, -9.0f) - 0.12f

        fun addBrickFlameRibbon(
            lx: Float, lyBot: Float, lz: Float,
            widthLocal: Float, heightLocal: Float,
            yawRad: Float, forwardCurlZ: Float, bowOutLocal: Float,
            phase: Float, speed: Float, swayLocal: Float,
            cols: Int = 4, rows: Int = 8
        ) {
            val cosY = cos(yawRad); val sinY = sin(yawRad)
            val normX = -sinY; val normZ = cosY
            val swayWorld = swayLocal * bes
            fun emitVert(u: Float, v: Float) {
                val su = (u - 0.5f) * widthLocal
                val bow = (1f - 4f * (u - 0.5f) * (u - 0.5f)) * bowOutLocal * (0.35f + 0.65f * sin(v * PI.toFloat()))
                val curlT = v * v
                val px = lx + cosY * su + normX * bow
                val py = lyBot + v * heightLocal
                val pz = lz + sinY * su + normZ * bow + forwardCurlZ * curlT
                btf.toWorld(px, py, pz, pTmp)
                flameList.push9(pTmp[0], pTmp[1], pTmp[2], u, v, phase, speed, swayWorld, 0f)
            }
            for (r in 0 until rows) {
                val v0 = r.toFloat() / rows; val v1 = (r + 1).toFloat() / rows
                for (c in 0 until cols) {
                    val u0 = c.toFloat() / cols; val u1 = (c + 1).toFloat() / cols
                    emitVert(u0, v0); emitVert(u1, v0); emitVert(u1, v1)
                    emitVert(u0, v0); emitVert(u1, v1); emitVert(u0, v1)
                }
            }
        }

        fun addBrickGlowDisc(lx: Float, ly: Float, lz: Float, rxLocal: Float, rzLocal: Float, phase: Float, speed: Float, intensity: Float) {
            fun pushCorner(u: Float, v: Float) {
                btf.toWorld(lx + (u * 2f - 1f) * rxLocal, ly, lz + (v * 2f - 1f) * rzLocal, pTmp)
                flameList.push9(pTmp[0], pTmp[1], pTmp[2], u, v, phase, speed, intensity, 1f)
            }
            pushCorner(0f, 0f); pushCorner(1f, 0f); pushCorner(1f, 1f)
            pushCorner(0f, 0f); pushCorner(1f, 1f); pushCorner(0f, 1f)
        }

        brickFlameStart = flameList.vertCount()
        val archBaseY = brickKilnY0 + 0.44f
        val archFrontZ = WorldBrickFactoryBuilder.KILN_FRONT_Z - 0.16f
        WorldBrickFactoryBuilder.KILN_ARCH_X.forEachIndexed { idx, ax ->
            val ph = idx * 2.15f + 0.6f
            // 5 intersecting curved 3D volumetric kiln flame ribbons per Hoffmann firing arch!
            addBrickFlameRibbon(ax, archBaseY, archFrontZ - 0.18f, 1.52f, 1.72f, 0.06f, 0.34f, 0.16f, ph, 2.08f + idx * 0.12f, 0.15f)
            addBrickFlameRibbon(ax, archBaseY, archFrontZ - 0.06f, 1.36f, 1.62f, 0.88f, 0.28f, 0.14f, ph + 1.4f, 2.26f, 0.15f)
            addBrickFlameRibbon(ax, archBaseY, archFrontZ - 0.06f, 1.36f, 1.64f, -0.84f, 0.28f, 0.14f, ph + 2.9f, 2.18f, 0.15f)
            addBrickFlameRibbon(ax, archBaseY + 0.04f, archFrontZ + 0.18f, 1.18f, 1.48f, -0.14f, 0.40f, 0.18f, ph + 4.2f, 2.42f, 0.17f)
            addBrickFlameRibbon(ax, archBaseY + 0.02f, archFrontZ + 0.04f, 1.05f, 1.52f, 1.46f, 0.24f, 0.12f, ph + 5.1f, 2.22f, 0.14f)
            // Pulsing warm terracotta-orange firelight spill on the stone stoking apron
            addBrickGlowDisc(ax, brickKilnY0 + 0.36f, WorldBrickFactoryBuilder.KILN_FRONT_Z + 0.62f, 1.85f, 1.45f, ph + 0.8f, 2.15f, 0.40f)
        }
        brickFlameCount = flameList.vertCount() - brickFlameStart

        // =====================================================================
        // 5B. SCOUT TRAINING CAMP ("아노 척후병 훈련소") — SIGNAL WATCHTOWER BRAZIER & CAMPFIRE!
        // =====================================================================
        val stf = LandmarkFireTransform(WorldGeography.SCOUT_CAMP_X, WorldGeography.SCOUT_CAMP_Z, 1.0f)
        scoutCenterX = stf.cx
        scoutCenterZ = stf.cz
        scoutCenterY = stf.baseY
        val ses = stf.effScale

        fun addScoutFlameRibbon(
            lx: Float, lyBot: Float, lz: Float,
            widthLocal: Float, heightLocal: Float,
            yawRad: Float, bowOutLocal: Float,
            phase: Float, speed: Float, swayLocal: Float,
            cols: Int = 4, rows: Int = 7
        ) {
            val cosY = cos(yawRad); val sinY = sin(yawRad)
            val normX = -sinY; val normZ = cosY
            val swayWorld = swayLocal * ses
            fun emitVert(u: Float, v: Float) {
                val su = (u - 0.5f) * widthLocal
                val bow = (1f - 4f * (u - 0.5f) * (u - 0.5f)) * bowOutLocal * (0.35f + 0.65f * sin(v * PI.toFloat()))
                val px = lx + cosY * su + normX * bow
                val py = lyBot + v * heightLocal
                val pz = lz + sinY * su + normZ * bow
                stf.toWorld(px, py, pz, pTmp)
                flameList.push9(pTmp[0], pTmp[1], pTmp[2], u, v, phase, speed, swayWorld, 0f)
            }
            for (r in 0 until rows) {
                val v0 = r.toFloat() / rows; val v1 = (r + 1).toFloat() / rows
                for (c in 0 until cols) {
                    val u0 = c.toFloat() / cols; val u1 = (c + 1).toFloat() / cols
                    emitVert(u0, v0); emitVert(u1, v0); emitVert(u1, v1)
                    emitVert(u0, v0); emitVert(u1, v1); emitVert(u0, v1)
                }
            }
        }

        fun addScoutGlowDisc(lx: Float, ly: Float, lz: Float, rxLocal: Float, rzLocal: Float, phase: Float, speed: Float, intensity: Float) {
            fun pushCorner(u: Float, v: Float) {
                stf.toWorld(lx + (u * 2f - 1f) * rxLocal, ly, lz + (v * 2f - 1f) * rzLocal, pTmp)
                flameList.push9(pTmp[0], pTmp[1], pTmp[2], u, v, phase, speed, intensity, 1f)
            }
            pushCorner(0f, 0f); pushCorner(1f, 0f); pushCorner(1f, 1f)
            pushCorner(0f, 0f); pushCorner(1f, 1f); pushCorner(0f, 1f)
        }

        scoutFlameStart = flameList.vertCount()
        // A. Elevated Signal Watchtower Iron-Cage Brazier Fire!
        val towerY0 = stf.gy(WorldScoutCampBuilder.WATCHTOWER_X, WorldScoutCampBuilder.WATCHTOWER_Z)
        val brazierY = towerY0 + WorldScoutCampBuilder.BRAZIER_Y_OFFSET + 0.02f
        for (k in 0 until 4) {
            val ang = k * (PI.toFloat() * 0.25f) + 0.12f
            addScoutFlameRibbon(
                WorldScoutCampBuilder.BRAZIER_X, brazierY, WorldScoutCampBuilder.BRAZIER_Z,
                widthLocal = 1.38f, heightLocal = 1.85f,
                yawRad = ang, bowOutLocal = 0.14f,
                phase = k * 1.55f + 0.8f, speed = 2.40f + (k % 2) * 0.28f, swayLocal = 0.22f
            )
        }
        addScoutGlowDisc(WorldScoutCampBuilder.BRAZIER_X, brazierY + 0.12f, WorldScoutCampBuilder.BRAZIER_Z, 1.55f, 1.55f, 1.2f, 2.3f, 0.48f)

        // B. Stone-Ringed Scout Bivouac Campfire under Kettle Tripod!
        val campFireY = stf.gy(WorldScoutCampBuilder.CAMPFIRE_X, WorldScoutCampBuilder.CAMPFIRE_Z) + 0.14f
        for (k in 0 until 4) {
            val ang = k * (PI.toFloat() * 0.25f) + 0.35f
            addScoutFlameRibbon(
                WorldScoutCampBuilder.CAMPFIRE_X, campFireY, WorldScoutCampBuilder.CAMPFIRE_Z,
                widthLocal = 1.18f, heightLocal = 1.32f,
                yawRad = ang, bowOutLocal = 0.12f,
                phase = k * 1.75f + 2.4f, speed = 2.15f + (k % 2) * 0.22f, swayLocal = 0.15f
            )
        }
        addScoutGlowDisc(WorldScoutCampBuilder.CAMPFIRE_X, campFireY + 0.08f, WorldScoutCampBuilder.CAMPFIRE_Z, 1.95f, 1.95f, 2.8f, 2.0f, 0.38f)
        scoutFlameCount = flameList.vertCount() - scoutFlameStart

        // =====================================================================
        // 5C. GRAND TAVERN & BEER GARDEN ("아노 주점") — OUTDOOR ROASTING-SPIT FIREPIT!
        // =====================================================================
        val ttf = LandmarkFireTransform(WorldGeography.TAVERN_X, WorldGeography.TAVERN_Z, 1.0f)
        tavernCenterX = ttf.cx
        tavernCenterZ = ttf.cz
        tavernCenterY = ttf.baseY
        val tes = ttf.effScale

        fun addTavernFlameRibbon(
            lx: Float, lyBot: Float, lz: Float,
            widthLocal: Float, heightLocal: Float,
            yawRad: Float, bowOutLocal: Float,
            phase: Float, speed: Float, swayLocal: Float,
            cols: Int = 4, rows: Int = 7
        ) {
            val cosY = cos(yawRad); val sinY = sin(yawRad)
            val normX = -sinY; val normZ = cosY
            val swayWorld = swayLocal * tes
            fun emitVert(u: Float, v: Float) {
                val su = (u - 0.5f) * widthLocal
                val bow = (1f - 4f * (u - 0.5f) * (u - 0.5f)) * bowOutLocal * (0.35f + 0.65f * sin(v * PI.toFloat()))
                val px = lx + cosY * su + normX * bow
                val py = lyBot + v * heightLocal
                val pz = lz + sinY * su + normZ * bow
                ttf.toWorld(px, py, pz, pTmp)
                flameList.push9(pTmp[0], pTmp[1], pTmp[2], u, v, phase, speed, swayWorld, 0f)
            }
            for (r in 0 until rows) {
                val v0 = r.toFloat() / rows; val v1 = (r + 1).toFloat() / rows
                for (c in 0 until cols) {
                    val u0 = c.toFloat() / cols; val u1 = (c + 1).toFloat() / cols
                    emitVert(u0, v0); emitVert(u1, v0); emitVert(u1, v1)
                    emitVert(u0, v0); emitVert(u1, v1); emitVert(u0, v1)
                }
            }
        }

        fun addTavernGlowDisc(lx: Float, ly: Float, lz: Float, rxLocal: Float, rzLocal: Float, phase: Float, speed: Float, intensity: Float) {
            fun pushCorner(u: Float, v: Float) {
                ttf.toWorld(lx + (u * 2f - 1f) * rxLocal, ly, lz + (v * 2f - 1f) * rzLocal, pTmp)
                flameList.push9(pTmp[0], pTmp[1], pTmp[2], u, v, phase, speed, intensity, 1f)
            }
            pushCorner(0f, 0f); pushCorner(1f, 0f); pushCorner(1f, 1f)
            pushCorner(0f, 0f); pushCorner(1f, 1f); pushCorner(0f, 1f)
        }

        tavernFlameStart = flameList.vertCount()
        val tavernPitY = ttf.gy(WorldTavernBuilder.FIREPIT_X, WorldTavernBuilder.FIREPIT_Z) + 0.34f
        for (k in 0 until 4) {
            val ang = k * (PI.toFloat() * 0.25f) + 0.22f
            addTavernFlameRibbon(
                WorldTavernBuilder.FIREPIT_X, tavernPitY, WorldTavernBuilder.FIREPIT_Z,
                widthLocal = 1.56f, heightLocal = 1.48f,
                yawRad = ang, bowOutLocal = 0.14f,
                phase = k * 1.62f + 1.3f, speed = 2.18f + (k % 2) * 0.24f, swayLocal = 0.16f
            )
        }
        addTavernGlowDisc(WorldTavernBuilder.FIREPIT_X, tavernPitY + 0.10f, WorldTavernBuilder.FIREPIT_Z, 2.35f, 2.35f, 1.9f, 2.05f, 0.42f)
        tavernFlameCount = flameList.vertCount() - tavernFlameStart

        // =====================================================================
        // 5D. ROYAL BRONZE CANNON FOUNDRY ("아노 대포 제작소") — REVERBERATORY FURNACE & CASTING PIT!
        // =====================================================================
        val ctf = LandmarkFireTransform(WorldGeography.CANNON_WORKSHOP_X, WorldGeography.CANNON_WORKSHOP_Z, 1.0f)
        cannonCenterX = ctf.cx
        cannonCenterZ = ctf.cz
        cannonCenterY = ctf.baseY
        val ces = ctf.effScale

        fun addCannonFlameRibbon(
            lx: Float, lyBot: Float, lz: Float,
            widthLocal: Float, heightLocal: Float,
            yawRad: Float, bowOutLocal: Float,
            phase: Float, speed: Float, swayLocal: Float,
            cols: Int = 4, rows: Int = 7
        ) {
            val cosY = cos(yawRad); val sinY = sin(yawRad)
            val normX = -sinY; val normZ = cosY
            val swayWorld = swayLocal * ces
            fun emitVert(u: Float, v: Float) {
                val su = (u - 0.5f) * widthLocal
                val bow = (1f - 4f * (u - 0.5f) * (u - 0.5f)) * bowOutLocal * (0.35f + 0.65f * sin(v * PI.toFloat()))
                val px = lx + cosY * su + normX * bow
                val py = lyBot + v * heightLocal
                val pz = lz + sinY * su + normZ * bow
                ctf.toWorld(px, py, pz, pTmp)
                flameList.push9(pTmp[0], pTmp[1], pTmp[2], u, v, phase, speed, swayWorld, 0f)
            }
            for (r in 0 until rows) {
                val v0 = r.toFloat() / rows; val v1 = (r + 1).toFloat() / rows
                for (c in 0 until cols) {
                    val u0 = c.toFloat() / cols; val u1 = (c + 1).toFloat() / cols
                    emitVert(u0, v0); emitVert(u1, v0); emitVert(u1, v1)
                    emitVert(u0, v0); emitVert(u1, v1); emitVert(u0, v1)
                }
            }
        }

        fun addCannonGlowDisc(lx: Float, ly: Float, lz: Float, rxLocal: Float, rzLocal: Float, phase: Float, speed: Float, intensity: Float) {
            fun pushCorner(u: Float, v: Float) {
                ctf.toWorld(lx + (u * 2f - 1f) * rxLocal, ly, lz + (v * 2f - 1f) * rzLocal, pTmp)
                flameList.push9(pTmp[0], pTmp[1], pTmp[2], u, v, phase, speed, intensity, 1f)
            }
            pushCorner(0f, 0f); pushCorner(1f, 0f); pushCorner(1f, 1f)
            pushCorner(0f, 0f); pushCorner(1f, 1f); pushCorner(0f, 1f)
        }

        cannonFlameStart = flameList.vertCount()
        val cApronY = ctf.gy(-10.8f, 8.4f) + 0.16f
        val cFurnX = WorldCannonWorkshopBuilder.FURNACE_X + 1.12f
        val cFurnZ = WorldCannonWorkshopBuilder.FURNACE_Z - 0.15f
        val cFurnY = cApronY + 0.56f
        // A. Roaring Reverberatory Melting Furnace Firebox Flames!
        for (k in 0 until 4) {
            val ang = k * (PI.toFloat() * 0.25f) + 0.18f
            addCannonFlameRibbon(
                cFurnX, cFurnY, cFurnZ,
                widthLocal = 1.28f, heightLocal = 1.42f,
                yawRad = ang, bowOutLocal = 0.14f,
                phase = k * 1.58f + 0.5f, speed = 2.38f + (k % 2) * 0.26f, swayLocal = 0.16f
            )
        }
        addCannonGlowDisc(cFurnX + 0.35f, cApronY + 0.28f, cFurnZ, 2.05f, 1.85f, 1.1f, 2.3f, 0.44f)

        // B. Sunken Circular Molten-Bronze Casting Pit Rising Heat Flames!
        val cPitX = WorldCannonWorkshopBuilder.CASTING_PIT_X
        val cPitZ = WorldCannonWorkshopBuilder.CASTING_PIT_Z
        val cPitY = cApronY + 0.38f
        for (k in 0 until 4) {
            val ang = k * (PI.toFloat() * 0.5f) + 0.40f
            val rOff = 0.86f
            addCannonFlameRibbon(
                cPitX + cos(ang) * rOff, cPitY, cPitZ + sin(ang) * rOff,
                widthLocal = 1.32f, heightLocal = 1.28f,
                yawRad = ang + 0.78f, bowOutLocal = 0.12f,
                phase = k * 1.72f + 2.2f, speed = 2.18f + (k % 2) * 0.22f, swayLocal = 0.15f
            )
        }
        addCannonGlowDisc(cPitX, cPitY + 0.12f, cPitZ, 2.45f, 2.45f, 2.5f, 2.1f, 0.46f)
        cannonFlameCount = flameList.vertCount() - cannonFlameStart

        val flameData = flameList.toArray()
        flameVbo = uploadStaticVbo(flameData)

        // =====================================================================
        // 6. GPU-ANIMATED RISING GLOWING SPARKS & EMBERS (SMELTER + BRICK FACTORY)
        //    9 floats per vertex: origin(3), corner(2), seed(phase, riseH, speed, spread)
        // =====================================================================
        val emberList = FloatArrayBuilder(108 * 6 * 9)
        fun addEmber(
            xform: LandmarkFireTransform,
            lx: Float, ly: Float, lz: Float,
            phase: Float, riseLocal: Float, speed: Float, spreadLocal: Float
        ) {
            xform.toWorld(lx, ly, lz, pTmp)
            val ox = pTmp[0]; val oy = pTmp[1]; val oz = pTmp[2]
            val riseW = riseLocal * xform.effScale
            val spreadW = spreadLocal * xform.effScale
            // 2 triangles = 6 vertices per glowing ember quad
            emberList.push9(ox, oy, oz, -1f, -1f, phase, riseW, speed, spreadW)
            emberList.push9(ox, oy, oz, 1f, -1f, phase, riseW, speed, spreadW)
            emberList.push9(ox, oy, oz, 1f, 1f, phase, riseW, speed, spreadW)
            emberList.push9(ox, oy, oz, -1f, -1f, phase, riseW, speed, spreadW)
            emberList.push9(ox, oy, oz, 1f, 1f, phase, riseW, speed, spreadW)
            emberList.push9(ox, oy, oz, -1f, 1f, phase, riseW, speed, spreadW)
        }

        smelterEmberStart = 0
        // 36 lively glowing sparks swirling up & out of the Blast Furnace Front Arch!
        for (i in 0 until 36) {
            val f = i / 36f
            val h1 = fract(sin(i * 12.9898f + 1.3f) * 43758.5453f)
            val h2 = fract(sin(i * 78.233f + 4.7f) * 24634.6345f)
            val h3 = fract(sin(i * 39.425f + 9.1f) * 18345.2178f)
            val sx = fx + (h1 - 0.5f) * 1.35f
            val sy = hearthY + 0.18f + h2 * 0.55f
            val sz = hearthZ + 0.04f + h3 * 0.42f
            addEmber(
                tf, sx, sy, sz,
                phase = f + h2 * 0.37f,
                riseLocal = 2.6f + h3 * 2.4f,
                speed = 0.42f + h1 * 0.38f,
                spreadLocal = 0.36f + h2 * 0.52f
            )
        }
        // 16 industrial sparks soaring from the Blast Furnace Top Throat!
        for (i in 0 until 16) {
            val f = i / 16f
            val ang = f * (PI.toFloat() * 2f)
            val h1 = fract(sin(i * 23.14f + 7.2f) * 31942.41f)
            val h2 = fract(sin(i * 61.87f + 2.8f) * 19532.73f)
            addEmber(
                tf,
                fx + cos(ang) * (0.35f + h1 * 0.55f),
                throatY + 0.15f,
                fz + sin(ang) * (0.35f + h1 * 0.55f),
                phase = f + h1 * 0.5f,
                riseLocal = 3.2f + h2 * 2.8f,
                speed = 0.38f + h2 * 0.34f,
                spreadLocal = 0.55f + h1 * 0.55f
            )
        }
        // 10 sparks drifting up from the Foundry Hall Blast Doors
        for (i in 0 until 10) {
            val h1 = fract(sin(i * 45.17f + 3.1f) * 28173.12f)
            val h2 = fract(sin(i * 91.53f + 5.9f) * 14921.65f)
            addEmber(
                tf,
                (h1 - 0.5f) * 1.45f,
                doorY + 0.25f + h2 * 0.45f,
                doorZ + 0.18f,
                phase = i / 10f + h1 * 0.25f,
                riseLocal = 2.4f + h2 * 1.9f,
                speed = 0.36f + h1 * 0.28f,
                spreadLocal = 0.32f + h2 * 0.36f
            )
        }
        // 10 white-gold molten steel splash sparks popping in parabolic arcs at the Crucible Casting Pit!
        // Negative spreadLocal signals parabolic splash-arc physics in EMBER_VS!
        for (i in 0 until 10) {
            val h1 = fract(sin(i * 53.71f + 8.4f) * 39281.47f)
            val h2 = fract(sin(i * 19.37f + 6.2f) * 21849.83f)
            addEmber(
                tf,
                pourX + (h1 - 0.5f) * 0.22f,
                pourY + 0.08f,
                pourZ + (h2 - 0.5f) * 0.22f,
                phase = i / 10f + h2 * 0.33f,
                riseLocal = 0.85f + h1 * 0.72f,
                speed = 0.95f + h2 * 0.65f,
                spreadLocal = -(0.52f + h1 * 0.58f)
            )
        }
        smelterEmberCount = emberList.vertCount()

        // 36 lively glowing sparks drifting up & out of the Brick Factory's 3 Hoffmann Kiln Arches!
        brickEmberStart = emberList.vertCount()
        WorldBrickFactoryBuilder.KILN_ARCH_X.forEachIndexed { archIdx, ax ->
            for (i in 0 until 12) {
                val seedI = archIdx * 12 + i
                val h1 = fract(sin(seedI * 17.31f + 2.1f) * 41234.56f)
                val h2 = fract(sin(seedI * 63.47f + 5.3f) * 23456.78f)
                val h3 = fract(sin(seedI * 29.83f + 8.7f) * 19283.45f)
                addEmber(
                    btf,
                    ax + (h1 - 0.5f) * 1.40f,
                    archBaseY + 0.20f + h2 * 0.50f,
                    archFrontZ + 0.08f + h3 * 0.36f,
                    phase = i / 12f + h2 * 0.35f,
                    riseLocal = 2.2f + h3 * 2.1f,
                    speed = 0.40f + h1 * 0.34f,
                    spreadLocal = 0.34f + h2 * 0.44f
                )
            }
        }
        brickEmberCount = emberList.vertCount() - brickEmberStart

        // 24 lively rising sparks soaring from the Scout Watchtower Signal Brazier & Bivouac Campfire!
        scoutEmberStart = emberList.vertCount()
        for (i in 0 until 14) {
            val h1 = fract(sin(i * 31.17f + 4.3f) * 35123.71f)
            val h2 = fract(sin(i * 57.89f + 1.9f) * 21456.83f)
            val ang = (i / 14f) * (PI.toFloat() * 2f)
            addEmber(
                stf,
                WorldScoutCampBuilder.BRAZIER_X + cos(ang) * (0.20f + h1 * 0.42f),
                brazierY + 0.24f,
                WorldScoutCampBuilder.BRAZIER_Z + sin(ang) * (0.20f + h1 * 0.42f),
                phase = i / 14f + h2 * 0.35f,
                riseLocal = 2.8f + h2 * 2.4f,
                speed = 0.44f + h1 * 0.36f,
                spreadLocal = 0.42f + h2 * 0.48f
            )
        }
        for (i in 0 until 10) {
            val h1 = fract(sin(i * 43.29f + 6.1f) * 29876.19f)
            val h2 = fract(sin(i * 71.63f + 3.4f) * 18765.43f)
            val ang = (i / 10f) * (PI.toFloat() * 2f)
            addEmber(
                stf,
                WorldScoutCampBuilder.CAMPFIRE_X + cos(ang) * (0.18f + h1 * 0.35f),
                campFireY + 0.22f,
                WorldScoutCampBuilder.CAMPFIRE_Z + sin(ang) * (0.18f + h1 * 0.35f),
                phase = i / 10f + h1 * 0.42f,
                riseLocal = 2.2f + h2 * 1.8f,
                speed = 0.38f + h2 * 0.30f,
                spreadLocal = 0.32f + h1 * 0.38f
            )
        }
        scoutEmberCount = emberList.vertCount() - scoutEmberStart

        // 12 warm golden sparks rising from the Tavern's outdoor Roasting-Spit Firepit!
        tavernEmberStart = emberList.vertCount()
        for (i in 0 until 12) {
            val h1 = fract(sin(i * 37.91f + 5.2f) * 32941.37f)
            val h2 = fract(sin(i * 67.13f + 2.7f) * 19482.61f)
            val ang = (i / 12f) * (PI.toFloat() * 2f)
            addEmber(
                ttf,
                WorldTavernBuilder.FIREPIT_X + cos(ang) * (0.22f + h1 * 0.52f),
                tavernPitY + 0.26f,
                WorldTavernBuilder.FIREPIT_Z + sin(ang) * (0.22f + h1 * 0.52f),
                phase = i / 12f + h1 * 0.38f,
                riseLocal = 2.4f + h2 * 2.0f,
                speed = 0.36f + h2 * 0.28f,
                spreadLocal = 0.36f + h1 * 0.42f
            )
        }
        tavernEmberCount = emberList.vertCount() - tavernEmberStart

        // 24 fiery golden foundry sparks rising from the Cannon Foundry's Reverberatory Furnace & Casting Pit!
        cannonEmberStart = emberList.vertCount()
        for (i in 0 until 12) {
            val h1 = fract(sin(i * 41.23f + 3.8f) * 36129.11f)
            val h2 = fract(sin(i * 73.57f + 1.4f) * 21843.77f)
            val ang = (i / 12f) * (PI.toFloat() * 2f)
            addEmber(
                ctf,
                cFurnX + cos(ang) * (0.18f + h1 * 0.44f),
                cFurnY + 0.24f,
                cFurnZ + sin(ang) * (0.18f + h1 * 0.44f),
                phase = i / 12f + h2 * 0.35f,
                riseLocal = 2.6f + h2 * 2.2f,
                speed = 0.44f + h1 * 0.34f,
                spreadLocal = 0.38f + h2 * 0.46f
            )
        }
        for (i in 0 until 12) {
            val h1 = fract(sin(i * 29.47f + 7.1f) * 28471.93f)
            val h2 = fract(sin(i * 59.83f + 4.6f) * 17924.51f)
            val ang = (i / 12f) * (PI.toFloat() * 2f)
            addEmber(
                ctf,
                cPitX + cos(ang) * (0.55f + h1 * 0.85f),
                cPitY + 0.22f,
                cPitZ + sin(ang) * (0.55f + h1 * 0.85f),
                phase = i / 12f + h1 * 0.42f,
                riseLocal = 3.0f + h2 * 2.4f,
                speed = 0.40f + h2 * 0.32f,
                spreadLocal = 0.46f + h1 * 0.48f
            )
        }
        cannonEmberCount = emberList.vertCount() - cannonEmberStart

        val emberData = emberList.toArray()
        emberVbo = uploadStaticVbo(emberData)
        builtMapMode = mode
    }

    fun draw(
        vpMat: FloatArray,
        camX: Float, camY: Float, camZ: Float,
        targetX: Float, targetY: Float, targetZ: Float,
        distance: Float,
        elapsed: Float,
        weather: WeatherState,
        worldExpansion: WorldExpansionRenderer
    ) {
        if (distance > 460f) return
        val sDx = smelterCenterX - camX; val sDz = smelterCenterZ - camZ
        val bDx = brickCenterX - camX; val bDz = brickCenterZ - camZ
        val scDx = scoutCenterX - camX; val scDz = scoutCenterZ - camZ
        val tDx = tavernCenterX - camX; val tDz = tavernCenterZ - camZ
        val cDx = cannonCenterX - camX; val cDz = cannonCenterZ - camZ
        val sNear = sDx * sDx + sDz * sDz <= 520f * 520f
        val bNear = bDx * bDx + bDz * bDz <= 520f * 520f
        val scNear = scDx * scDx + scDz * scDz <= 520f * 520f
        val tNear = tDx * tDx + tDz * tDz <= 520f * 520f
        val cNear = cDx * cDx + cDz * cDz <= 520f * 520f
        if (!sNear && !bNear && !scNear && !tNear && !cNear) return

        ensureReady()
        if (flameVbo == 0) return

        val drawSmelter = sNear && smelterFlameCount > 0 &&
            worldExpansion.isSphereVisible(smelterCenterX, smelterCenterY + 3.5f, smelterCenterZ, 26f)
        val drawBrick = bNear && brickFlameCount > 0 &&
            worldExpansion.isSphereVisible(brickCenterX, brickCenterY + 3.5f, brickCenterZ, 28f)
        val drawScout = scNear && scoutFlameCount > 0 &&
            worldExpansion.isSphereVisible(scoutCenterX, scoutCenterY + 5.5f, scoutCenterZ, 28f)
        val drawTavern = tNear && tavernFlameCount > 0 &&
            worldExpansion.isSphereVisible(tavernCenterX, tavernCenterY + 3.5f, tavernCenterZ, 26f)
        val drawCannon = cNear && cannonFlameCount > 0 &&
            worldExpansion.isSphereVisible(cannonCenterX, cannonCenterY + 4.0f, cannonCenterZ, 28f)
        if (!drawSmelter && !drawBrick && !drawScout && !drawTavern && !drawCannon) return

        // Camera right & up vectors for crisp glowing spark billboards
        var fx = targetX - camX; var fy = targetY - camY; var fz = targetZ - camZ
        val fl = max(1e-5f, sqrt(fx * fx + fy * fy + fz * fz))
        fx /= fl; fy /= fl; fz /= fl
        var rx = -fz; var rz = fx
        val rl = max(1e-5f, sqrt(rx * rx + rz * rz))
        rx /= rl; rz /= rl
        val ux = -rz * fy
        val uy = rz * fx - rx * fz
        val uz = rx * fy

        val windX = weather.windDirX * weather.windMult.coerceIn(0.6f, 2.2f)
        val windZ = weather.windDirZ * weather.windMult.coerceIn(0.6f, 2.2f)

        // AAA premultiplied-alpha volumetric fire blending (GL_ONE, GL_ONE_MINUS_SRC_ALPHA):
        // Outer orange/crimson flames richly contrast even in bright daylight, while white-hot cores
        // and hearth glow halos (alpha -> 0) accumulate as pure additive luminous radiance!
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDepthMask(false)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        val stride = 9 * 4

        // Pass 1: 3D Volumetric Flickering Flames + Pulsing Hearth Glow Halos
        GLES20.glUseProgram(flameProgram)
        GLES20.glUniformMatrix4fv(uFlameVp, 1, false, vpMat, 0)
        GLES20.glUniform1f(uFlameTime, elapsed)
        GLES20.glUniform2f(uFlameWind, windX, windZ)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, flameVbo)
        GLES20.glEnableVertexAttribArray(aFlamePos)
        GLES20.glVertexAttribPointer(aFlamePos, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glEnableVertexAttribArray(aFlameUv)
        GLES20.glVertexAttribPointer(aFlameUv, 2, GLES20.GL_FLOAT, false, stride, 3 * 4)
        GLES20.glEnableVertexAttribArray(aFlameParams)
        GLES20.glVertexAttribPointer(aFlameParams, 4, GLES20.GL_FLOAT, false, stride, 5 * 4)
        if (drawSmelter) GLES20.glDrawArrays(GLES20.GL_TRIANGLES, smelterFlameStart, smelterFlameCount)
        if (drawBrick) GLES20.glDrawArrays(GLES20.GL_TRIANGLES, brickFlameStart, brickFlameCount)
        if (drawScout) GLES20.glDrawArrays(GLES20.GL_TRIANGLES, scoutFlameStart, scoutFlameCount)
        if (drawTavern) GLES20.glDrawArrays(GLES20.GL_TRIANGLES, tavernFlameStart, tavernFlameCount)
        if (drawCannon) GLES20.glDrawArrays(GLES20.GL_TRIANGLES, cannonFlameStart, cannonFlameCount)

        GLES20.glDisableVertexAttribArray(aFlamePos)
        GLES20.glDisableVertexAttribArray(aFlameUv)
        GLES20.glDisableVertexAttribArray(aFlameParams)

        // Pass 2: Rising Swirling Glowing Sparks & Molten Splash Embers
        if (emberVbo != 0) {
            GLES20.glUseProgram(emberProgram)
            GLES20.glUniformMatrix4fv(uEmberVp, 1, false, vpMat, 0)
            GLES20.glUniform1f(uEmberTime, elapsed)
            GLES20.glUniform3f(uEmberRight, rx, 0f, rz)
            GLES20.glUniform3f(uEmberUp, ux, uy, uz)
            GLES20.glUniform2f(uEmberWind, windX, windZ)

            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, emberVbo)
            GLES20.glEnableVertexAttribArray(aEmberOrigin)
            GLES20.glVertexAttribPointer(aEmberOrigin, 3, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glEnableVertexAttribArray(aEmberCorner)
            GLES20.glVertexAttribPointer(aEmberCorner, 2, GLES20.GL_FLOAT, false, stride, 3 * 4)
            GLES20.glEnableVertexAttribArray(aEmberSeed)
            GLES20.glVertexAttribPointer(aEmberSeed, 4, GLES20.GL_FLOAT, false, stride, 5 * 4)
            if (drawSmelter && smelterEmberCount > 0) GLES20.glDrawArrays(GLES20.GL_TRIANGLES, smelterEmberStart, smelterEmberCount)
            if (drawBrick && brickEmberCount > 0) GLES20.glDrawArrays(GLES20.GL_TRIANGLES, brickEmberStart, brickEmberCount)
            if (drawScout && scoutEmberCount > 0) GLES20.glDrawArrays(GLES20.GL_TRIANGLES, scoutEmberStart, scoutEmberCount)
            if (drawTavern && tavernEmberCount > 0) GLES20.glDrawArrays(GLES20.GL_TRIANGLES, tavernEmberStart, tavernEmberCount)
            if (drawCannon && cannonEmberCount > 0) GLES20.glDrawArrays(GLES20.GL_TRIANGLES, cannonEmberStart, cannonEmberCount)

            GLES20.glDisableVertexAttribArray(aEmberOrigin)
            GLES20.glDisableVertexAttribArray(aEmberCorner)
            GLES20.glDisableVertexAttribArray(aEmberSeed)
        }

        // Restore default GL state cleanly for subsequent passes
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthFunc(GLES20.GL_LESS)
        GLES20.glDepthMask(true)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun fract(v: Float): Float = v - kotlin.math.floor(v)

    private fun uploadStaticVbo(data: FloatArray): Int {
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        val id = ids[0]
        val buf = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(data).position(0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, buf, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        return id
    }

    private fun compileAndLink(vsSrc: String, fsSrc: String): Int {
        val vs = GLES20.glCreateShader(GLES20.GL_VERTEX_SHADER)
        GLES20.glShaderSource(vs, vsSrc)
        GLES20.glCompileShader(vs)
        val fs = GLES20.glCreateShader(GLES20.GL_FRAGMENT_SHADER)
        GLES20.glShaderSource(fs, fsSrc)
        GLES20.glCompileShader(fs)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return prog
    }

    private class FloatArrayBuilder(initialCap: Int) {
        private var arr = FloatArray(initialCap)
        private var size = 0

        fun push9(
            a: Float, b: Float, c: Float,
            d: Float, e: Float,
            f: Float, g: Float, h: Float, i: Float
        ) {
            if (size + 9 > arr.size) arr = arr.copyOf(arr.size * 2)
            arr[size] = a; arr[size + 1] = b; arr[size + 2] = c
            arr[size + 3] = d; arr[size + 4] = e
            arr[size + 5] = f; arr[size + 6] = g; arr[size + 7] = h; arr[size + 8] = i
            size += 9
        }

        fun vertCount(): Int = size / 9
        fun toArray(): FloatArray = arr.copyOf(size)
    }

    companion object {
        private const val FLAME_VS = """
            attribute vec3 aPos;
            attribute vec2 aUv;
            attribute vec4 aParams;
            uniform mat4 uVP;
            uniform float uTime;
            uniform vec2 uWind;
            varying vec2 vUv;
            varying vec4 vParams;
            varying float vFlicker;

            void main() {
                vUv = aUv;
                vParams = aParams;
                vec3 wp = aPos;
                float phase = aParams.x;
                float speed = aParams.y;
                float t = uTime * speed + phase;

                // Multi-frequency organic furnace draft flicker shared with fragment shader
                float flick = 0.86
                    + 0.10 * sin(t * 2.9 + phase * 1.7)
                    + 0.07 * sin(t * 6.3 - phase * 2.3)
                    + 0.05 * cos(t * 11.4 + phase * 0.9);
                vFlicker = flick;

                if (aParams.w < 0.5) {
                    // Live 3D flame ribbon deformation: anchored solidly at coal bed (v=0),
                    // whipping, curling, and billowing vigorously toward the tips (v=1)!
                    float h = aUv.y;
                    float h2 = h * h;
                    float amp = aParams.z;

                    float waveX = sin(h * 5.4 - t * 3.3) * 0.62
                                + sin(h * 10.8 - t * 5.8 + phase * 1.4) * 0.38;
                    float waveZ = cos(h * 4.7 - t * 2.9 + phase * 2.1) * 0.60
                                + sin(h * 9.5 - t * 5.1 - phase) * 0.40;
                    float gust  = sin(t * 1.9 + phase * 0.7) * 0.5 + 0.5;

                    // Vertical roaring surge stretches & contracts individual flame tongues
                    float stretchY = (sin(t * 2.6 + phase * 2.0) * 0.12 + sin(t * 5.9) * 0.06) * h;

                    wp.x += (waveX * amp + uWind.x * amp * (0.28 + 0.20 * gust)) * h2;
                    wp.z += (waveZ * amp + uWind.y * amp * (0.28 + 0.20 * gust)) * h2;
                    wp.y += stretchY * (amp * 3.6);
                }

                gl_Position = uVP * vec4(wp, 1.0);
            }
        """

        private const val FLAME_FS = """
            precision highp float;
            uniform float uTime;
            varying vec2 vUv;
            varying vec4 vParams;
            varying float vFlicker;

            float hash21(vec2 p) {
                p = fract(p * vec2(123.34, 456.21));
                p += dot(p, p + 45.32);
                return fract(p.x * p.y);
            }

            float vnoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float a = hash21(i);
                float b = hash21(i + vec2(1.0, 0.0));
                float c = hash21(i + vec2(0.0, 1.0));
                float d = hash21(i + vec2(1.0, 1.0));
                return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
            }

            float fbm3(vec2 p) {
                float s = 0.0;
                float a = 0.55;
                for (int i = 0; i < 3; i++) {
                    s += a * vnoise(p);
                    p = p * 2.07 + vec2(13.7, 7.3);
                    a *= 0.48;
                }
                return s;
            }

            void main() {
                float phase = vParams.x;
                float speed = vParams.y;

                // Mode 1: Soft pulsing hearth-floor & firebox firelight glow halo (pure additive via alpha=0!)
                if (vParams.w >= 0.5) {
                    vec2 d = vUv * 2.0 - 1.0;
                    float r2 = dot(d, d);
                    if (r2 >= 1.0) discard;
                    float fall = exp(-r2 * 3.8) * (1.0 - smoothstep(0.55, 1.0, r2));
                    float intensity = vParams.z * vFlicker;
                    vec3 glowCol = mix(vec3(0.95, 0.24, 0.02), vec3(1.00, 0.76, 0.26), exp(-r2 * 4.5));
                    gl_FragColor = vec4(glowCol * (fall * intensity), 0.0);
                    return;
                }

                // Mode 0: Procedural 3D Volumetric Turbulent Blackbody Flame!
                float u = vUv.x;
                float v = vUv.y;
                float t = uTime * speed + phase * 1.37;

                // Domain-warped fast-rising convection eddies (creates real licking flame forks!)
                vec2 pBase = vec2((u - 0.5) * 3.6 + phase * 0.9, v * 2.7 - t * 1.55);
                float warpX = fbm3(pBase + vec2(0.0, -t * 0.65)) - 0.5;
                float warpY = fbm3(pBase * 1.45 + vec2(5.2, -t * 1.10)) - 0.5;

                // Swirl & pinch horizontal coordinate more strongly toward upper flame tips
                float cx = (u - 0.5) + warpX * (0.14 + 0.42 * v);
                float ny = clamp(v + warpY * (0.10 + 0.24 * v), 0.0, 1.08);

                // Turbulent flame density field (3-octave FBM scrolling continuously upward)
                float turb = fbm3(vec2(cx * 4.4 + phase, v * 3.8 - t * 2.15));
                float detail = vnoise(vec2(cx * 8.5 - t * 0.7, v * 7.2 - t * 3.6));

                // Natural teardrop flame taper: broad roaring base, jagged splitting licking tips!
                float halfW = mix(0.45, 0.04, pow(clamp(v, 0.0, 1.0), 1.18));
                float radial = abs(cx) / max(halfW, 0.035);
                float shape = 1.0 - radial * radial;

                // Combine organic silhouette with fast-rising turbulent eddies & tip dissolution
                float tipFade = 1.0 - smoothstep(0.54, 1.0, ny);
                float baseFade = smoothstep(0.0, 0.08, v);
                float edgeSoft = 1.0 - smoothstep(0.76, 1.0, abs(u * 2.0 - 1.0));
                float density = (shape * 0.84 + (turb - 0.35) * 0.94 + (detail - 0.45) * 0.30) * tipFade;
                density = clamp(density * baseFade * edgeSoft, 0.0, 1.35);

                float alpha = smoothstep(0.10, 0.50, density);
                if (alpha < 0.015) discard;

                // True sRGB blackbody temperature gradient:
                // crimson-red outer wisps -> roaring tangerine -> golden amber -> white-yellow core
                float temp = clamp(density * (1.06 - v * 0.56) * vFlicker + (1.0 - v) * 0.24 * shape, 0.0, 1.25);

                vec3 colCrimson = vec3(0.92, 0.09, 0.01);
                vec3 colOrange  = vec3(1.00, 0.34, 0.02);
                vec3 colGold    = vec3(1.00, 0.74, 0.14);
                vec3 colCore    = vec3(1.00, 0.97, 0.80);

                vec3 col = mix(colCrimson, colOrange, smoothstep(0.06, 0.34, temp));
                col = mix(col, colGold, smoothstep(0.32, 0.68, temp));
                col = mix(col, colCore, smoothstep(0.68, 1.02, temp));

                // Premultiplied alpha: outer crimson/orange tongues hold rich contrast in daylight,
                // while white-hot inner cores drop alpha toward pure additive luminescence!
                float emit = alpha * mix(0.62, 0.38, v) * clamp(vFlicker, 0.82, 1.15);
                float coreAdd = smoothstep(0.55, 0.98, temp);
                float occludeA = emit * mix(0.62, 0.12, coreAdd);
                gl_FragColor = vec4(col * emit, occludeA);
            }
        """

        private const val EMBER_VS = """
            attribute vec3 aOrigin;
            attribute vec2 aCorner;
            attribute vec4 aSeed;
            uniform mat4 uVP;
            uniform float uTime;
            uniform vec3 uCamRight;
            uniform vec3 uCamUp;
            uniform vec2 uWind;
            varying vec2 vCorner;
            varying float vAge;
            varying float vTwinkle;

            void main() {
                vCorner = aCorner;
                float phase = aSeed.x;
                float riseH = aSeed.y;
                float speed = aSeed.z;
                float spread = aSeed.w;

                float age = fract(uTime * speed + phase);
                vAge = age;
                vTwinkle = 0.65 + 0.35 * sin(uTime * 19.0 + phase * 37.0);

                float ang = phase * 6.283185 + age * 7.5;
                vec3 pos = aOrigin;

                if (spread < 0.0) {
                    // Parabolic molten-steel splash arc (Crucible pouring pit!)
                    float sp = -spread;
                    float radial = sp * age;
                    pos.x += cos(phase * 6.283185) * radial;
                    pos.z += sin(phase * 6.283185) * radial;
                    pos.y += riseH * (age * 2.2 - age * age * 2.2);
                } else {
                    // Swirling buoyant furnace updraft corkscrew + live wind drift
                    float swirlR = spread * (0.22 + 0.78 * age);
                    pos.x += cos(ang) * swirlR + uWind.x * age * spread * 0.85;
                    pos.z += sin(ang) * swirlR + uWind.y * age * spread * 0.85 + age * spread * 0.32;
                    pos.y += riseH * pow(age, 0.88);
                }

                // Crisp glowing spark size, stretched slightly upward along motion
                float size = mix(0.058, 0.022, age) * (0.78 + 0.36 * fract(phase * 13.7));
                vec3 worldPos = pos
                    + uCamRight * (aCorner.x * size)
                    + uCamUp * (aCorner.y * size * 1.45);

                gl_Position = uVP * vec4(worldPos, 1.0);
            }
        """

        private const val EMBER_FS = """
            precision highp float;
            varying vec2 vCorner;
            varying float vAge;
            varying float vTwinkle;

            void main() {
                float r2 = dot(vCorner, vCorner);
                if (r2 >= 1.0) discard;
                float core = exp(-r2 * 5.8) * (1.0 - smoothstep(0.65, 1.0, r2));
                float life = smoothstep(0.0, 0.08, vAge) * (1.0 - smoothstep(0.62, 1.0, vAge));
                float alpha = core * life * vTwinkle;
                if (alpha < 0.02) discard;

                // White-gold hot spark -> bright orange -> dying cherry-red ember (premultiplied alpha)
                vec3 hotCol = vec3(1.00, 0.96, 0.72);
                vec3 midCol = vec3(1.00, 0.48, 0.06);
                vec3 coolCol = vec3(0.95, 0.16, 0.01);
                vec3 col = mix(hotCol, midCol, smoothstep(0.05, 0.45, vAge));
                col = mix(col, coolCol, smoothstep(0.45, 0.95, vAge));
                gl_FragColor = vec4(col * alpha, alpha * 0.22);
            }
        """
    }
}
