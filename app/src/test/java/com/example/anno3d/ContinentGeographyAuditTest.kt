package com.example.anno3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ContinentGeographyAuditTest {

    private data class RegionBox(
        val name: String,
        val minX: Float,
        val maxX: Float,
        val minZ: Float,
        val maxZ: Float,
        val isContinent: Boolean = true
    )

    @Test
    fun auditContinentAreasAndSilhouettes() {
        val regions = listOf(
            RegionBox("Aurelia (Main)", -6600f, 6600f, -5400f, 5400f),
            RegionBox("Nordheim (NW)", WorldGeography.TIER4_MIN_X, WorldGeography.TIER4_MAX_X, WorldGeography.TIER4_MIN_Z, WorldGeography.TIER4_MAX_Z),
            RegionBox("Solaris (NE)", WorldGeography.TIER5_MIN_X, WorldGeography.TIER5_MAX_X, WorldGeography.TIER5_MIN_Z, WorldGeography.TIER5_MAX_Z),
            RegionBox("Saharania (SW)", WorldGeography.TIER6_MIN_X, WorldGeography.TIER6_MAX_X, WorldGeography.TIER6_MIN_Z, WorldGeography.TIER6_MAX_Z),
            RegionBox("Verdantia (SE)", WorldGeography.TIER7_MIN_X, WorldGeography.TIER7_MAX_X, WorldGeography.TIER7_MIN_Z, WorldGeography.TIER7_MAX_Z),
            RegionBox("Valeria (N)", WorldGeography.TIER8_MIN_X, WorldGeography.TIER8_MAX_X, WorldGeography.TIER8_MIN_Z, WorldGeography.TIER8_MAX_Z),
            RegionBox("Sylvania (S)", WorldGeography.TIER9_MIN_X, WorldGeography.TIER9_MAX_X, WorldGeography.TIER9_MIN_Z, WorldGeography.TIER9_MAX_Z),
            RegionBox("Avalon (W)", WorldGeography.TIER10_MIN_X, WorldGeography.TIER10_MAX_X, WorldGeography.TIER10_MIN_Z, WorldGeography.TIER10_MAX_Z),
            RegionBox("Eldoria (E)", WorldGeography.TIER11_MIN_X, WorldGeography.TIER11_MAX_X, WorldGeography.TIER11_MIN_Z, WorldGeography.TIER11_MAX_Z),
            RegionBox(
                "Polar North",
                -10000f + WorldGeography.POLAR_NORTH_DX, 10000f + WorldGeography.POLAR_NORTH_DX,
                -23800f + WorldGeography.POLAR_NORTH_DZ, -18600f + WorldGeography.POLAR_NORTH_DZ,
                isContinent = false
            ),
            RegionBox(
                "Polar South",
                -12500f + WorldGeography.POLAR_SOUTH_DX, 12500f + WorldGeography.POLAR_SOUTH_DX,
                18600f + WorldGeography.POLAR_SOUTH_DZ, 23800f + WorldGeography.POLAR_SOUTH_DZ,
                isContinent = false
            )
        )

        // 1. Verify ZERO overlap among all 9 continent bounding boxes (Aurelia + TIER4..TIER11)
        val continentBoxes = regions.filter { it.isContinent }
        for (i in continentBoxes.indices) {
            for (j in i + 1 until continentBoxes.size) {
                val a = continentBoxes[i]
                val b = continentBoxes[j]
                val overlapsX = a.minX < b.maxX && a.maxX > b.minX
                val overlapsZ = a.minZ < b.maxZ && a.maxZ > b.minZ
                assertTrue(
                    "Continent boxes overlap: ${a.name} and ${b.name}",
                    !(overlapsX && overlapsZ)
                )
            }
        }

        // 2. Verify true random non-circular placement (wide radial spread, open-ocean sector gap, distinct X/Z)
        val centersX = continentBoxes.map { ((it.minX + it.maxX) * 0.5f).toInt() }.toSet()
        val centersZ = continentBoxes.map { ((it.minZ + it.maxZ) * 0.5f).toInt() }.toSet()
        assertTrue("Continents should not align on a symmetric X grid (distinct X=${centersX.size})", centersX.size >= 8)
        assertTrue("Continents should not align on a symmetric Z grid (distinct Z=${centersZ.size})", centersZ.size >= 8)
        val outerBoxes = continentBoxes.filter { !it.name.startsWith("Aurelia") }
        val outerRadii = outerBoxes.map { kotlin.math.hypot((it.minX + it.maxX) * 0.5f, (it.minZ + it.maxZ) * 0.5f) }
        val radialSpread = (outerRadii.maxOrNull() ?: 0f) - (outerRadii.minOrNull() ?: 0f)
        val outerAngles = outerBoxes.map { kotlin.math.atan2((it.minZ + it.maxZ) * 0.5f, (it.minX + it.maxX) * 0.5f) }.sorted()
        var maxGap = (outerAngles[0] + (kotlin.math.PI * 2.0).toFloat()) - outerAngles.last()
        for (k in 1 until outerAngles.size) {
            val g = outerAngles[k] - outerAngles[k - 1]
            if (g > maxGap) maxGap = g
        }
        println(String.format("Random layout seed=%d | radialSpread=%.0fu | maxAngularGap=%.1f deg", WorldGeography.worldLayoutSeed, radialSpread, Math.toDegrees(maxGap.toDouble())))
        for (b in continentBoxes) {
            println(String.format("  %-16s center=(%7.0f, %7.0f) box=[%7.0f..%7.0f, %7.0f..%7.0f]", b.name, (b.minX + b.maxX) * 0.5f, (b.minZ + b.maxZ) * 0.5f, b.minX, b.maxX, b.minZ, b.maxZ))
        }
        assertTrue("Continents should have wide radial spread (not a ring), got $radialSpread", radialSpread >= 8000f)
        assertTrue("Continents should not form an evenly spaced ring (maxAngGap=${Math.toDegrees(maxGap.toDouble())} deg)", maxGap >= 1.30f)

        val step = 150f
        val cellArea = step * step
        var mainArea = 0.0
        val areas = LinkedHashMap<String, Double>()

        println("=== CONTINENT LAND AREA & SILHOUETTE AUDIT ===")
        for (r in regions) {
            var landCells = 0
            var totalCells = 0
            var z = r.minZ + step * 0.5f
            while (z < r.maxZ) {
                var x = r.minX + step * 0.5f
                while (x < r.maxX) {
                    totalCells++
                    if (WorldGeography.continentMask(x, z) > 0f) landCells++
                    x += step
                }
                z += step
            }
            val areaM = (landCells * cellArea) / 1_000_000.0
            areas[r.name] = areaM
            if (r.name.startsWith("Aurelia")) mainArea = areaM
            val pct = if (mainArea > 0.0) (areaM / mainArea) * 100.0 else 100.0
            println(String.format("%-16s : %6.2f M sq u (%5.1f%% of Aurelia) [fill=%4.1f%%]", r.name, areaM, pct, 100.0 * landCells / totalCells))
        }

        // 3. Verify all 8 outer continents match Aurelia's land area within ±5%
        assertTrue("Main continent area must be positive", mainArea > 40.0)
        for (r in continentBoxes) {
            if (!r.name.startsWith("Aurelia")) {
                val area = areas[r.name] ?: 0.0
                val ratio = area / mainArea
                println("Check ${r.name}: ratio=${String.format("%.3f", ratio)} (diff=${String.format("%+.1f%%", (ratio - 1.0) * 100.0)})")
                assertTrue("${r.name} area too different from Aurelia: $ratio", abs(ratio - 1.0) <= 0.05)
            }
        }

        // 4. Verify all 22 expanded lakes sit cleanly on solid dry land
        for (lake in WorldGeography.expandedLakes) {
            val m = WorldGeography.continentMask(lake.x, lake.z)
            assertTrue("Lake ${lake.id} at (${lake.x}, ${lake.z}) is not on solid land (mask=$m)", m > 0.15f)
        }

        // 5. Verify all 20 uninhabited islands (무인도): varied shapes & biomes, real dry land, separated from continents
        val islands = WorldGeography.uninhabitedIslands
        assertTrue("Expected at least 16 uninhabited islands, got ${islands.size}", islands.size >= 16)
        val distinctBiomes = islands.map { it.biome }.toSet()
        val distinctShapes = islands.map { it.shape }.toSet()
        assertTrue("Expected >= 8 distinct island biomes, got ${distinctBiomes.size}", distinctBiomes.size >= 8)
        assertTrue("Expected >= 8 distinct island shapes, got ${distinctShapes.size}", distinctShapes.size >= 8)

        println("=== UNINHABITED ISLANDS AUDIT (${islands.size} islands, ${distinctBiomes.size} biomes, ${distinctShapes.size} shapes) ===")
        for (isl in islands) {
            // Center must lie cleanly outside all 9 continent boxes
            for (c in continentBoxes) {
                val insideContinent = isl.cx >= c.minX && isl.cx <= c.maxX && isl.cz >= c.minZ && isl.cz <= c.maxZ
                assertTrue("Uninhabited island ${isl.id} sits inside continent box ${c.name}", !insideContinent)
            }
            var dryHits = 0
            var maxMask = -1f
            val rStep = isl.radius * 0.22f
            var dz = -isl.radius
            while (dz <= isl.radius) {
                var dx = -isl.radius
                while (dx <= isl.radius) {
                    val m = WorldGeography.continentMask(isl.cx + dx, isl.cz + dz)
                    if (m > maxMask) maxMask = m
                    if (m > 0.10f) dryHits++
                    dx += rStep
                }
                dz += rStep
            }
            println(String.format("  %-26s (%7.0f, %7.0f) r=%4.0f %-21s %-21s dryHits=%2d maxMask=%.2f", isl.id, isl.cx, isl.cz, isl.radius, isl.shape.name, isl.biome.name, dryHits, maxMask))
            assertTrue("Uninhabited island ${isl.id} has insufficient dry land (dryHits=$dryHits, maxMask=$maxMask)", dryHits >= 4 && maxMask > 0.15f)
        }

        // 6. Full 78x38 World Map ASCII Visualization
        println("=== FULL 72,000 x 56,000 WORLD MAP (# = continent/polar, * = uninhabited island, . = ocean) ===")
        val mapCols = 78
        val mapRows = 38
        val sb = StringBuilder()
        for (row in 0 until mapRows) {
            val wz = -WorldGeography.HALF_D + (row + 0.5f) / mapRows * WorldGeography.WORLD_DEPTH
            sb.append("|")
            for (col in 0 until mapCols) {
                val wx = -WorldGeography.HALF_W + (col + 0.5f) / mapCols * WorldGeography.WORLD_WIDTH
                val m = WorldGeography.continentMask(wx, wz)
                val nearUninhabited = islands.any { isl ->
                    val dx = wx - isl.cx; val dz = wz - isl.cz
                    dx * dx + dz * dz <= (isl.radius * 1.15f) * (isl.radius * 1.15f)
                }
                val ch = when {
                    nearUninhabited && m > 0f -> '*'
                    m > 0.12f -> '#'
                    m > 0f -> '+'
                    else -> '.'
                }
                sb.append(ch)
            }
            sb.append("|\n")
        }
        print(sb.toString())
    }

    @Test
    fun verifyRandomLayoutGeneratorAcross25Seeds() {
        val seenNordheimCenters = HashSet<String>()
        for (s in 1L..25L) {
            val layout = WorldGeography.generateRandomWorldLayout(s * 982451653L + 1337L)
            seenNordheimCenters.add("${layout.continentCx[0].toInt()},${layout.continentCz[0].toInt()}")
            val boxes = ArrayList<FloatArray>(11)
            boxes.add(floatArrayOf(-6600f, 6600f, -5400f, 5400f))
            boxes.add(floatArrayOf(-10000f + layout.polarNorthDx, 10000f + layout.polarNorthDx, -23800f + layout.polarNorthDz, -18600f + layout.polarNorthDz))
            boxes.add(floatArrayOf(-12500f + layout.polarSouthDx, 12500f + layout.polarSouthDx, 18600f + layout.polarSouthDz, 23800f + layout.polarSouthDz))
            for (i in 0 until 8) {
                val cx = layout.continentCx[i]
                val cz = layout.continentCz[i]
                assertTrue("Seed $s continent $i cx not 200u-aligned: $cx", abs(cx % 200f) < 0.01f)
                assertTrue("Seed $s continent $i cz not 200u-aligned: $cz", abs(cz % 200f) < 0.01f)
                boxes.add(floatArrayOf(cx - 6600f, cx + 6600f, cz - 5400f, cz + 5400f))
            }
            for (i in boxes.indices) {
                for (j in i + 1 until boxes.size) {
                    val a = boxes[i]; val b = boxes[j]
                    val ovX = a[0] < b[1] && a[1] > b[0]
                    val ovZ = a[2] < b[3] && a[3] > b[2]
                    assertTrue("Seed $s overlap between box $i and box $j", !(ovX && ovZ))
                }
            }
        }
        assertTrue("Expected distinct random continent positions across 25 seeds, got ${seenNordheimCenters.size}", seenNordheimCenters.size >= 20)
    }

    @Test
    fun verifyFixedWorldLayoutDeterminism() {
        val a = WorldGeography.generateRandomWorldLayout(WorldGeography.worldLayoutSeed)
        val b = WorldGeography.generateRandomWorldLayout(WorldGeography.worldLayoutSeed)
        assertTrue("Fixed layout continentCx must be deterministic", a.continentCx.contentEquals(b.continentCx))
        assertTrue("Fixed layout continentCz must be deterministic", a.continentCz.contentEquals(b.continentCz))
        assertTrue("Fixed layout polarNorth must be deterministic", a.polarNorthDx == b.polarNorthDx && a.polarNorthDz == b.polarNorthDz)
        assertTrue("Fixed layout polarSouth must be deterministic", a.polarSouthDx == b.polarSouthDx && a.polarSouthDz == b.polarSouthDz)
        assertTrue("Fixed layout Ignis must be deterministic", a.ignisX == b.ignisX && a.ignisZ == b.ignisZ)
        assertTrue("Fixed layout Pelagia must be deterministic", a.pelagiaX == b.pelagiaX && a.pelagiaZ == b.pelagiaZ)
        assertTrue("Fixed layout islandCx must be deterministic", a.islandCx.contentEquals(b.islandCx))
        assertTrue("Fixed layout islandCz must be deterministic", a.islandCz.contentEquals(b.islandCz))
        assertTrue("Fixed layout islandRot must be deterministic", a.islandRot.contentEquals(b.islandRot))
    }

    @Test
    fun verifyAureliaInteriorNoSinkholes() {
        var minMask = Float.POSITIVE_INFINITY
        for (z in -2200..2200 step 40) {
            for (x in -2400..2400 step 40) {
                val m = WorldGeography.continentMask(x.toFloat(), z.toFloat())
                if (m < minMask) minMask = m
                assertTrue(
                    "Inland sinkhole / false coastal beach in Aurelia heartland at ($x, $z): mask=$m",
                    m >= 0.16f
                )
            }
        }
        for (z in 560..1360 step 40) {
            for (x in -1000..100 step 40) {
                val s = WorldGeography.sampleTerrain(x.toFloat(), z.toFloat())
                assertTrue(
                    "Inland terrain dipped below ocean plane at ($x, $z): height=${s.height}",
                    s.height > -0.85f
                )
            }
        }
        assertTrue("Expected solid Aurelia interior minMask >= 0.16f, got $minMask", minMask >= 0.16f)
    }

    @Test
    fun verifyRiverSandbarTerrainZones() {
        val sandbars = WorldGeography.riverSandbarSites
        val distinctRivers = sandbars.map { it.riverId }.toSet()
        println("=== RIVERSIDE SANDBAR AUDIT (${sandbars.size} sites across ${distinctRivers.size} rivers) ===")
        for (sb in sandbars) {
            println("  resolved: ${sb.id} on ${sb.riverId} t=${String.format("%.2f", sb.riverT)} (${sb.x.toInt()}, ${sb.z.toInt()})")
        }
        assertTrue("Expected all 36 riverside sandbars to resolve cleanly, got ${sandbars.size}", sandbars.size == 36)
        assertTrue("Expected all 18 non-sand rivers to have sandbars, got ${distinctRivers.size}", distinctRivers.size == 18)

        for (i in sandbars.indices) {
            val sb = sandbars[i]
            // 1. Strictly ZERO sandbars on Saharania (sand/desert continent) or any uninhabited island
            assertTrue("Sandbar ${sb.id} must NOT be on Saharania river!", !sb.riverId.contains("saharania", ignoreCase = true))
            val inSaharaniaBox = sb.x in WorldGeography.TIER6_MIN_X..WorldGeography.TIER6_MAX_X &&
                sb.z in WorldGeography.TIER6_MIN_Z..WorldGeography.TIER6_MAX_Z
            assertTrue("Sandbar ${sb.id} lies inside Saharania continent box!", !inSaharaniaBox)
            assertTrue(
                "Sandbar ${sb.id} must NOT sit on an uninhabited island!",
                WorldGeography.findUninhabitedIslandAt(sb.x, sb.z) == null
            )

            // 2. Strictly clear of locked Aurelia inner heartland (±660)
            assertTrue(
                "Sandbar ${sb.id} too close to locked village heartland at (${sb.x}, ${sb.z})",
                abs(sb.x) >= 660f || abs(sb.z) >= 660f
            )

            // 3. Dry continental riverbank with SANDY_BEACH biome & strong PBR sandSnowWeight
            val mask = WorldGeography.continentMask(sb.x, sb.z)
            val sample = WorldGeography.sampleTerrain(sb.x, sb.z)
            println(
                String.format(
                    "  %-24s river=%-24s (%7.0f, %7.0f) mask=%.2f y=%.1f wy=%.1f sandW=%.2f biome=%s",
                    sb.id, sb.riverId, sb.x, sb.z, mask, sample.height, sb.waterY, sample.sandSnowWeight, sample.biome.name
                )
            )
            assertTrue("Sandbar ${sb.id} not on solid land (mask=$mask)", mask > 0.20f)
            assertTrue("Sandbar ${sb.id} center submerged (waterDepth=${sample.waterDepth})", sample.waterDepth <= 0.14f)
            assertTrue("Sandbar ${sb.id} height below safe level (${sample.height})", sample.height >= 0.85f)
            assertTrue("Sandbar ${sb.id} biome should be SANDY_BEACH, got ${sample.biome}", sample.biome == WorldBiome.SANDY_BEACH)
            assertTrue("Sandbar ${sb.id} sandSnowWeight too low (${sample.sandSnowWeight})", sample.sandSnowWeight >= 0.85f)
            assertTrue("Tree exclusion must cover sandbar ${sb.id}", WorldGeography.isInsideSpecializedTerrainZone(sb.x, sb.z))

            // 4. Clean pairwise separation (no overlapping sandbars)
            for (j in i + 1 until sandbars.size) {
                val other = sandbars[j]
                val dist = kotlin.math.hypot(sb.x - other.x, sb.z - other.z)
                val minSep = (sb.boundR + other.boundR) * 0.78f
                assertTrue("Sandbars ${sb.id} and ${other.id} overlap (dist=$dist < $minSep)", dist >= minSep)
            }
        }
    }

    private fun isPointInsidePolygon(px: Float, pz: Float, nodes: List<WorldGeography.CitadelWallNode>): Boolean {
        var inside = false
        var j = nodes.size - 1
        for (i in nodes.indices) {
            val xi = nodes[i].x; val zi = nodes[i].z
            val xj = nodes[j].x; val zj = nodes[j].z
            val intersect = ((zi > pz) != (zj > pz)) &&
                (px < (xj - xi) * (pz - zi) / ((zj - zi).let { if (abs(it) < 1e-6f) 1e-6f else it }) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }

    @Test
    fun verifyCitadelFortressWallConditions() {
        val plan = WorldGeography.citadelWallPlan
        val allNodes = plan.allNodes
        val drySpans = plan.drySpans
        val dryNodes = drySpans.flatMap { it.nodes }
        val waterNodes = allNodes.filter { it.isWater }
        val mudNodes = dryNodes.filter { it.isMudflat }
        val forestNodes = dryNodes.filter { it.isForest }
        val gateNodes = dryNodes.filter { it.isGate }

        println("=== AURELIA CITADEL FORTRESS WALL AUDIT ===")
        println(
            "Total loop nodes=${allNodes.size} | drySpans=${drySpans.size} | dryNodes=${dryNodes.size} | " +
                "waterGapNodes=${waterNodes.size} | mudflatNodes=${mudNodes.size} | forestNodes=${forestNodes.size} | gatehouses=${gateNodes.size}"
        )
        for ((si, span) in drySpans.withIndex()) {
            val f = span.nodes.first(); val l = span.nodes.last()
            println(
                String.format(
                    "  Span #%d: %d nodes | start=(%.0f, %.0f) water=%s -> end=(%.0f, %.0f) water=%s",
                    si, span.nodes.size, f.x, f.z, span.startsAtWater, l.x, l.z, span.endsAtWater
                )
            )
        }
        for (g in gateNodes) {
            println(String.format("  Gatehouse: %s at (%.0f, %.0f) out=(%.2f, %.2f)", g.gateNameKo, g.x, g.z, g.outX, g.outZ))
            val nLen = kotlin.math.hypot(g.outX, g.outZ)
            assertTrue("Gate '${g.gateNameKo}' outward normal must be unit length, got $nLen", abs(nLen - 1f) < 0.02f)
            assertTrue("Gate '${g.gateNameKo}' outward normal must point outside fortress!", g.outX * g.x + g.outZ * g.z > 0f)
        }
        val expectedGates = listOf("왕관 서부 성문", "왕관 북부 성문", "왕관 동부 성문", "왕관 남동 성문", "왕관 남부 성문")
        for (name in expectedGates) {
            assertTrue("Missing expected gatehouse '$name'", plan.gateByName(name) != null)
        }
        for (i in gateNodes.indices) {
            for (j in i + 1 until gateNodes.size) {
                val sep = kotlin.math.hypot(gateNodes[i].x - gateNodes[j].x, gateNodes[i].z - gateNodes[j].z)
                assertTrue("Gatehouses '${gateNodes[i].gateNameKo}' and '${gateNodes[j].gateNameKo}' too close: $sep", sep >= 55f)
            }
        }

        assertTrue("Expected rich wall polygon (>= 150 nodes), got ${allNodes.size}", allNodes.size >= 150)
        assertTrue("Expected at least 1 dry span", drySpans.isNotEmpty())
        assertTrue("Expected 5 gatehouses", gateNodes.size == 5)

        // 0. Enclosure check: locked village, 4 suburbs, and all 25 surrounding buildings lie STRICTLY inside the wall & unclipped!
        val enclosedTargets = listOf(
            "Locked Village Center" to (0f to 0f),
            "Locked Village NW" to (-70f to -60f),
            "Locked Village SE" to (70f to 60f),
            "West Suburb" to (-152f to 16f),
            "East Suburb" to (158f to 8f),
            "North Suburb" to (16f to -142f),
            "South Suburb" to (32f to 138f),
            "Town Hall" to (WorldGeography.TOWN_HALL_X to WorldGeography.TOWN_HALL_Z),
            "Barracks" to (WorldGeography.BARRACKS_X to WorldGeography.BARRACKS_Z),
            "Archery" to (WorldGeography.ARCHERY_BARRACKS_X to WorldGeography.ARCHERY_BARRACKS_Z),
            "Spear" to (WorldGeography.SPEAR_BARRACKS_X to WorldGeography.SPEAR_BARRACKS_Z),
            "Cavalry" to (WorldGeography.CAVALRY_BARRACKS_X to WorldGeography.CAVALRY_BARRACKS_Z),
            "Siege" to (WorldGeography.SIEGE_WORKSHOP_X to WorldGeography.SIEGE_WORKSHOP_Z),
            "Rally Point" to (WorldGeography.RALLY_POINT_X to WorldGeography.RALLY_POINT_Z),
            "Cattle Ranch" to (WorldGeography.CATTLE_RANCH_X to WorldGeography.CATTLE_RANCH_Z),
            "Pig Farm" to (WorldGeography.PIG_FARM_X to WorldGeography.PIG_FARM_Z),
            "Poultry Farm" to (WorldGeography.POULTRY_FARM_X to WorldGeography.POULTRY_FARM_Z),
            "Horse Stable" to (WorldGeography.HORSE_STABLE_X to WorldGeography.HORSE_STABLE_Z),
            "Marketplace" to (WorldGeography.MARKETPLACE_X to WorldGeography.MARKETPLACE_Z),
            "Smelter" to (WorldGeography.SMELTER_X to WorldGeography.SMELTER_Z),
            "Orchard" to (WorldGeography.ORCHARD_X to WorldGeography.ORCHARD_Z),
            "Sawmill" to (WorldGeography.SAWMILL_X to WorldGeography.SAWMILL_Z),
            "Clinic" to (WorldGeography.CLINIC_X to WorldGeography.CLINIC_Z),
            "Small Warehouse" to (WorldGeography.SMALL_WAREHOUSE_X to WorldGeography.SMALL_WAREHOUSE_Z),
            "Medium Warehouse" to (WorldGeography.MEDIUM_WAREHOUSE_X to WorldGeography.MEDIUM_WAREHOUSE_Z),
            "Large Warehouse" to (WorldGeography.LARGE_WAREHOUSE_X to WorldGeography.LARGE_WAREHOUSE_Z),
            "Pottery" to (WorldGeography.POTTERY_X to WorldGeography.POTTERY_Z),
            "Glassworks" to (WorldGeography.GLASSWORKS_X to WorldGeography.GLASSWORKS_Z),
            "Carriage Workshop" to (WorldGeography.CARRIAGE_WORKSHOP_X to WorldGeography.CARRIAGE_WORKSHOP_Z),
            "Mushroom Farm" to (WorldGeography.MUSHROOM_FARM_X to WorldGeography.MUSHROOM_FARM_Z),
            "Silkworm Farm" to (WorldGeography.SILKWORM_FARM_X to WorldGeography.SILKWORM_FARM_Z),
            "Weaving Mill" to (WorldGeography.WEAVING_MILL_X to WorldGeography.WEAVING_MILL_Z),
            "Garment Workshop" to (WorldGeography.GARMENT_WORKSHOP_X to WorldGeography.GARMENT_WORKSHOP_Z),
            "Vineyard" to (WorldGeography.VINEYARD_X to WorldGeography.VINEYARD_Z),
            "Winery" to (WorldGeography.WINERY_X to WorldGeography.WINERY_Z)
        )
        for ((label, pt) in enclosedTargets) {
            val inside = isPointInsidePolygon(pt.first, pt.second, allNodes)
            val clipped = WorldGeography.isNearCitadelWall(pt.first, pt.second, 6.0f)
            assertTrue("Building '$label' at (${pt.first}, ${pt.second}) must be INSIDE the fortress wall!", inside)
            assertTrue("Building '$label' at (${pt.first}, ${pt.second}) must NOT be clipped by the fortress wall!", !clipped)
        }

        // Condition 1 (Mudflats): Wall builds directly ON TOP OF mudflats
        assertTrue("Condition 1 failed: expected >= 6 wall nodes built directly on mudflats, got ${mudNodes.size}", mudNodes.size >= 6)

        // Condition 2 (Forest): Wall cuts through forest AND clears trees along its path
        assertTrue("Condition 2 failed: expected >= 6 wall nodes crossing forest, got ${forestNodes.size}", forestNodes.size >= 6)
        for (fn in forestNodes) {
            assertTrue("Condition 2 failed: isNearCitadelWall must be true at forest node (${fn.x}, ${fn.z})", WorldGeography.isNearCitadelWall(fn.x, fn.z, 11.5f))
            assertTrue("Condition 2 failed: tree exclusion must cover forest wall node (${fn.x}, ${fn.z})", WorldGeography.isInsideSpecializedTerrainZone(fn.x, fn.z))
        }

        // Condition 3 (Water): Never build masonry over water; stop on dry shore & resume on opposite bank!
        assertTrue("Condition 3 failed: expected wall loop to encounter Emerald Lake water gap (>= 4 water nodes), got ${waterNodes.size}", waterNodes.size >= 4)
        assertTrue("Condition 3 failed: expected dry span shore abutments at water edge", drySpans.any { it.startsAtWater || it.endsAtWater })
        for (dn in dryNodes) {
            val s = WorldGeography.sampleTerrain(dn.x, dn.z)
            val lakeD = WorldGeography.emeraldLakeNormDist(dn.x, dn.z)
            assertTrue("Condition 3 failed: dry wall node (${dn.x}, ${dn.z}) sits in water (waterDepth=${s.waterDepth})", s.waterDepth <= 0.04f)
            assertTrue("Condition 3 failed: dry wall node (${dn.x}, ${dn.z}) enters Emerald Lake (normDist=$lakeD)", lakeD >= 1.10f)
        }

        // Condition 4 (Iron Mine & Stone Quarry): Strictly detour around both with generous clearance!
        var minMineDist = Float.POSITIVE_INFINITY
        var minQuarryDist = Float.POSITIVE_INFINITY
        for (n in allNodes) {
            val dMine = kotlin.math.hypot(n.x - WorldGeography.IRON_MINE_X, n.z - WorldGeography.IRON_MINE_Z)
            val dQuarry = kotlin.math.hypot(n.x - WorldGeography.QUARRY_X, n.z - WorldGeography.QUARRY_Z)
            if (dMine < minMineDist) minMineDist = dMine
            if (dQuarry < minQuarryDist) minQuarryDist = dQuarry
            assertTrue(
                "Condition 4 failed: wall node (${n.x}, ${n.z}) intrudes on Iron Mine (dist=$dMine < ${WorldGeography.IRON_MINE_R + 14f})",
                dMine >= WorldGeography.IRON_MINE_R + 14f
            )
            assertTrue(
                "Condition 4 failed: wall node (${n.x}, ${n.z}) intrudes on Stone Quarry (dist=$dQuarry < ${WorldGeography.QUARRY_R + 16f})",
                dQuarry >= WorldGeography.QUARRY_R + 16f
            )
        }
        println(
            String.format(
                "Condition 4 clearances: minIronMineDist=%.1fu (limit=%.1fu) | minQuarryDist=%.1fu (limit=%.1fu)",
                minMineDist, WorldGeography.IRON_MINE_R + 14f, minQuarryDist, WorldGeography.QUARRY_R + 16f
            )
        )

        // 5. Verify 3D procedural geometry builds cleanly with finite vertices & valid indices
        val wallMesh = WorldFortressWallBuilder.buildCitadelWall()
        assertTrue("Expected non-empty fortress wall matChunks", wallMesh.matChunks.isNotEmpty())
        assertTrue("Expected non-empty fortress wall shadows", wallMesh.shadowVerts.isNotEmpty())
        var totalTris = 0
        for (chunk in wallMesh.matChunks) {
            assertTrue("Chunk has empty vertices", chunk.verts.isNotEmpty())
            assertTrue("Chunk has empty indices", chunk.indices.isNotEmpty())
            assertTrue("Chunk vertex stride mismatch", chunk.verts.size % 11 == 0)
            val vertCount = chunk.verts.size / 11
            for (v in chunk.verts) {
                assertTrue("Non-finite vertex coordinate in fortress wall mesh", v.isFinite())
            }
            for (rawIdx in chunk.indices) {
                val idx = rawIdx.toInt() and 0xFFFF
                assertTrue("Out-of-bounds index $idx (vertCount=$vertCount)", idx in 0 until vertCount)
            }
            totalTris += chunk.indices.size / 3
        }
        println("Fortress Wall 3D Mesh OK: ${wallMesh.matChunks.size} material chunks, $totalTris triangles, ${wallMesh.shadowVerts.size / 5} shadow verts")
        assertTrue("Expected substantial 3D fortress wall geometry (>= 10,000 tris), got $totalTris", totalTris >= 10000)

        // 6. Verify Carriage Workshop 3D procedural geometry, quenching water pit & tree exclusion
        assertTrue(
            "Carriage Workshop center must be excluded from random trees",
            WorldGeography.isInsideSpecializedTerrainZone(WorldGeography.CARRIAGE_WORKSHOP_X, WorldGeography.CARRIAGE_WORKSHOP_Z)
        )
        val cwMesh = WorldCarriageWorkshopBuilder.buildCarriageWorkshop()
        assertTrue("Expected non-empty Carriage Workshop matChunks", cwMesh.matChunks.isNotEmpty())
        assertTrue("Expected non-empty Carriage Workshop shadows", cwMesh.shadowVerts.isNotEmpty())
        assertTrue("Expected non-empty Carriage Workshop tire-quenching water pit", cwMesh.waterVerts.isNotEmpty())
        var cwTris = 0
        for (chunk in cwMesh.matChunks) {
            assertTrue("CW chunk vertex stride mismatch", chunk.verts.size % 11 == 0)
            val vertCount = chunk.verts.size / 11
            for (v in chunk.verts) assertTrue("Non-finite vertex in Carriage Workshop mesh", v.isFinite())
            for (rawIdx in chunk.indices) {
                val idx = rawIdx.toInt() and 0xFFFF
                assertTrue("Out-of-bounds index $idx in Carriage Workshop mesh", idx in 0 until vertCount)
            }
            cwTris += chunk.indices.size / 3
        }
        println("Carriage Workshop 3D Mesh OK: ${cwMesh.matChunks.size} material chunks, $cwTris triangles, ${cwMesh.waterVerts.size / 5} water verts")
        assertTrue("Expected ultra-detailed Carriage Workshop geometry (>= 4,000 tris), got $cwTris", cwTris >= 4000)
    }

    @Test
    fun supercontinentAreaAndFeaturesAudit() {
        val prevMode = WorldGeography.currentMapMode
        try {
            // 1. Measure total land area of the 9 continents in NINE_CONTINENTS mode
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)
            val nineBoxes = listOf(
                floatArrayOf(-6600f, 6600f, -5400f, 5400f),
                floatArrayOf(WorldGeography.TIER4_MIN_X, WorldGeography.TIER4_MAX_X, WorldGeography.TIER4_MIN_Z, WorldGeography.TIER4_MAX_Z),
                floatArrayOf(WorldGeography.TIER5_MIN_X, WorldGeography.TIER5_MAX_X, WorldGeography.TIER5_MIN_Z, WorldGeography.TIER5_MAX_Z),
                floatArrayOf(WorldGeography.TIER6_MIN_X, WorldGeography.TIER6_MAX_X, WorldGeography.TIER6_MIN_Z, WorldGeography.TIER6_MAX_Z),
                floatArrayOf(WorldGeography.TIER7_MIN_X, WorldGeography.TIER7_MAX_X, WorldGeography.TIER7_MIN_Z, WorldGeography.TIER7_MAX_Z),
                floatArrayOf(WorldGeography.TIER8_MIN_X, WorldGeography.TIER8_MAX_X, WorldGeography.TIER8_MIN_Z, WorldGeography.TIER8_MAX_Z),
                floatArrayOf(WorldGeography.TIER9_MIN_X, WorldGeography.TIER9_MAX_X, WorldGeography.TIER9_MIN_Z, WorldGeography.TIER9_MAX_Z),
                floatArrayOf(WorldGeography.TIER10_MIN_X, WorldGeography.TIER10_MAX_X, WorldGeography.TIER10_MIN_Z, WorldGeography.TIER10_MAX_Z),
                floatArrayOf(WorldGeography.TIER11_MIN_X, WorldGeography.TIER11_MAX_X, WorldGeography.TIER11_MIN_Z, WorldGeography.TIER11_MAX_Z)
            )
            val step = 250f
            val cellArea = step * step
            var nineLandCells = 0L
            for (b in nineBoxes) {
                var z = b[2] + step * 0.5f
                while (z < b[3]) {
                    var x = b[0] + step * 0.5f
                    while (x < b[1]) {
                        if (WorldGeography.continentMask(x, z) > 0f) nineLandCells++
                        x += step
                    }
                    z += step
                }
            }
            val nineTotalAreaM = (nineLandCells * cellArea) / 1_000_000.0

            // 2. Switch to SUPERCONTINENT mode and measure full 228,000 x 176,400 world land area
            WorldGeography.setMapMode(WorldMapMode.SUPERCONTINENT)
            val superStep = 600f
            val superCellArea = superStep * superStep
            var superLandCells = 0L
            var forbiddenBiomeHits = 0
            var z = -WorldGeography.SUPER_HALF_D + superStep * 0.5f
            while (z < WorldGeography.SUPER_HALF_D) {
                var x = -WorldGeography.SUPER_HALF_W + superStep * 0.5f
                while (x < WorldGeography.SUPER_HALF_W) {
                    val m = WorldGeography.continentMask(x, z)
                    if (m > 0f) {
                        superLandCells++
                        // Sample biome every 2400u to ensure 100% locked-zone temperate palette
                        if (((x.toInt() / 600) and 3) == 0 && ((z.toInt() / 600) and 3) == 0) {
                            val bio = WorldGeography.sampleTerrain(x, z).biome
                            if (bio == WorldBiome.DESERT_DUNES ||
                                bio == WorldBiome.DESERT_OASIS ||
                                bio == WorldBiome.CANYON_MESA ||
                                bio == WorldBiome.TROPICAL_RAINFOREST ||
                                bio == WorldBiome.VOLCANO_CALDERA ||
                                bio == WorldBiome.ARCTIC_TUNDRA ||
                                bio == WorldBiome.GLACIER_ICE
                            ) {
                                forbiddenBiomeHits++
                            }
                        }
                    }
                    x += superStep
                }
                z += superStep
            }
            val superAreaM = (superLandCells * superCellArea) / 1_000_000.0
            val areaRatio = superAreaM / nineTotalAreaM

            val rivers = WorldGeography.expandedRivers
            val lakes = WorldGeography.expandedLakes
            val sandbars = WorldGeography.riverSandbarSites
            val mudflats = WorldGeography.mudflatSites
            val flowers = WorldGeography.flowerMeadowSites
            val zones = WorldGeography.allExpandedZones
            val reefs = WorldGeography.coralReefSites
            val salt = WorldGeography.saltPanSite
            val cane = WorldGeography.sugarcaneSite
            val sandQ = WorldGeography.sandQuarrySite
            val whale = WorldGeography.whaleSeaSite
            val islands = WorldGeography.uninhabitedIslands
            val wallPlan = WorldGeography.citadelWallPlan

            println("=== 10x SUPERCONTINENT AUDIT ===")
            println(String.format("9-Continent Combined Area = %.2f M sq u | 10x Supercontinent Area = %.2f M sq u | Ratio = %.3fx", nineTotalAreaM, superAreaM, areaRatio))
            println("Rivers=${rivers.size} | Lakes=${lakes.size} | Sandbars=${sandbars.size} | Mudflats=${mudflats.size} | Flowers=${flowers.size} | Zones=${zones.size} | Reefs=${reefs.size} | Islands=${islands.size}")
            println("Coastal sites: salt=(${salt.centerX.toInt()},${salt.centerZ.toInt()}) cane=(${cane.centerX.toInt()},${cane.centerZ.toInt()}) sandQ=(${sandQ.centerX.toInt()},${sandQ.centerZ.toInt()}) whale=(${whale[0].toInt()},${whale[1].toInt()})")
            println("Wall nodes=${wallPlan.allNodes.size} | Forbidden biome hits=$forbiddenBiomeHits")

            // ASCII Map of 10x Supercontinent
            val mapCols = 78
            val mapRows = 38
            val sb = StringBuilder()
            for (row in 0 until mapRows) {
                val wz = -WorldGeography.SUPER_HALF_D + (row + 0.5f) / mapRows * WorldGeography.SUPER_WORLD_DEPTH
                sb.append("|")
                for (col in 0 until mapCols) {
                    val wx = -WorldGeography.SUPER_HALF_W + (col + 0.5f) / mapCols * WorldGeography.SUPER_WORLD_WIDTH
                    val m = WorldGeography.continentMask(wx, wz)
                    sb.append(when {
                        m > 0.12f -> '#'
                        m > 0f -> '+'
                        else -> '.'
                    })
                }
                sb.append("|\n")
            }
            print(sb.toString())

            assertTrue("10x Supercontinent area ratio ($areaRatio) should be ~10x of 9 continents combined (9.2..10.8)", areaRatio in 9.2..10.8)
            assertTrue("Supercontinent must use locked-zone temperate graphics only (forbiddenBiomeHits=$forbiddenBiomeHits)", forbiddenBiomeHits == 0)
            assertTrue("Supercontinent must have ZERO detached uninhabited islands, got ${islands.size}", islands.isEmpty())
            assertTrue("Expected 16 rivers on Supercontinent, got ${rivers.size}", rivers.size == 16)
            assertTrue("Expected 20 lakes on Supercontinent, got ${lakes.size}", lakes.size == 20)
            assertTrue("Expected >= 35 riverside sandbars on Supercontinent, got ${sandbars.size}", sandbars.size >= 35)
            assertTrue("Expected >= 16 mudflats on Supercontinent, got ${mudflats.size}", mudflats.size >= 16)
            assertTrue("Expected >= 50 flower meadows on Supercontinent, got ${flowers.size}", flowers.size >= 50)
            assertTrue("Expected >= 135 forests/mines/quarries on Supercontinent, got ${zones.size}", zones.size >= 135)
            assertTrue("Expected >= 8 coral reef sites on Supercontinent, got ${reefs.size}", reefs.size >= 8)
            assertTrue("Expected coastal salt pan on 10x outer supercontinent shore (r > 28000), got (${salt.centerX}, ${salt.centerZ})", kotlin.math.hypot(salt.centerX, salt.centerZ) > 28000f)
            assertTrue("Expected coastal sugarcane on 10x outer supercontinent shore (r > 28000), got (${cane.centerX}, ${cane.centerZ})", kotlin.math.hypot(cane.centerX, cane.centerZ) > 28000f)
            assertTrue("Expected coastal sand quarry on 10x outer supercontinent shore (r > 28000), got (${sandQ.centerX}, ${sandQ.centerZ})", kotlin.math.hypot(sandQ.centerX, sandQ.centerZ) > 28000f)
            assertTrue("Expected fortress wall intact on Supercontinent", wallPlan.allNodes.size >= 150)

            // Verify locked central village heartland (r <= 720) matches NINE_CONTINENTS identically
            val superSamples = listOf(0f to 0f, 45f to -35f, -55f to 40f, 180f to 140f).map { (tx, tz) ->
                WorldGeography.sampleTerrain(tx, tz)
            }
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)
            val nineSamples = listOf(0f to 0f, 45f to -35f, -55f to 40f, 180f to 140f).map { (tx, tz) ->
                WorldGeography.sampleTerrain(tx, tz)
            }
            for (idx in superSamples.indices) {
                val s = superSamples[idx]
                val n = nineSamples[idx]
                assertTrue("Locked zone sample #$idx height mismatch: super=${s.height} vs nine=${n.height}", abs(s.height - n.height) < 0.001f)
                assertTrue("Locked zone sample #$idx biome mismatch: super=${s.biome} vs nine=${n.biome}", s.biome == n.biome)
                assertTrue("Locked zone sample #$idx waterDepth mismatch: super=${s.waterDepth} vs nine=${n.waterDepth}", abs(s.waterDepth - n.waterDepth) < 0.001f)
            }
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun verifyCitadelGatesSwingAnimationAndSpearGuards() {
        val meshes = CitadelGateSystem.buildGateDoorMeshes()
        assertTrue("Gate door wood mesh must be non-empty", meshes.woodVerts.isNotEmpty())
        assertTrue("Gate door wood mesh stride must be 11 floats", meshes.woodVerts.size % 11 == 0)
        assertTrue("Gate door metal hardware mesh must be non-empty", meshes.metalVerts.isNotEmpty())
        assertTrue("Gate door metal hardware mesh stride must be 11 floats", meshes.metalVerts.size % 11 == 0)
        assertTrue("All wood vertices must be finite", meshes.woodVerts.all { it.isFinite() })
        assertTrue("All metal vertices must be finite", meshes.metalVerts.all { it.isFinite() })

        val sys = CitadelGateSystem()
        sys.init()
        assertTrue("Expected 5 royal citadel gates, got ${sys.gates.size}", sys.gates.size == 5)

        val rotPair = FloatArray(2)
        for (gate in sys.gates) {
            assertTrue("Each gate must have 2 spear guards, got ${gate.guards.size}", gate.guards.size == 2)
            val leftGuard = gate.guards[0]
            val rightGuard = gate.guards[1]
            val lOut = (leftGuard.x - gate.cx) * gate.outX + (leftGuard.z - gate.cz) * gate.outZ
            val rOut = (rightGuard.x - gate.cx) * gate.outX + (rightGuard.z - gate.cz) * gate.outZ
            val lSide = (leftGuard.x - gate.cx) * gate.tanX + (leftGuard.z - gate.cz) * gate.tanZ
            val rSide = (rightGuard.x - gate.cx) * gate.tanX + (rightGuard.z - gate.cz) * gate.tanZ
            assertTrue("Left spear guard at ${gate.nameKo} must stand outside gate (out=$lOut)", lOut > 6.5f)
            assertTrue("Right spear guard at ${gate.nameKo} must stand outside gate (out=$rOut)", rOut > 6.5f)
            assertTrue("Spear guards at ${gate.nameKo} must flank opposite sides (lSide=$lSide, rSide=$rSide)", lSide < -3.5f && rSide > 3.5f)

            // Verify unit-length door leaf rotations
            gate.leftLeafRot(rotPair)
            val lNorm = kotlin.math.hypot(rotPair[0], rotPair[1])
            assertTrue("Left door leaf rotation must be unit length, got $lNorm", abs(lNorm - 1f) < 0.001f)
            gate.rightLeafRot(rotPair)
            val rNorm = kotlin.math.hypot(rotPair[0], rotPair[1])
            assertTrue("Right door leaf rotation must be unit length, got $rNorm", abs(rNorm - 1f) < 0.001f)
        }

        // Simulate 45 seconds (at 30 FPS) and verify every gate opens wide (>0.95) for traffic AND closes (<0.05) afterward!
        val minOpen = FloatArray(sys.gates.size) { 1f }
        val maxOpen = FloatArray(sys.gates.size) { 0f }
        val maxSalute = FloatArray(sys.gates.size) { 0f }
        val closedAfterOpen = BooleanArray(sys.gates.size) { false }
        val seenOpen = BooleanArray(sys.gates.size) { false }

        for (frame in 0 until 1350) {
            sys.step(1f / 30f, null, null)
            for ((idx, gate) in sys.gates.withIndex()) {
                if (gate.openFrac < minOpen[idx]) minOpen[idx] = gate.openFrac
                if (gate.openFrac > maxOpen[idx]) maxOpen[idx] = gate.openFrac
                if (gate.openFrac > 0.95f) seenOpen[idx] = true
                if (seenOpen[idx] && gate.openFrac < 0.05f) closedAfterOpen[idx] = true
                for (g in gate.guards) {
                    if (g.saluteBlend > maxSalute[idx]) maxSalute[idx] = g.saluteBlend
                }
            }
        }
        for ((idx, gate) in sys.gates.withIndex()) {
            assertTrue("Gate ${gate.nameKo} never swung wide open (maxOpen=${maxOpen[idx]})", maxOpen[idx] > 0.95f)
            assertTrue("Gate ${gate.nameKo} never closed cleanly after traffic passed (minOpen=${minOpen[idx]}, closedAfterOpen=${closedAfterOpen[idx]})", closedAfterOpen[idx])
            assertTrue("Spear guards at ${gate.nameKo} never raised salute when gate opened (maxSalute=${maxSalute[idx]})", maxSalute[idx] > 0.85f)
        }
    }

    @Test
    fun auditUltraPrecisionRallyPointMeshAndMaterials() {
        val data = WorldRallyPointBuilder.buildRallyPoint()
        assertTrue("Rally point must produce multiple PBR material chunks", data.matChunks.size >= 10)
        assertTrue("Rally point must produce ground shadow geometry", data.shadowVerts.size >= 300)
        assertTrue("Rally point watering trough must produce animated water mesh", data.waterVerts.size == 30)

        val usedCustomMats = HashSet<CustomWorldMat>()
        var totalVerts = 0
        var totalTris = 0
        for (chunk in data.matChunks) {
            usedCustomMats.add(chunk.customMat)
            val vCount = chunk.verts.size / 11
            assertTrue("Chunk vertex array must be multiple of 11 floats", chunk.verts.size % 11 == 0)
            assertTrue("Chunk vertex count must fit in 16-bit signed Short", vCount in 3..32767)
            assertTrue("Chunk index count must be multiple of 3", chunk.indices.size % 3 == 0 && chunk.indices.isNotEmpty())
            for (f in chunk.verts) {
                assertTrue("All Rally Point vertex floats must be finite", f.isFinite())
            }
            for (idx in chunk.indices) {
                val i = idx.toInt()
                assertTrue("Triangle index $i out of bounds 0..${vCount - 1}", i in 0 until vCount)
            }
            totalVerts += vCount
            totalTris += chunk.indices.size / 3
        }
        assertTrue("Ultra-precision Rally Point should have rich high-poly geometry (verts=$totalVerts)", totalVerts > 15000)
        assertTrue("Ultra-precision Rally Point should have rich triangle density (tris=$totalTris)", totalTris > 10000)
        for (req in arrayOf(
            CustomWorldMat.FORTRESS_ASHLAR,
            CustomWorldMat.FORTRESS_PLINTH,
            CustomWorldMat.PALACE_LIMESTONE,
            CustomWorldMat.PALACE_GOLD,
            CustomWorldMat.PALACE_MANSARD,
            CustomWorldMat.MARKET_COBBLESTONE,
            CustomWorldMat.MARKET_AWNING,
            CustomWorldMat.SMELTER_IRON,
            CustomWorldMat.SMELTER_MOLTEN
        )) {
            assertTrue("Rally Point must utilize photorealistic PBR material $req", usedCustomMats.contains(req))
        }
    }

    @Test
    fun auditCargoWagonMeshesAndTraffic() {
        val meshes = CarriageMeshBuilder.buildAll()
        val cargoParts = listOf(
            "cargoWoodMesh" to meshes.cargoWoodMesh,
            "cargoLoadMesh" to meshes.cargoLoadMesh,
            "cargoTrimMesh" to meshes.cargoTrimMesh
        )
        for ((name, arr) in cargoParts) {
            assertTrue("$name must be non-empty", arr.isNotEmpty())
            assertTrue("$name must be multiple of 11 floats", arr.size % 11 == 0)
            val verts = arr.size / 11
            assertTrue("$name must be made of triangles (verts=$verts)", verts % 3 == 0)
            for (f in arr) {
                assertTrue("$name float must be finite", f.isFinite())
            }
        }
        assertTrue(
            "Cargo wagon wood mesh should be rich & detailed (verts=${meshes.cargoWoodMesh.size / 11})",
            meshes.cargoWoodMesh.size / 11 >= 600
        )
        assertTrue(
            "Cargo wagon load mesh should include sacks/bales/tarp (verts=${meshes.cargoLoadMesh.size / 11})",
            meshes.cargoLoadMesh.size / 11 >= 240
        )

        val gateSys = CitadelGateSystem()
        gateSys.init()
        val gateTypes = gateSys.gates.map { it.carriage.type }.toSet()
        assertTrue("Citadel gates should include CARGO_WAGON traffic: $gateTypes", gateTypes.contains(CarriageType.CARGO_WAGON))
        assertTrue("Citadel gates should preserve STAGECOACH traffic: $gateTypes", gateTypes.contains(CarriageType.STAGECOACH))
        assertTrue("Citadel gates should preserve COVERED_WAGON traffic: $gateTypes", gateTypes.contains(CarriageType.COVERED_WAGON))
    }

    @Test
    fun auditAllBuildingsRoadConnectivity() {
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)
            val data = WorldSettlementBuilder.buildSettlements()
            val roadChunks = data.matChunks.filter { it.customMat == CustomWorldMat.DIRT_ROAD }
            assertTrue("Expected substantial dirt road chunks, got ${roadChunks.size}", roadChunks.size >= 12)

            // Validate every dirt road vertex is finite and every index is in-bounds
            for (rc in roadChunks) {
                assertTrue("Road chunk verts stride must be 11", rc.verts.size % 11 == 0)
                val vc = rc.verts.size / 11
                for (f in rc.verts) assertTrue("Non-finite road vertex float", f.isFinite())
                for (raw in rc.indices) {
                    val idx = raw.toInt() and 0xFFFF
                    assertTrue("Road index out of bounds $idx / $vc", idx in 0 until vc)
                }
            }

            fun minDistToRenderedRoad(tx: Float, tz: Float): Float {
                var bestSq = Float.POSITIVE_INFINITY
                for (rc in roadChunks) {
                    val dxC = rc.cx - tx
                    val dzC = rc.cz - tz
                    val boundR = rc.radius + 12f
                    if (dxC * dxC + dzC * dzC > boundR * boundR && bestSq < Float.POSITIVE_INFINITY) continue
                    val v = rc.verts
                    var i = 0
                    while (i < v.size) {
                        val fade = v[i + 8]
                        if (fade > 0.05f) {
                            val dx = v[i] - tx
                            val dz = v[i + 2] - tz
                            val d2 = dx * dx + dz * dz
                            if (d2 < bestSq) bestSq = d2
                        }
                        i += 11
                    }
                }
                return kotlin.math.sqrt(bestSq)
            }

            val ls = WorldGeography.OUTER_LANDMARK_SCALE
            val sp = WorldGeography.saltPanSite
            val sc = WorldGeography.sugarcaneSite
            val sq = WorldGeography.sandQuarrySite
            val tp = WorldGeography.tradingPostSite
            val hb = WorldGeography.harborSite
            val sy = WorldGeography.shipyardSite

            val requiredRoadTargets = listOf(
                // All 8 Village Exits (4 original + 4 newly bridged farm/Town Hall exits)
                "Village West Exit" to (-57.94f to 11.0f),
                "Village East Exit" to (52.94f to 11.0f),
                "Village North Exit" to (6.0f to -43.94f),
                "Village South Exit" to (21.0f to 54.94f),
                "Village NW Poultry Exit" to (-24.0f to -43.94f),
                "Village NE Town Hall Exit" to (37.0f to -43.94f),
                "Village SW Pig Farm Exit" to (-24.0f to 48.94f),
                "Village SE Cattle Ranch Exit" to (52.94f to 41.0f),
                // West & NW Cluster
                "Spearman Barracks South Gate" to (WorldGeography.SPEAR_BARRACKS_X to WorldGeography.SPEAR_BARRACKS_Z + 16.4f * ls),
                "Archery Barracks North Gate" to (WorldGeography.ARCHERY_BARRACKS_X to WorldGeography.ARCHERY_BARRACKS_Z - 16.4f * ls),
                "Siege Workshop South Gate" to (WorldGeography.SIEGE_WORKSHOP_X to WorldGeography.SIEGE_WORKSHOP_Z + 17.6f * ls),
                "Rally Point North Gate" to (WorldGeography.RALLY_POINT_X to WorldGeography.RALLY_POINT_Z - 19.2f * ls),
                "Smelter South Gate" to (WorldGeography.SMELTER_X to WorldGeography.SMELTER_Z + 16.8f * ls),
                "Smelter East Gate (actual lz=+1*ls)" to (WorldGeography.SMELTER_X + 20.4f * ls to WorldGeography.SMELTER_Z + 1.0f * ls),
                "Sawmill East Gate" to (WorldGeography.SAWMILL_X + 20.4f * ls to WorldGeography.SAWMILL_Z),
                "Sawmill South Gate" to (WorldGeography.SAWMILL_X to WorldGeography.SAWMILL_Z + 16.5f * ls),
                "Mushroom Farm West Gate" to (WorldGeography.MUSHROOM_FARM_X - 20.0f * ls to WorldGeography.MUSHROOM_FARM_Z),
                "Mushroom Farm South Gate" to (WorldGeography.MUSHROOM_FARM_X to WorldGeography.MUSHROOM_FARM_Z + 16.0f * ls),
                // Previously Unconnected Farms & Town Hall
                "Poultry Farm South Gate" to (WorldGeography.POULTRY_FARM_X - 4.8f * ls to WorldGeography.POULTRY_FARM_Z + 12.6f * ls),
                "Pig Farm North Gate" to (WorldGeography.PIG_FARM_X to WorldGeography.PIG_FARM_Z - 13.5f * ls),
                "Cattle Ranch West Gate" to (WorldGeography.CATTLE_RANCH_X - 18.0f * ls to WorldGeography.CATTLE_RANCH_Z - 1.6f * ls),
                "Town Hall West Plaza Rim" to (19.0f to -85.0f),
                "Town Hall South Grand Entry" to (WorldGeography.TOWN_HALL_X to -69.2f),
                // East & NE Cluster
                "Sword Barracks South Gate" to (WorldGeography.BARRACKS_X to WorldGeography.BARRACKS_Z + 16.4f * ls),
                "Cavalry Barracks South Gate" to (WorldGeography.CAVALRY_BARRACKS_X to WorldGeography.CAVALRY_BARRACKS_Z + 17.6f * ls),
                "Clinic South Gate" to (WorldGeography.CLINIC_X to WorldGeography.CLINIC_Z + 16.6f * ls),
                "Clinic West Emergency Gate (actual lz=+4.1*ls)" to (WorldGeography.CLINIC_X - 18.8f * ls to WorldGeography.CLINIC_Z + 4.1f * ls),
                "Pottery West Gate" to (WorldGeography.POTTERY_X - 20.0f * ls to WorldGeography.POTTERY_Z),
                "Pottery South Gate" to (WorldGeography.POTTERY_X to WorldGeography.POTTERY_Z + 16.0f * ls),
                "Pottery East Gate (newly opened)" to (WorldGeography.POTTERY_X + 20.0f * ls to WorldGeography.POTTERY_Z),
                "Glassworks West Gate" to (WorldGeography.GLASSWORKS_X - 20.6f * ls to WorldGeography.GLASSWORKS_Z),
                "Glassworks North Gate" to (WorldGeography.GLASSWORKS_X to WorldGeography.GLASSWORKS_Z - 16.6f * ls),
                "Glassworks South Gate" to (WorldGeography.GLASSWORKS_X to WorldGeography.GLASSWORKS_Z + 16.6f * ls),
                "Silkworm Farm West Gate" to (WorldGeography.SILKWORM_FARM_X - 20.6f * ls to WorldGeography.SILKWORM_FARM_Z),
                "Silkworm Farm South Gate" to (WorldGeography.SILKWORM_FARM_X to WorldGeography.SILKWORM_FARM_Z + 16.6f * ls),
                "Weaving Mill East Gate" to (WorldGeography.WEAVING_MILL_X + 20.6f * ls to WorldGeography.WEAVING_MILL_Z),
                "Weaving Mill West Gate" to (WorldGeography.WEAVING_MILL_X - 20.6f * ls to WorldGeography.WEAVING_MILL_Z),
                "Weaving Mill South Gate" to (WorldGeography.WEAVING_MILL_X to WorldGeography.WEAVING_MILL_Z + 16.8f * ls),
                "Garment Workshop East Gate" to (WorldGeography.GARMENT_WORKSHOP_X + 20.2f * ls to WorldGeography.GARMENT_WORKSHOP_Z),
                "Garment Workshop West Gate" to (WorldGeography.GARMENT_WORKSHOP_X - 20.2f * ls to WorldGeography.GARMENT_WORKSHOP_Z),
                "Garment Workshop South Gate" to (WorldGeography.GARMENT_WORKSHOP_X to WorldGeography.GARMENT_WORKSHOP_Z + 16.0f * ls),
                // South, SE Logistics & SW Agricultural Cluster
                "Horse Stable West Arch" to (WorldGeography.HORSE_STABLE_X - 18.0f * ls to WorldGeography.HORSE_STABLE_Z + 0.7f * ls),
                "Marketplace North Gate" to (WorldGeography.MARKETPLACE_X to WorldGeography.MARKETPLACE_Z - 17.0f * ls),
                "Marketplace West Gate" to (WorldGeography.MARKETPLACE_X - 20.6f * ls to WorldGeography.MARKETPLACE_Z),
                "Marketplace East Gate (newly opened)" to (WorldGeography.MARKETPLACE_X + 20.6f * ls to WorldGeography.MARKETPLACE_Z),
                "Marketplace South Promenade" to (WorldGeography.MARKETPLACE_X to WorldGeography.MARKETPLACE_Z + 16.4f * ls),
                "Small Warehouse West Gate" to (WorldGeography.SMALL_WAREHOUSE_X - 13.4f * ls to WorldGeography.SMALL_WAREHOUSE_Z),
                "Small Warehouse South Gate" to (WorldGeography.SMALL_WAREHOUSE_X to WorldGeography.SMALL_WAREHOUSE_Z + 11.4f * ls),
                "Medium Warehouse North Gate" to (WorldGeography.MEDIUM_WAREHOUSE_X to WorldGeography.MEDIUM_WAREHOUSE_Z - 14.8f * ls),
                "Medium Warehouse West Gate (actual lz=+4.5*ls)" to (WorldGeography.MEDIUM_WAREHOUSE_X - 16.4f * ls to WorldGeography.MEDIUM_WAREHOUSE_Z + 4.5f * ls),
                "Large Warehouse West Gate" to (WorldGeography.LARGE_WAREHOUSE_X - 23.6f * ls to WorldGeography.LARGE_WAREHOUSE_Z),
                "Large Warehouse North Gate" to (WorldGeography.LARGE_WAREHOUSE_X to WorldGeography.LARGE_WAREHOUSE_Z - 19.6f * ls),
                "Carriage Workshop West Gate" to (WorldGeography.CARRIAGE_WORKSHOP_X - 20.6f * ls to WorldGeography.CARRIAGE_WORKSHOP_Z),
                "Carriage Workshop South Gate" to (WorldGeography.CARRIAGE_WORKSHOP_X to WorldGeography.CARRIAGE_WORKSHOP_Z + 16.6f * ls),
                "Orchard East Gate" to (WorldGeography.ORCHARD_X + 21.5f * ls to WorldGeography.ORCHARD_Z),
                "Orchard West Gate" to (WorldGeography.ORCHARD_X - 21.0f * ls to WorldGeography.ORCHARD_Z),
                "Vineyard North Gate" to (WorldGeography.VINEYARD_X to WorldGeography.VINEYARD_Z - 16.8f * ls),
                "Vineyard South Gate" to (WorldGeography.VINEYARD_X to WorldGeography.VINEYARD_Z + 16.8f * ls),
                "Winery North Gate" to (WorldGeography.WINERY_X to WorldGeography.WINERY_Z - 16.8f * ls),
                "Winery East Gate" to (WorldGeography.WINERY_X + 20.5f * ls to WorldGeography.WINERY_Z),
                // Suburb & Regional Town Plaza Edges + Waterfront & Coastal Estates
                "North Suburb East Plaza Edge" to (19.6f to -142.0f),
                "West Suburb North Plaza Edge" to (-152.0f to 12.6f),
                "West Suburb South Plaza Edge" to (-152.0f to 19.5f),
                "East Suburb North Plaza Edge" to (158.0f to 3.8f),
                "East Regional Town West Plaza" to (762.5f to 340.0f),
                "East Regional Town East Plaza" to (797.5f to 340.0f),
                "East Regional Town South Plaza" to (780.0f to 355.5f),
                "West Regional Town East Plaza" to (-1103.5f to -280.0f),
                "South Regional Town East Plaza" to (-624.0f to 560.0f),
                "Trading Post Land Gate" to (tp.landGateX to tp.landGateZ),
                "Harbor Land Gate" to (hb.landGateX to hb.landGateZ),
                "Shipyard Land Gate" to (sy.landGateX to sy.landGateZ),
                "Sugarcane Inland Gate" to (sc.centerX - sc.toSeaX * 22f to sc.centerZ - sc.toSeaZ * 22f),
                "Salt Pan Inland Gate" to (sp.centerX - sp.toSeaX * 22f to sp.centerZ - sp.toSeaZ * 22f),
                "Sand Quarry Inland Gate" to (sq.centerX - sq.toSeaX * 22f to sq.centerZ - sq.toSeaZ * 22f)
            )

            for ((label, pt) in requiredRoadTargets) {
                val dist = minDistToRenderedRoad(pt.first, pt.second)
                assertTrue(
                    "Disconnected building/town gate '$label' at (${pt.first}, ${pt.second}): nearest rendered road is ${"%.2f".format(dist)}m away!",
                    dist <= 2.5f
                )
            }

            // Also verify all 5 Royal Citadel Fortress Gateways have centered road geometry running through them
            for (gate in WorldGeography.citadelWallPlan.allNodes.filter { it.isGate }) {
                val dist = minDistToRenderedRoad(gate.x, gate.z)
                assertTrue(
                    "Citadel Gatehouse '${gate.gateNameKo}' missing centered road passage (dist=${"%.2f".format(dist)}m)",
                    dist <= 2.5f
                )
            }

            // Also verify Supercontinent mode builds cleanly with finite connected road geometry
            WorldGeography.setMapMode(WorldMapMode.SUPERCONTINENT)
            val scData = WorldSettlementBuilder.buildSettlements()
            val scRoadChunks = scData.matChunks.filter { it.customMat == CustomWorldMat.DIRT_ROAD }
            assertTrue("Supercontinent should have rich connected road network, got ${scRoadChunks.size}", scRoadChunks.size >= 16)
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun oceanConcentrationZonesAreValidAndPopulatedAcrossAllMapModes() {
        val prevMode = WorldGeography.currentMapMode
        try {
            for (mode in WorldMapMode.entries) {
                WorldGeography.setMapMode(mode)
                val zones = WorldGeography.oceanHotspotZones
                assertTrue("Expected at least 8 ocean hotspot zones in $mode, got ${zones.size}", zones.size >= 8)

                // Every single OceanHotspotType must be represented in every map mode
                val presentTypes = zones.map { it.type }.toSet()
                for (t in OceanHotspotType.entries) {
                    assertTrue("Missing OceanHotspotType.$t in $mode", t in presentTypes)
                }

                val fishSchools = WorldAquaticLifeBuilder.buildFishSchools()
                val megaPods = WorldAquaticLifeBuilder.buildOceanMegafaunaSchools()
                val landmarks = WorldGeography.landmarks
                val halfW = WorldGeography.activeWorldWidth * 0.5f
                val halfD = WorldGeography.activeWorldDepth * 0.5f

                // Ensure all Ocean Concentration Zones have well-separated centers (no accidental overlap/fallback collision)
                for (i in zones.indices) {
                    for (j in i + 1 until zones.size) {
                        val a = zones[i]
                        val b = zones[j]
                        val sep = kotlin.math.hypot((a.x - b.x).toDouble(), (a.z - b.z).toDouble())
                        assertTrue(
                            "Ocean hotspots ${a.id} and ${b.id} in $mode overlap too closely (sep=${sep.toInt()}u)",
                            sep >= 600.0
                        )
                    }
                }

                for (hz in zones) {
                    // Strictly in bounds and strictly in ocean water
                    assertTrue("Hotspot ${hz.id} in $mode out of X bounds: ${hz.x}", kotlin.math.abs(hz.x) < halfW)
                    assertTrue("Hotspot ${hz.id} in $mode out of Z bounds: ${hz.z}", kotlin.math.abs(hz.z) < halfD)
                    val mask = WorldGeography.continentMask(hz.x, hz.z)
                    assertTrue(
                        "Hotspot ${hz.id} (${hz.nameKo}) in $mode must sit in ocean water, got mask=$mask at (${hz.x}, ${hz.z})",
                        mask < -0.05f
                    )

                    // Live HUD lookup & World Atlas landmark registration
                    val (hudTitle, _) = WorldGeography.describeLocation(hz.x, hz.z, hz.viewDistance)
                    assertEquals("HUD title mismatch for ${hz.id} in $mode", hz.nameKo, hudTitle)
                    val expectedLmId = if (hz.id == "ocean_zone_whale_hero") "whale_sea" else hz.id
                    assertTrue(
                        "Missing ocean hotspot landmark $expectedLmId in $mode",
                        landmarks.any { it.id == expectedLmId && it.isOceanHotspot }
                    )

                    // Concentrated species density check
                    when (hz.type) {
                        OceanHotspotType.WHALE_SANCTUARY -> {
                            val pod = megaPods.firstOrNull { it.id == "mega_hotspot_${hz.id}" }
                            assertNotNull("Missing whale pod for ${hz.id} in $mode", pod)
                            val whaleCount = pod!!.fish.count { it.species.shape == FishBodyShape.WHALE }
                            val sharkCount = pod.fish.count { it.species.shape == FishBodyShape.SHARK }
                            assertTrue("Expected >= 20 concentrated whales in ${hz.id} ($mode), got $whaleCount", whaleCount >= 20)
                            assertEquals("Whale sanctuary ${hz.id} should not be diluted with sharks", 0, sharkCount)
                        }
                        OceanHotspotType.SHARK_TERRITORY -> {
                            val pod = megaPods.firstOrNull { it.id == "mega_hotspot_${hz.id}" }
                            assertNotNull("Missing shark pod for ${hz.id} in $mode", pod)
                            val sharkCount = pod!!.fish.count { it.species.shape == FishBodyShape.SHARK }
                            val whaleCount = pod.fish.count { it.species.shape == FishBodyShape.WHALE }
                            assertTrue("Expected >= 22 concentrated sharks in ${hz.id} ($mode), got $sharkCount", sharkCount >= 22)
                            assertEquals("Shark territory ${hz.id} should not contain whales", 0, whaleCount)
                        }
                        OceanHotspotType.ORCA_HUNTING_GROUNDS -> {
                            val pod = megaPods.firstOrNull { it.id == "mega_hotspot_${hz.id}" }
                            assertNotNull("Missing orca pod for ${hz.id} in $mode", pod)
                            val orcaCount = pod!!.fish.count { it.species == FishSpecies.ORCA_WHALE }
                            assertTrue("Expected >= 20 concentrated orcas in ${hz.id} ($mode), got $orcaCount", orcaCount >= 20)
                        }
                        OceanHotspotType.MANTA_RAY_LAGOON -> {
                            val rayCount = fishSchools
                                .filter { it.id.contains(hz.id) }
                                .sumOf { sc -> sc.fish.count { it.species == FishSpecies.MANTA_RAY } }
                            assertTrue("Expected >= 40 concentrated manta rays in ${hz.id} ($mode), got $rayCount", rayCount >= 40)
                        }
                        OceanHotspotType.GOLDEN_TUNA_FISHING_GROUND -> {
                            val pelagicCount = fishSchools
                                .filter { it.id.contains(hz.id) }
                                .sumOf { it.fish.size }
                            assertTrue("Expected >= 120 concentrated pelagic fish in ${hz.id} ($mode), got $pelagicCount", pelagicCount >= 120)
                        }
                        OceanHotspotType.BLUEFIN_TUNA_ZONE -> {
                            val bluefinCount = fishSchools
                                .filter { it.id.contains(hz.id) }
                                .sumOf { sc -> sc.fish.count { it.species == FishSpecies.BLUEFIN_TUNA } }
                            val totalCount = fishSchools
                                .filter { it.id.contains(hz.id) }
                                .sumOf { it.fish.size }
                            assertTrue("Expected >= 96 pure concentrated Bluefin Tuna in ${hz.id} ($mode), got $bluefinCount", bluefinCount >= 96)
                            assertEquals("Bluefin Tuna zone ${hz.id} should contain pure Bluefin Tuna schools", totalCount, bluefinCount)
                        }
                        OceanHotspotType.TROPICAL_REEF_SWARM -> {
                            val reefCount = fishSchools
                                .filter { it.id.contains(hz.id) }
                                .sumOf { it.fish.size }
                            assertTrue("Expected >= 110 concentrated tropical reef fish in ${hz.id} ($mode), got $reefCount", reefCount >= 110)
                        }
                    }
                }
            }
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun freshwaterConcentrationZonesAreValidAndPopulatedAcrossAllMapModes() {
        val prevMode = WorldGeography.currentMapMode
        try {
            for (mode in WorldMapMode.entries) {
                WorldGeography.setMapMode(mode)
                val zones = WorldGeography.freshwaterHotspotZones
                assertTrue("Expected at least 8 freshwater hotspot zones in $mode, got ${zones.size}", zones.size >= 8)

                // Every single FreshwaterHotspotType must be represented in every map mode
                val presentTypes = zones.map { it.type }.toSet()
                for (t in FreshwaterHotspotType.entries) {
                    assertTrue("Missing FreshwaterHotspotType.$t in $mode", t in presentTypes)
                }

                val fishSchools = WorldAquaticLifeBuilder.buildFishSchools()
                val landmarks = WorldGeography.landmarks
                val halfW = WorldGeography.activeWorldWidth * 0.5f
                val halfD = WorldGeography.activeWorldDepth * 0.5f

                // Ensure all Freshwater Concentration Zones are separated cleanly
                for (i in zones.indices) {
                    for (j in i + 1 until zones.size) {
                        val a = zones[i]
                        val b = zones[j]
                        val sep = kotlin.math.hypot((a.x - b.x).toDouble(), (a.z - b.z).toDouble())
                        assertTrue(
                            "Freshwater hotspots ${a.id} and ${b.id} in $mode overlap too closely (sep=${sep.toInt()}u)",
                            sep >= 180.0
                        )
                    }
                }

                for (fz in zones) {
                    assertTrue("Freshwater hotspot ${fz.id} in $mode out of X bounds: ${fz.x}", kotlin.math.abs(fz.x) < halfW)
                    assertTrue("Freshwater hotspot ${fz.id} in $mode out of Z bounds: ${fz.z}", kotlin.math.abs(fz.z) < halfD)
                    val mask = WorldGeography.continentMask(fz.x, fz.z)
                    assertTrue(
                        "Freshwater hotspot ${fz.id} (${fz.nameKo}) in $mode must sit inland on continent/freshwater, got mask=$mask at (${fz.x}, ${fz.z})",
                        mask > 0.0f
                    )

                    val (hudTitle, _) = WorldGeography.describeLocation(fz.x, fz.z, fz.viewDistance)
                    assertEquals("HUD title mismatch for ${fz.id} in $mode", fz.nameKo, hudTitle)
                    assertTrue(
                        "Missing freshwater hotspot landmark ${fz.id} in $mode",
                        landmarks.any { it.id == fz.id && it.isFreshwaterHotspot && !it.isOceanHotspot }
                    )

                    val zoneSchools = fishSchools.filter { it.id.contains(fz.id) }
                    assertTrue("Expected freshwater hotspot schools for ${fz.id} ($mode)", zoneSchools.isNotEmpty())
                    assertTrue("All schools in ${fz.id} must be strictly FRESHWATER", zoneSchools.all { it.habitat == WaterHabitat.FRESHWATER && !it.isOcean })

                    when (fz.type) {
                        FreshwaterHotspotType.KOI_SANCTUARY -> {
                            val koiCount = zoneSchools.sumOf { sc -> sc.fish.count { it.species == FishSpecies.KOI_CARP } }
                            assertTrue("Expected >= 60 concentrated Koi Carp in ${fz.id} ($mode), got $koiCount", koiCount >= 60)
                        }
                        FreshwaterHotspotType.SALMON_RUN -> {
                            val salmonCount = zoneSchools.sumOf { sc -> sc.fish.count { it.species == FishSpecies.RIVER_SALMON } }
                            assertTrue("Expected >= 80 concentrated River Salmon in ${fz.id} ($mode), got $salmonCount", salmonCount >= 80)
                        }
                        FreshwaterHotspotType.STURGEON_DEEP -> {
                            val sturgeonCount = zoneSchools.sumOf { sc -> sc.fish.count { it.species == FishSpecies.RIVER_STURGEON } }
                            assertTrue("Expected >= 24 concentrated River Sturgeon in ${fz.id} ($mode), got $sturgeonCount", sturgeonCount >= 24)
                        }
                        FreshwaterHotspotType.TROUT_RAPIDS -> {
                            val troutCount = zoneSchools.sumOf { sc -> sc.fish.count { it.species == FishSpecies.RAINBOW_TROUT } }
                            assertTrue("Expected >= 60 concentrated Rainbow Trout in ${fz.id} ($mode), got $troutCount", troutCount >= 60)
                        }
                        FreshwaterHotspotType.MANDARIN_PERCH_HAVEN -> {
                            val perchCount = zoneSchools.sumOf { sc -> sc.fish.count { it.species == FishSpecies.MANDARIN_PERCH } }
                            assertTrue("Expected >= 55 concentrated Mandarin Perch in ${fz.id} ($mode), got $perchCount", perchCount >= 55)
                        }
                    }
                }
            }
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun wildlifeConcentrationZonesAreValidAndPopulatedAcrossAllMapModes() {
        val meshes = WorldWildlifeBuilder.buildWildlifeUnitMeshes()
        assertTrue("Bear mesh vertices must be non-empty", meshes.bearVerts.isNotEmpty())
        assertEquals("Bear mesh must be 11-float aligned", 0, meshes.bearVerts.size % 11)
        assertTrue("Rabbit mesh vertices must be non-empty", meshes.rabbitVerts.isNotEmpty())
        assertEquals("Rabbit mesh must be 11-float aligned", 0, meshes.rabbitVerts.size % 11)

        val prevMode = WorldGeography.currentMapMode
        try {
            for (mode in WorldMapMode.entries) {
                WorldGeography.setMapMode(mode)
                val zones = WorldGeography.wildlifeHotspotZones
                assertTrue("Expected at least 8 wildlife hotspot zones in $mode, got ${zones.size}", zones.size >= 8)

                val bearZones = zones.filter { it.type == WildlifeHotspotType.BEAR_TERRITORY }
                val rabbitZones = zones.filter { it.type == WildlifeHotspotType.RABBIT_WARREN }
                assertTrue("Expected at least 4 BEAR_TERRITORY zones in $mode, got ${bearZones.size}", bearZones.size >= 4)
                assertTrue("Expected at least 4 RABBIT_WARREN zones in $mode, got ${rabbitZones.size}", rabbitZones.size >= 4)

                val wildlifeGroups = WorldWildlifeBuilder.buildWildlifeGroups()
                val landmarks = WorldGeography.landmarks
                val halfW = WorldGeography.activeWorldWidth * 0.5f
                val halfD = WorldGeography.activeWorldDepth * 0.5f

                // Ensure all Wildlife Concentration Zones are cleanly separated
                for (i in zones.indices) {
                    for (j in i + 1 until zones.size) {
                        val a = zones[i]
                        val b = zones[j]
                        val sep = kotlin.math.hypot((a.x - b.x).toDouble(), (a.z - b.z).toDouble())
                        assertTrue(
                            "Wildlife hotspots ${a.id} and ${b.id} in $mode overlap too closely (sep=${sep.toInt()}u)",
                            sep >= 180.0
                        )
                    }
                }

                for (wz in zones) {
                    assertTrue("Wildlife hotspot ${wz.id} in $mode out of X bounds: ${wz.x}", kotlin.math.abs(wz.x) < halfW)
                    assertTrue("Wildlife hotspot ${wz.id} in $mode out of Z bounds: ${wz.z}", kotlin.math.abs(wz.z) < halfD)
                    val mask = WorldGeography.continentMask(wz.x, wz.z)
                    assertTrue(
                        "Wildlife hotspot ${wz.id} (${wz.nameKo}) in $mode must sit on dry inland terrain, got mask=$mask at (${wz.x}, ${wz.z})",
                        mask > 0.08f
                    )
                    val sample = WorldGeography.sampleTerrain(wz.x, wz.z)
                    assertEquals(
                        "Wildlife hotspot ${wz.id} (${wz.nameKo}) in $mode must have zero waterDepth",
                        0f,
                        sample.waterDepth,
                        0.001f
                    )

                    val (hudTitle, _) = WorldGeography.describeLocation(wz.x, wz.z, wz.viewDistance)
                    assertEquals("HUD title mismatch for ${wz.id} in $mode", wz.nameKo, hudTitle)
                    assertTrue(
                        "Missing wildlife hotspot landmark ${wz.id} in $mode",
                        landmarks.any {
                            it.id == wz.id && it.isWildlifeHotspot && !it.isOceanHotspot && !it.isFreshwaterHotspot
                        }
                    )

                    val zoneGroups = wildlifeGroups.filter { it.id.contains(wz.id) }
                    assertTrue("Expected wildlife herd for ${wz.id} ($mode)", zoneGroups.isNotEmpty())
                    val actorCount = zoneGroups.sumOf { it.animals.size }
                    when (wz.type) {
                        WildlifeHotspotType.BEAR_TERRITORY -> {
                            assertTrue("Expected >= 22 bears in ${wz.id} ($mode), got $actorCount", actorCount >= 22)
                            assertTrue(
                                "All animals in ${wz.id} ($mode) must have BEAR body shape",
                                zoneGroups.all { g -> g.animals.all { it.species.shape == WildlifeBodyShape.BEAR } }
                            )
                        }
                        WildlifeHotspotType.RABBIT_WARREN -> {
                            assertTrue("Expected >= 54 rabbits in ${wz.id} ($mode), got $actorCount", actorCount >= 54)
                            assertTrue(
                                "All animals in ${wz.id} ($mode) must have RABBIT body shape",
                                zoneGroups.all { g -> g.animals.all { it.species.shape == WildlifeBodyShape.RABBIT } }
                            )
                        }
                    }
                }
            }
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun verifySolarisHasNoMountains() {
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)
            var maxH = -999f
            var landSamples = 0
            var alpineHits = 0
            var z = WorldGeography.TIER5_MIN_Z + 200f
            while (z <= WorldGeography.TIER5_MAX_Z - 200f) {
                var x = WorldGeography.TIER5_MIN_X + 200f
                while (x <= WorldGeography.TIER5_MAX_X - 200f) {
                    val s = WorldGeography.sampleTerrain(x, z)
                    if (s.height > 0f) {
                        landSamples++
                        if (s.height > maxH) maxH = s.height
                        if (s.biome == WorldBiome.ALPINE_MOUNTAIN) alpineHits++
                    }
                    x += 250f
                }
                z += 250f
            }
            assertTrue("Expected substantial dry land on Solaris, got $landSamples", landSamples > 400)
            assertEquals("Solaris must have ZERO alpine mountain cells", 0, alpineHits)
            assertTrue("Solaris max elevation must stay low/flat (< 65u), got $maxH", maxH < 65f)
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }
}


