package com.example.anno3d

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
            println(String.format("  Gatehouse: %s at (%.0f, %.0f)", g.gateNameKo, g.x, g.z))
        }

        assertTrue("Expected rich wall polygon (>= 150 nodes), got ${allNodes.size}", allNodes.size >= 150)
        assertTrue("Expected at least 1 dry span", drySpans.isNotEmpty())
        assertTrue("Expected >= 4 gatehouses", gateNodes.size >= 4)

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
    }
}


