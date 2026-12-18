package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class ShipRoute(
    val x0: Float, val z0: Float,
    val x1: Float, val z1: Float,
    val speed: Float,
    val phase: Float,
    val scale: Float = 1.0f
)

/**
 * Populates all outer continents, archipelago islands, harbors, fortresses, abbeys, desert citadels,
 * palm oases, snowy taiga forests, autumn woodlands, Mediterranean cypress groves, volcanic crags,
 * and ocean trade sailing ships across the 100x multi-continent medieval world!
 */
object AnnoContinentBuilder {

    private val THATCH = AnnoTextures.Tile.FARMER_ROOF
    private val SHINGLE = AnnoTextures.Tile.WORKER_SLATE_ROOF
    private val CLAY_TILE = AnnoTextures.Tile.TERRACOTTA_ROOF
    private val TIMBER = AnnoTextures.Tile.DARK_TIMBER
    private val DAUB = AnnoTextures.Tile.FARMER_WALL
    private val FACHWERK = AnnoTextures.Tile.WORKER_WALL
    private val STONE = AnnoTextures.Tile.CIVIC_BRICK
    private val LIMESTONE = AnnoTextures.Tile.CHURCH_STONE
    private val FOLIAGE = AnnoTextures.Tile.FOLIAGE_CANOPY
    private val ROCK = AnnoTextures.Tile.ROCK_CLIFF

    private fun hash01(seed: Int): Float {
        var n = seed * 374761393 + 668265263
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) and 0x7FFFFFFF).toFloat() / Int.MAX_VALUE.toFloat()
    }

    fun buildOuterContinents(smokeOut: MutableList<SmokeSource>): List<RegionMeshBundle> {
        return listOf(
            buildHeartlandOuterRegion(smokeOut),
            buildNordicContinent(smokeOut),
            buildSylvanContinent(smokeOut),
            buildDesertContinent(smokeOut),
            buildMediterraneanAndVolcano(smokeOut),
            buildArchipelagoIslands(smokeOut)
        )
    }

    // 1. Heartland Outer Ring: Southern Royal Port, Stone Lighthouse, Western Forests & Eastern Vineyards
    private fun buildHeartlandOuterRegion(smokeOut: MutableList<SmokeSource>): RegionMeshBundle {
        val mb = AnnoMeshBuilder(16384)
        val sh = AnnoMeshBuilder(4096)

        // Southern Royal Harbor Bay piers & harbor warehouses (x: 16..38, z: 74..92)
        val hy = AnnoTerrain.WATER_LEVEL
        for (px in floatArrayOf(14f, 26f, 38f)) {
            mb.addBox(px, hy + 0.1f, 84f, 2.8f, 0.7f, 15.0f, 0.62f, 0.48f, 0.32f, TIMBER)
            for (pz in floatArrayOf(78f, 84f, 90f)) {
                mb.addCylinder(px - 1.2f, hy - 0.6f, pz, 0.22f, 0.20f, 1.4f, 5, 0.44f, 0.32f, 0.20f, TIMBER)
                mb.addCylinder(px + 1.2f, hy - 0.6f, pz, 0.22f, 0.20f, 1.4f, 5, 0.44f, 0.32f, 0.20f, TIMBER)
            }
        }
        // Coastal stone warehouse & harbor tavern behind bay
        val wy = AnnoTerrain.heightAt(26f, 70f)
        if (wy > 0.2f) {
            mb.addBox(26f, wy, 70f, 9.5f, 3.6f, 5.2f, 0.88f, 0.84f, 0.76f, FACHWERK)
            mb.addGableRoofX(26f, wy + 3.6f, 70f, 10.1f, 2.4f, 5.8f, 0.84f, 0.56f, 0.42f, CLAY_TILE, DAUB)
            sh.addSoftShadowDisc(26f, wy, 70f, 6.2f)
            smokeOut.add(SmokeSource(28f, wy + 6.4f, 70f, 1.1f))
        }
        // Harbor Headland Stone Lighthouse (-6, 86)
        addLighthouse(mb, sh, -6f, 86f)

        // Outer Heartland Woodlands (ring outside Capital [-62..62, -48..48] up to radius ~140)
        for (i in 0 until 210) {
            val angle = hash01(i * 59 + 13) * (2f * PI.toFloat())
            val rad = 64f + hash01(i * 97 + 29) * 76f
            val tx = 6f + cos(angle) * rad * 1.08f
            val tz = 8f + sin(angle) * rad * 0.90f
            if (tx in -58f..58f && tz in -46f..46f) continue
            if (tx in 6f..44f && tz in 64f..98f) continue
            val ty = AnnoTerrain.heightAt(tx, tz)
            if (ty < 0.8f || ty > 15.5f) continue
            val sc = 1.15f + hash01(i * 43 + 7) * 0.95f
            if (i % 3 == 0) addPineTree(mb, sh, tx, ty, tz, sc, snowDusted = false)
            else addBroadleafTree(mb, sh, tx, ty, tz, sc, isAutumn = (i % 9 == 0))
        }

        return RegionMeshBundle("HeartlandOuter", 6f, 8f, 165f, mb.build(), sh.build())
    }

    // 2. Nordic Alpine & Fjord Continent (NW): Valgard Stone Keep, Longhouses, Fjord Docks & Snowy Taiga
    private fun buildNordicContinent(smokeOut: MutableList<SmokeSource>): RegionMeshBundle {
        val mb = AnnoMeshBuilder(24576)
        val sh = AnnoMeshBuilder(6144)

        // Valgard Nordic Cliff Fortress (-332, -238)
        val fx = -332f; val fz = -238f
        val fy = AnnoTerrain.heightAt(fx, fz)
        // Heavy dark-stone keep + steep slate roof + timber hoarding
        mb.addBox(fx, fy, fz, 11.5f, 9.5f, 10.5f, 0.72f, 0.74f, 0.78f, STONE)
        mb.addBox(fx, fy + 9.2f, fz, 12.6f, 1.8f, 11.6f, 0.56f, 0.42f, 0.28f, TIMBER)
        mb.addHipRoof(fx, fy + 11.0f, fz, 13.0f, 4.6f, 12.0f, 0.60f, 0.64f, 0.70f, SHINGLE)
        // Four stone defense turrets & palisade courtyard
        for ((dx, dz) in arrayOf(-10f to -8f, 10f to -8f, -10f to 8f, 10f to 8f)) {
            val ty = AnnoTerrain.heightAt(fx + dx, fz + dz)
            mb.addCylinder(fx + dx, ty, fz + dz, 2.2f, 2.0f, 9.2f, 8, 0.72f, 0.74f, 0.78f, STONE)
            mb.addCone(fx + dx, ty + 9.2f, fz + dz, 2.7f, 4.8f, 8, 0.52f, 0.56f, 0.64f, SHINGLE)
        }
        mb.addBox(fx, fy, fz - 8f, 20f, 4.4f, 1.4f, 0.70f, 0.72f, 0.76f, STONE)
        mb.addBox(fx, fy, fz + 8f, 20f, 4.4f, 1.4f, 0.70f, 0.72f, 0.76f, STONE)
        mb.addBox(fx - 10f, fy, fz, 1.4f, 4.4f, 16f, 0.70f, 0.72f, 0.76f, STONE)
        mb.addBox(fx + 10f, fy, fz, 1.4f, 4.4f, 16f, 0.70f, 0.72f, 0.76f, STONE)
        sh.addSoftShadowDisc(fx, fy, fz, 15f)
        smokeOut.add(SmokeSource(fx + 2f, fy + 15.5f, fz, 1.9f))

        // Nordic Timber Longhouses clustered near the fjord slope
        val longhouses = arrayOf(
            -312f to -236f, -304f to -226f, -318f to -218f, -346f to -220f,
            -356f to -232f, -326f to -212f, -296f to -238f, -338f to -206f
        )
        longhouses.forEachIndexed { idx, (hx, hz) ->
            val hy = AnnoTerrain.heightAt(hx, hz)
            if (hy > 0.4f) {
                mb.addBox(hx, hy, hz, 6.2f, 2.2f, 3.4f, 0.56f, 0.42f, 0.28f, TIMBER)
                mb.addGableRoofX(hx, hy + 2.2f, hz, 6.8f, 2.4f, 3.9f, 0.58f, 0.56f, 0.52f, SHINGLE, TIMBER)
                sh.addSoftShadowDisc(hx, hy, hz, 3.8f)
                if (idx % 3 == 0) smokeOut.add(SmokeSource(hx, hy + 4.8f, hz, 1.2f))
            }
        }

        // Dense Nordic Spruce & Snow-Dusted Alpine Taiga Forests (~220 trees)
        for (i in 0 until 230) {
            val tx = -540f + hash01(i * 73 + 19) * 320f
            val tz = -410f + hash01(i * 113 + 37) * 280f
            if (hypot(tx - fx, tz - fz) < 22f) continue
            val ty = AnnoTerrain.heightAt(tx, tz)
            if (ty < 0.7f || ty > 23.5f) continue
            val sc = 1.35f + hash01(i * 53 + 11) * 1.35f
            addPineTree(mb, sh, tx, ty, tz, sc, snowDusted = ty > 12.2f)
        }

        return RegionMeshBundle("Nordic", -385f, -275f, 215f, mb.build(), sh.build())
    }

    // 3. Sylvan Highland & Great River Continent (NE): Aurelia High Abbey, Highland Village & Autumn Woods
    private fun buildSylvanContinent(smokeOut: MutableList<SmokeSource>): RegionMeshBundle {
        val mb = AnnoMeshBuilder(24576)
        val sh = AnnoMeshBuilder(6144)

        // Aurelia High Gothic Monastery & Fortress Abbey (358, -286)
        val ax = 358f; val az = -286f
        val ay = AnnoTerrain.heightAt(ax, az)
        // Great Cathedral Nave + Transept + Soaring Belfry Spire
        mb.addBox(ax, ay, az, 15.0f, 8.2f, 7.6f, 0.90f, 0.87f, 0.80f, LIMESTONE)
        mb.addGableRoofX(ax, ay + 8.2f, az, 15.6f, 4.2f, 8.2f, 0.56f, 0.58f, 0.62f, SHINGLE, LIMESTONE)
        mb.addBox(ax - 1.5f, ay, az, 5.4f, 7.6f, 14.2f, 0.88f, 0.85f, 0.78f, LIMESTONE)
        mb.addGableRoofZ(ax - 1.5f, ay + 7.6f, az, 6.0f, 3.6f, 14.8f, 0.56f, 0.58f, 0.62f, SHINGLE, LIMESTONE)
        mb.addBox(ax + 7.2f, ay, az, 4.8f, 16.5f, 4.8f, 0.92f, 0.89f, 0.82f, LIMESTONE)
        mb.addCone(ax + 7.2f, ay + 16.5f, az, 3.2f, 9.8f, 8, 0.50f, 0.54f, 0.60f, SHINGLE)
        sh.addSoftShadowDisc(ax, ay, az, 14f)

        // Surrounding Sylvan Fachwerk & Thatched Highland Hamlet
        val houses = arrayOf(
            336f to -276f, 342f to -266f, 354f to -264f, 368f to -264f,
            378f to -272f, 346f to -302f, 364f to -304f, 382f to -290f,
            326f to -284f, 332f to -296f
        )
        houses.forEachIndexed { idx, (hx, hz) ->
            val hy = AnnoTerrain.heightAt(hx, hz)
            if (hy > 0.6f) {
                val isTile = idx % 2 == 0
                mb.addBox(hx, hy, hz, 4.6f, 3.2f, 3.8f, 0.92f, 0.88f, 0.80f, if (isTile) FACHWERK else DAUB)
                mb.addGableRoofX(hx, hy + 3.2f, hz, 5.1f, 2.2f, 4.3f, 0.92f, 0.78f, 0.62f, if (isTile) CLAY_TILE else THATCH, DAUB)
                sh.addSoftShadowDisc(hx, hy, hz, 3.4f)
                if (idx % 3 == 0) smokeOut.add(SmokeSource(hx, hy + 5.8f, hz, 1.3f))
            }
        }

        // Vast Emerald & Golden-Autumn Temperate Broadleaf Woodlands (~240 trees)
        for (i in 0 until 250) {
            val tx = 220f + hash01(i * 67 + 23) * 340f
            val tz = -415f + hash01(i * 107 + 41) * 305f
            if (hypot(tx - ax, tz - az) < 25f) continue
            val ty = AnnoTerrain.heightAt(tx, tz)
            if (ty < 0.8f || ty > 22.0f) continue
            val sc = 1.4f + hash01(i * 47 + 17) * 1.45f
            if (i % 5 == 0) addPineTree(mb, sh, tx, ty, tz, sc, snowDusted = ty > 19f)
            else addBroadleafTree(mb, sh, tx, ty, tz, sc, isAutumn = (i % 3 == 0))
        }

        return RegionMeshBundle("Sylvan", 392f, -268f, 215f, mb.build(), sh.build())
    }

    // 4. Sun-Scorched Dune & Oasis Continent (SW): Al-Qasr Sandstone Citadel, Bazaar & Emerald Date Palm Oasis
    private fun buildDesertContinent(smokeOut: MutableList<SmokeSource>): RegionMeshBundle {
        val mb = AnnoMeshBuilder(22528)
        val sh = AnnoMeshBuilder(5120)

        // Al-Qasr Sandstone Desert Citadel (-386, +268) overlooking the Emerald Oasis
        val cx = -386f; val cz = 268f
        val cy = AnnoTerrain.heightAt(cx, cz)
        // Warm sun-baked ochre sandstone palace keep with golden dome & twin slender minarets
        mb.addBox(cx, cy, cz, 14.0f, 8.5f, 12.0f, 0.94f, 0.82f, 0.62f, LIMESTONE)
        mb.addDome(cx, cy + 8.5f, cz, 5.2f, 5.4f, 4, 10, 0.92f, 0.72f, 0.34f, CLAY_TILE)
        // Corner towers & tall slender watchtower minarets
        for ((dx, dz) in arrayOf(-11f to -9f, 11f to -9f, -11f to 9f, 11f to 9f)) {
            val ty = AnnoTerrain.heightAt(cx + dx, cz + dz)
            mb.addBox(cx + dx, ty, cz + dz, 3.4f, 11.5f, 3.4f, 0.92f, 0.80f, 0.58f, LIMESTONE)
            mb.addDome(cx + dx, ty + 11.5f, cz + dz, 1.8f, 2.2f, 3, 8, 0.88f, 0.68f, 0.32f, CLAY_TILE)
        }
        // Tall sandstone spire tower
        mb.addCylinder(cx + 8.5f, cy, cz - 2.0f, 1.5f, 1.15f, 17.5f, 8, 0.95f, 0.84f, 0.64f, LIMESTONE)
        mb.addCone(cx + 8.5f, cy + 17.5f, cz - 2.0f, 1.45f, 3.6f, 8, 0.92f, 0.74f, 0.34f, CLAY_TILE)
        // Sandstone outer curtain wall
        mb.addBox(cx, cy, cz - 9f, 22f, 4.8f, 1.5f, 0.90f, 0.78f, 0.58f, LIMESTONE)
        mb.addBox(cx, cy, cz + 9f, 22f, 4.8f, 1.5f, 0.90f, 0.78f, 0.58f, LIMESTONE)
        mb.addBox(cx - 11f, cy, cz, 1.5f, 4.8f, 18f, 0.90f, 0.78f, 0.58f, LIMESTONE)
        mb.addBox(cx + 11f, cy, cz, 1.5f, 4.8f, 18f, 0.90f, 0.78f, 0.58f, LIMESTONE)
        sh.addSoftShadowDisc(cx, cy, cz, 16f)

        // Desert Bazaar Courtyards & Colorful Silk Pavilion Tents between Citadel and Oasis
        val bazaar = arrayOf(
            -366f to 264f, -360f to 272f, -372f to 282f, -356f to 258f,
            -382f to 290f, -396f to 288f, -408f to 276f, -364f to 286f
        )
        bazaar.forEachIndexed { i, (bx, bz) ->
            val by = AnnoTerrain.heightAt(bx, bz)
            if (by > 0.3f) {
                mb.addBox(bx, by, bz, 4.8f, 3.4f, 4.2f, 0.93f, 0.81f, 0.60f, LIMESTONE)
                if (i % 2 == 0) {
                    mb.addCone(bx + 3.4f, by + 1.2f, bz, 2.2f, 2.0f, 6, 0.88f, 0.34f, 0.24f, DAUB)
                } else {
                    mb.addCone(bx + 3.4f, by + 1.2f, bz, 2.2f, 2.0f, 6, 0.90f, 0.72f, 0.26f, DAUB)
                }
                sh.addSoftShadowDisc(bx, by, bz, 3.6f)
            }
        }
        smokeOut.add(SmokeSource(cx - 4f, cy + 12f, cz, 1.4f))

        // Lush Ring of 85 Desert Date Palms encircling the Emerald Oasis Lake (-342, +246)!
        for (i in 0 until 85) {
            val angle = hash01(i * 53 + 11) * (2f * PI.toFloat())
            val dist = 19f + hash01(i * 89 + 29) * 26f
            val px = -342f + cos(angle) * dist * 1.15f
            val pz = 246f + sin(angle) * dist * 0.92f
            val py = AnnoTerrain.heightAt(px, pz)
            if (py < 0.1f || py > 5.5f) continue
            addPalmTree(mb, sh, px, py, pz, 1.2f + hash01(i * 37) * 0.95f)
        }

        // Desert Red-Sandstone Wind-Carved Rock Arches / Boulders across the dunes
        for (i in 0 until 55) {
            val rx = -540f + hash01(i * 101 + 7) * 310f
            val rz = 145f + hash01(i * 139 + 19) * 270f
            val ry = AnnoTerrain.heightAt(rx, rz)
            if (ry < 1.2f) continue
            val s = 1.6f + hash01(i * 61) * 3.2f
            mb.addDome(rx, ry - 0.5f, rz, s * 1.2f, s * 0.95f, 2, 6, 0.76f, 0.48f, 0.32f, ROCK)
        }

        return RegionMeshBundle("Desert", -390f, 275f, 215f, mb.build(), sh.build())
    }

    // 5. Mediterranean Harbor Peninsula (SE-inner) + Mount Ignis Active Volcanic Island (SE-outer)
    private fun buildMediterraneanAndVolcano(smokeOut: MutableList<SmokeSource>): RegionMeshBundle {
        val mb = AnnoMeshBuilder(24576)
        val sh = AnnoMeshBuilder(6144)

        // Port Valenza Fortified Mediterranean Trade City (278, 198)
        val px = 278f; val pz = 198f
        val py = AnnoTerrain.heightAt(px, pz)
        // Stone Coastal Citadel & Bell Tower
        mb.addBox(px, py, pz, 11.5f, 7.2f, 9.0f, 0.94f, 0.90f, 0.80f, LIMESTONE)
        mb.addHipRoof(px, py + 7.2f, pz, 12.2f, 3.2f, 9.6f, 0.92f, 0.52f, 0.34f, CLAY_TILE)
        mb.addBox(px - 6.8f, py, pz - 2.5f, 4.0f, 13.5f, 4.0f, 0.95f, 0.91f, 0.82f, LIMESTONE)
        mb.addHipRoof(px - 6.8f, py + 13.5f, pz - 2.5f, 4.5f, 2.8f, 4.5f, 0.92f, 0.50f, 0.32f, CLAY_TILE)
        sh.addSoftShadowDisc(px, py, pz, 11f)

        // Sunlit Terracotta-Roofed Mediterranean Villas cascading along the crescent harbor
        val villas = arrayOf(
            262f to 206f, 270f to 214f, 286f to 212f, 296f to 204f, 294f to 190f,
            282f to 184f, 268f to 190f, 254f to 196f, 304f to 214f, 276f to 224f,
            290f to 226f, 310f to 198f
        )
        villas.forEachIndexed { i, (vx, vz) ->
            val vy = AnnoTerrain.heightAt(vx, vz)
            if (vy > 0.5f) {
                mb.addBox(vx, vy, vz, 5.2f, 3.8f, 4.4f, 0.95f, 0.90f, 0.78f, DAUB)
                mb.addHipRoof(vx, vy + 3.8f, vz, 5.8f, 1.8f, 5.0f, 0.94f, 0.54f, 0.36f, CLAY_TILE)
                sh.addSoftShadowDisc(vx, vy, vz, 3.8f)
                if (i % 4 == 0) smokeOut.add(SmokeSource(vx, vy + 6.0f, vz, 1.1f))
            }
        }
        // Harbor stone mole & Mediterranean lighthouse on bay headland
        addLighthouse(mb, sh, 234f, 188f)
        mb.addBox(254f, AnnoTerrain.WATER_LEVEL + 0.15f, 178f, 3.4f, 0.9f, 16f, 0.74f, 0.68f, 0.56f, STONE)

        // Mediterranean Cypress & Olive Groves (~160 trees across the sunlit peninsula)
        for (i in 0 until 165) {
            val tx = 210f + hash01(i * 67 + 13) * 205f
            val tz = 130f + hash01(i * 97 + 29) * 195f
            if (hypot(tx - px, tz - pz) < 24f) continue
            val ty = AnnoTerrain.heightAt(tx, tz)
            if (ty < 0.7f || ty > 16f) continue
            val sc = 1.25f + hash01(i * 41) * 1.05f
            if (i % 2 == 0) addCypressTree(mb, sh, tx, ty, tz, sc)
            else addBroadleafTree(mb, sh, tx, ty, tz, sc * 0.9f, isAutumn = false)
        }

        // Mount Ignis Active Volcano (505, 348): Jagged Obsidian Basalt Spires + Towering Volcanic Ash Plumes!
        for (i in 0 until 18) {
            val a = i * (2f * PI.toFloat() / 18f)
            val rad = 16.5f + hash01(i * 31) * 5.5f
            val sx = 505f + cos(a) * rad
            val sz = 348f + sin(a) * rad
            val sy = AnnoTerrain.heightAt(sx, sz)
            mb.addCone(sx, sy - 1.5f, sz, 3.8f + hash01(i * 47) * 2.6f, 7.5f + hash01(i * 71) * 5.5f, 5, 0.22f, 0.20f, 0.20f, ROCK)
        }
        // Dramatic towering volcanic smoke columns rising above Mount Ignis caldera!
        smokeOut.add(SmokeSource(505f, 36.5f, 348f, 5.2f))
        smokeOut.add(SmokeSource(500f, 39.5f, 344f, 4.4f))
        smokeOut.add(SmokeSource(510f, 38.0f, 353f, 3.8f))

        return RegionMeshBundle("MedVolcano", 395f, 275f, 240f, mb.build(), sh.build())
    }

    // 6. Four Ocean Strait Archipelago Islands (Lighthouses, Sea Towers, Pines & Palms)
    private fun buildArchipelagoIslands(smokeOut: MutableList<SmokeSource>): RegionMeshBundle {
        val mb = AnnoMeshBuilder(8192)
        val sh = AnnoMeshBuilder(2048)

        addLighthouse(mb, sh, -206f, 18f)
        addLighthouse(mb, sh, 28f, -295f)
        smokeOut.add(SmokeSource(-206f, AnnoTerrain.heightAt(-206f, 18f) + 12f, 18f, 0.9f))

        val islands = arrayOf(
            floatArrayOf(-206f, 18f, 0f),
            floatArrayOf(28f, -295f, 0f),
            floatArrayOf(-52f, 318f, 1f),
            floatArrayOf(118f, 286f, 1f)
        )
        for ((idx, isl) in islands.withIndex()) {
            val cx = isl[0]; val cz = isl[1]; val tropical = isl[2] > 0.5f
            for (k in 0 until 26) {
                val a = hash01((idx * 100 + k) * 43) * (2f * PI.toFloat())
                val r = 6f + hash01((idx * 100 + k) * 79) * 26f
                val tx = cx + cos(a) * r
                val tz = cz + sin(a) * r
                val ty = AnnoTerrain.heightAt(tx, tz)
                if (ty < 0.6f) continue
                val sc = 1.15f + hash01(k * 37 + idx) * 0.9f
                if (tropical) addPalmTree(mb, sh, tx, ty, tz, sc)
                else addPineTree(mb, sh, tx, ty, tz, sc, snowDusted = false)
            }
        }
        return RegionMeshBundle("Archipelago", 0f, 0f, 450f, mb.build(), sh.build())
    }

    /** 12 animated medieval sailing cogs & caravels navigating the ocean channels between all 5 continents! */
    fun buildShipRoutes(): List<ShipRoute> = listOf(
        // Heartland <-> Nordic Strait
        ShipRoute(-155f, -75f, -250f, -185f, 0.016f, 0.10f, 1.35f),
        ShipRoute(-230f, -120f, -125f, -155f, 0.014f, 0.62f, 1.25f),
        // Heartland <-> Sylvan Strait
        ShipRoute(145f, -110f, 255f, -165f, 0.015f, 0.25f, 1.35f),
        ShipRoute(195f, -65f, 170f, -220f, 0.013f, 0.78f, 1.20f),
        // Heartland <-> Desert Sea
        ShipRoute(-140f, 115f, -255f, 165f, 0.015f, 0.40f, 1.40f),
        ShipRoute(-175f, 190f, -90f, 235f, 0.014f, 0.85f, 1.25f),
        // Heartland <-> Mediterranean Port Valenza
        ShipRoute(45f, 115f, 235f, 165f, 0.016f, 0.15f, 1.45f),
        ShipRoute(155f, 145f, 215f, 75f, 0.014f, 0.55f, 1.30f),
        // North Sea & South Sea grand cross-ocean voyages
        ShipRoute(-165f, -270f, 185f, -275f, 0.011f, 0.33f, 1.45f),
        ShipRoute(-185f, 345f, 190f, 340f, 0.012f, 0.72f, 1.40f),
        // Volcanic Island Strait & Far East Sea
        ShipRoute(385f, 355f, 430f, 210f, 0.015f, 0.48f, 1.30f),
        ShipRoute(-265f, -40f, -275f, 110f, 0.014f, 0.90f, 1.35f)
    )

    /** Detailed 3D medieval wooden sailing cog / caravel with billowing cream sail & crimson cross! */
    fun buildSailingShipMesh(): MeshData {
        val mb = AnnoMeshBuilder(512)
        // Curved wooden hull + bowsprit + raised medieval stern castle
        mb.addBox(0f, 0.05f, 0f, 1.8f, 0.95f, 4.4f, 0.52f, 0.36f, 0.22f, TIMBER)
        mb.addCone(0f, 0.45f, 2.35f, 0.85f, 1.4f, 4, 0.50f, 0.34f, 0.20f, TIMBER)
        mb.addBox(0f, 0.95f, -1.45f, 1.85f, 0.85f, 1.35f, 0.58f, 0.40f, 0.24f, TIMBER)
        // Main wooden mast + cross-yard
        mb.addCylinder(0f, 0.95f, 0.1f, 0.14f, 0.09f, 4.8f, 6, 0.48f, 0.34f, 0.20f, TIMBER)
        mb.addBox(0f, 4.35f, 0.15f, 3.6f, 0.16f, 0.16f, 0.48f, 0.34f, 0.20f, TIMBER)
        // Billowing medieval cream-linen square sail + red heraldic cross stripe
        mb.addBox(0f, 1.95f, 0.38f, 3.3f, 2.35f, 0.22f, 0.96f, 0.92f, 0.84f, DAUB)
        mb.addBox(0f, 2.95f, 0.46f, 1.8f, 0.32f, 0.12f, 0.84f, 0.24f, 0.20f, CLAY_TILE)
        mb.addBox(0f, 2.35f, 0.46f, 0.32f, 1.55f, 0.12f, 0.84f, 0.24f, 0.20f, CLAY_TILE)
        // Top mast crimson royal pennant
        mb.addBox(0f, 5.55f, -0.35f, 0.08f, 0.32f, 1.15f, 0.86f, 0.22f, 0.18f, CLAY_TILE)
        return mb.build()
    }

    private fun addLighthouse(mb: AnnoMeshBuilder, sh: AnnoMeshBuilder, x: Float, z: Float) {
        val y = AnnoTerrain.heightAt(x, z)
        if (y < 0.2f) return
        mb.addCylinder(x, y, z, 2.4f, 1.65f, 10.5f, 8, 0.94f, 0.91f, 0.85f, LIMESTONE)
        mb.addCylinder(x, y + 10.5f, z, 1.9f, 1.9f, 1.6f, 8, 0.98f, 0.84f, 0.44f, CLAY_TILE)
        mb.addCone(x, y + 12.1f, z, 2.15f, 2.6f, 8, 0.84f, 0.34f, 0.24f, CLAY_TILE)
        sh.addSoftShadowDisc(x, y, z, 3.8f)
    }

    private fun addPineTree(
        mb: AnnoMeshBuilder, sh: AnnoMeshBuilder,
        x: Float, y: Float, z: Float, s: Float,
        snowDusted: Boolean
    ) {
        mb.addCylinder(x, y, z, 0.18f * s, 0.11f * s, 1.1f * s, 5, 0.40f, 0.29f, 0.19f, TIMBER)
        val r1 = if (snowDusted) 0.36f else 0.24f
        val g1 = if (snowDusted) 0.48f else 0.40f
        val b1 = if (snowDusted) 0.36f else 0.21f
        mb.addCone(x, y + 0.72f * s, z, 1.05f * s, 1.85f * s, 6, r1, g1, b1, FOLIAGE)
        mb.addCone(x, y + 1.85f * s, z, 0.82f * s, 1.65f * s, 6,
            if (snowDusted) 0.74f else 0.28f,
            if (snowDusted) 0.80f else 0.45f,
            if (snowDusted) 0.82f else 0.23f,
            if (snowDusted) DAUB else FOLIAGE
        )
        mb.addCone(x, y + 2.95f * s, z, 0.52f * s, 1.30f * s, 5,
            if (snowDusted) 0.94f else 0.33f,
            if (snowDusted) 0.96f else 0.49f,
            if (snowDusted) 0.98f else 0.26f,
            if (snowDusted) DAUB else FOLIAGE
        )
        sh.addSoftShadowDisc(x - 0.5f * s, y, z + 0.25f * s, 1.25f * s)
    }

    private fun addBroadleafTree(
        mb: AnnoMeshBuilder, sh: AnnoMeshBuilder,
        x: Float, y: Float, z: Float, s: Float,
        isAutumn: Boolean
    ) {
        mb.addCylinder(x, y, z, 0.20f * s, 0.13f * s, 1.2f * s, 5, 0.42f, 0.31f, 0.20f, TIMBER)
        val r = if (isAutumn) 0.78f else 0.38f
        val g = if (isAutumn) 0.54f else 0.54f
        val b = if (isAutumn) 0.20f else 0.22f
        mb.addDome(x, y + 1.25f * s, z, 1.08f * s, 1.02f * s, 2, 6, r * 1.1f, g * 1.1f, b * 1.04f, FOLIAGE)
        mb.addDome(x - 0.52f * s, y + 0.95f * s, z + 0.32f * s, 0.78f * s, 0.72f * s, 2, 5, r * 0.88f, g * 0.90f, b * 0.88f, FOLIAGE)
        sh.addSoftShadowDisc(x - 0.5f * s, y, z + 0.25f * s, 1.35f * s)
    }

    private fun addCypressTree(mb: AnnoMeshBuilder, sh: AnnoMeshBuilder, x: Float, y: Float, z: Float, s: Float) {
        mb.addCylinder(x, y, z, 0.14f * s, 0.09f * s, 0.85f * s, 5, 0.42f, 0.30f, 0.20f, TIMBER)
        mb.addCone(x, y + 0.65f * s, z, 0.56f * s, 3.85f * s, 6, 0.24f, 0.42f, 0.22f, FOLIAGE)
        sh.addSoftShadowDisc(x - 0.4f * s, y, z + 0.2f * s, 0.85f * s)
    }

    private fun addPalmTree(mb: AnnoMeshBuilder, sh: AnnoMeshBuilder, x: Float, y: Float, z: Float, s: Float) {
        mb.addCylinder(x, y, z, 0.18f * s, 0.12f * s, 3.1f * s, 5, 0.54f, 0.42f, 0.28f, TIMBER)
        mb.addDome(x, y + 2.9f * s, z, 1.45f * s, 0.62f * s, 2, 6, 0.34f, 0.58f, 0.24f, FOLIAGE)
        sh.addSoftShadowDisc(x - 0.5f * s, y, z + 0.25f * s, 1.25f * s)
    }
}
