package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

data class WorldRallyPointData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Ultra-Precision Photorealistic Anno 1800 / Renaissance Grand Troop Rally Point ("아노 병력 집결지")
 * Sited in the SW Military Staging Meadow at (RALLY_POINT_X = -98, RALLY_POINT_Z = +94),
 * strictly outside the locked ±72 x ±62 village, linked to the Western Military Boulevard.
 *
 * Pure architectural & military staging environment (no animated troops inside) upgraded with:
 * - Multi-layered PBR materials (FORTRESS_ASHLAR, FORTRESS_PLINTH, MARKET_COBBLESTONE,
 *   MARKET_AWNING, PALACE_LIMESTONE, PALACE_GOLD, PALACE_MANSARD, SMELTER_IRON, SMELTER_MOLTEN, THATCH)
 * - Fan-patterned cobblestone processional avenues edged with carved limestone curbs & iron grates
 * - 28-segment circular 16-Point Imperial Compass Rose mosaic plaza with 3D beveled rays & stone benches
 * - 4 Division Assembly Sector Pads with octagonal bollards, iron swag chains & rich branch armories
 * - Monumental Roman-Baroque North Triumphal Rally Gate with a true 14-segment stone voussoir arch,
 *   fluted pilasters, sentry lantern niches, mansard turrets, blazing forged cauldrons & 3D sword crest
 * - Elevated 3-Tier Cut-Stone Grand Marshal's Dais with carved stone balustrades, brass-pinned royal carpet,
 *   catenary-draped striped Imperial Pavilion, pleated curtains, war-map table, throne & twin kettledrums
 * - West Officer Tent Row & East Logistics Camp with a 12-spoke ribbed-tilt Supply Wagon,
 *   hollow carved Stone Watering Trough with hand-pump & bronze spout, and twine-bound THATCH straw bales
 */
object WorldRallyPointBuilder {

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    fun buildRallyPoint(): WorldRallyPointData {
        val m = RallyMeshBuilder(WorldGeography.RALLY_POINT_X, WorldGeography.RALLY_POINT_Z)

        // =========================================================================
        // 1. GRAND 48m x 38m PARADE GROUND & COBBLESTONE PROCESSIONAL AVENUES
        // =========================================================================
        // Main compacted ochre-gravel assembly square
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, -23.8f, -18.8f, 23.8f, 18.8f, 14, 12, 0.045f, 0.16f, 0.91f, 0.85f, 0.75f)
        // Fan-paved European cobblestone North-South Processional Avenue (North Triumphal Gate -> Compass -> Marshal's Dais)
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE, -3.5f, -20.2f, 3.5f, 11.4f, 4, 14, 0.068f, 0.36f, 0.92f, 0.90f, 0.86f)
        // Dressed limestone curbstones framing both sides of the North-South Avenue
        for (cx in floatArrayOf(-3.68f, 3.68f)) {
            m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx - 0.24f, -18.4f, cx + 0.24f, 10.2f, 1, 12, 0.095f, 0.48f, 0.95f, 0.93f, 0.88f)
        }
        // Cobblestone East-West Cross-Parade Avenue connecting West Officer Camp <-> Central Plaza <-> East Logistics Camp
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE, -19.4f, -5.0f, 19.4f, 0.6f, 14, 3, 0.066f, 0.36f, 0.91f, 0.89f, 0.85f)
        for (cz in floatArrayOf(-5.18f, 0.78f)) {
            m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, -18.8f, cz - 0.22f, -4.6f, cz + 0.22f, 6, 1, 0.092f, 0.48f, 0.94f, 0.92f, 0.87f)
            m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,   4.6f, cz - 0.22f, 18.8f, cz + 0.22f, 6, 1, 0.092f, 0.48f, 0.94f, 0.92f, 0.87f)
        }
        // Forged-iron storm drainage grates set cleanly along the avenue gutters
        for (gz in floatArrayOf(-14.0f, -8.5f, 4.2f)) {
            for (gx in floatArrayOf(-3.15f, 3.15f)) {
                val gy = m.gy(gx, gz) + 0.072f
                m.addBox(MatId.CANVAS_COLOR, gx, gy, gz, 0.42f, 0.03f, 0.62f, 0.32f, 0.34f, 0.38f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // =========================================================================
        // 2. GRAND CENTRAL 16-POINT IMPERIAL COMPASS ROSE MOSAIC PLAZA
        // =========================================================================
        buildCompassRosePlaza(m)

        // =========================================================================
        // 3. FOUR COLOR-CODED DIVISION ASSEMBLY SECTOR PADS & STAGING ARMORIES
        // =========================================================================
        buildDivisionSectors(m)

        // =========================================================================
        // 4. FORTIFIED ASHLAR PERIMETER WALL, IRON PALISADE & 4 CORNER BASTIONS
        // =========================================================================
        buildPerimeterWallsAndBastions(m)

        // =========================================================================
        // 5. MONUMENTAL NORTH ROMAN-BAROQUE TRIUMPHAL RALLY GATE
        // =========================================================================
        buildNorthTriumphalGate(m)

        // =========================================================================
        // 6. SOUTH HERO FOCAL POINT: GRAND MARSHAL'S DAIS & CATENARY PAVILION
        // =========================================================================
        buildMarshalsCommandDais(m)

        // =========================================================================
        // 7. WEST QUARTERMASTER OFFICER ENCAMPMENT & RATION DEPOT
        // =========================================================================
        m.addMilitaryTent(-20.4f, -12.0f, 3.6f, 4.4f, 1.78f, 1.48f, (PI * 0.5).toFloat(), 0.78f, 0.17f, 0.16f)
        m.addMilitaryTent(-20.4f,  -2.2f, 3.6f, 4.4f, 1.78f, 1.48f, (PI * 0.5).toFloat(), 0.18f, 0.39f, 0.76f)
        m.addMilitaryTent(-20.4f,   7.8f, 3.6f, 4.4f, 1.78f, 1.48f, (PI * 0.5).toFloat(), 0.18f, 0.55f, 0.28f)
        for (cz in floatArrayOf(-7.2f, 2.8f, 13.4f)) {
            val cy = m.gy(-19.8f, cz) - 0.04f
            m.addDetailedCrate(-20.2f, cy, cz, 1.06f, 0.84f, 1.06f, 0.04f)
            m.addDetailedCrate(-18.95f, cy, cz + 0.24f, 0.94f, 0.76f, 0.94f, 0.22f)
            m.addDetailedCrate(-19.75f, cy + 0.84f, cz + 0.10f, 0.86f, 0.70f, 0.86f, -0.18f)
            m.addBandedBarrel(-18.45f, cy, cz - 0.78f, 0.34f, 0.88f)
            m.addBandedBarrel(-19.20f, cy, cz - 0.92f, 0.31f, 0.80f)
            m.addShadowBlob(-19.5f, cz, 1.85f, 1.55f)
        }

        // =========================================================================
        // 8. EAST LOGISTICS CAMP, 12-SPOKE SUPPLY WAGON & CARVED WATERING TROUGH
        // =========================================================================
        m.addMilitaryTent(20.4f, -12.0f, 3.6f, 4.4f, 1.78f, 1.48f, -(PI * 0.5).toFloat(), 0.76f, 0.17f, 0.18f)
        m.addMilitaryTent(20.4f,  -2.2f, 3.6f, 4.4f, 1.78f, 1.48f, -(PI * 0.5).toFloat(), 0.66f, 0.18f, 0.28f)
        buildCoveredSupplyWagon(m, 19.6f, 6.6f)
        buildStoneWateringTroughAndHay(m, 19.2f, 13.6f)

        // Stately multi-branch Aurelia Oaks framing the rally ground perimeter
        m.addPerimeterOak(-24.8f, -15.5f, 1.08f)
        m.addPerimeterOak( 24.8f, -15.5f, 1.04f)
        m.addPerimeterOak(-25.0f,  15.2f, 1.12f)
        m.addPerimeterOak( 25.0f,  15.2f, 1.08f)
        m.addPerimeterOak(-13.8f,  20.0f, 0.98f)
        m.addPerimeterOak( 13.8f,  20.0f, 1.00f)

        return m.build()
    }

    private fun buildCompassRosePlaza(m: RallyMeshBuilder) {
        val cX = 0f; val cZ = -2.2f
        val cY = m.gy(cX, cZ) + 0.072f
        // Multi-ring stepped circular mosaic plaza (28 smooth segments!)
        m.addCylinder(MatId.STONE_LIGHT, cX, cY, cZ, 5.25f, 5.15f, 0.08f, 28, 0.88f, 0.86f, 0.81f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addCylinder(MatId.STONE_LIGHT, cX, cY + 0.08f, cZ, 4.88f, 4.82f, 0.045f, 28, 0.95f, 0.93f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, cX, cY + 0.125f, cZ, 4.52f, 4.50f, 0.022f, 28, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addCylinder(MatId.ROOF_SLATE, cX, cY + 0.145f, cZ, 4.38f, 4.35f, 0.028f, 28, 0.50f, 0.53f, 0.60f, CustomWorldMat.PALACE_MANSARD)
        m.addCylinder(MatId.STONE_LIGHT, cX, cY + 0.172f, cZ, 3.88f, 3.85f, 0.025f, 28, 0.95f, 0.92f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)

        // 16-Point 3D Beveled Heraldic Compass Star (8 major + 8 minor faceted rays!)
        val starY = cY + 0.198f
        val ridgeY = starY + 0.065f
        for (p in 0 until 16) {
            val ang = p.toFloat() * (PI.toFloat() / 8f)
            val isCardinal = (p % 4 == 0)
            val isIntercardinal = (p % 2 == 0) && !isCardinal
            val tipR = when {
                isCardinal -> 3.82f
                isIntercardinal -> 2.95f
                else -> 2.05f
            }
            val sideAng = if (isCardinal) PI.toFloat() * 0.072f else if (isIntercardinal) PI.toFloat() * 0.058f else PI.toFloat() * 0.042f
            val baseR = 0.96f
            val tx = cX + cos(ang) * tipR; val tz = cZ + sin(ang) * tipR
            val lx = cX + cos(ang - sideAng) * baseR; val lz = cZ + sin(ang - sideAng) * baseR
            val rx = cX + cos(ang + sideAng) * baseR; val rz = cZ + sin(ang + sideAng) * baseR
            val midR = baseR * 0.92f
            val mx = cX + cos(ang) * midR; val mz = cZ + sin(ang) * midR
            if (isCardinal) {
                m.addTri(MatId.CANVAS_COLOR, mx, ridgeY, mz, lx, starY, lz, tx, starY, tz, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.78f, 0.16f, 0.15f, CustomWorldMat.MARKET_AWNING)
                m.addTri(MatId.CANVAS_COLOR, mx, ridgeY, mz, tx, starY, tz, rx, starY, rz, 0f, 0f, 0.5f, 1f, 1f, 0f, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
            } else if (isIntercardinal) {
                m.addTri(MatId.ROOF_SLATE, mx, ridgeY - 0.015f, mz, lx, starY, lz, tx, starY, tz, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.42f, 0.46f, 0.54f, CustomWorldMat.PALACE_MANSARD)
                m.addTri(MatId.CANVAS_COLOR, mx, ridgeY - 0.015f, mz, tx, starY, tz, rx, starY, rz, 0f, 0f, 0.5f, 1f, 1f, 0f, 0.92f, 0.76f, 0.26f, CustomWorldMat.PALACE_GOLD)
            } else {
                m.addTri(MatId.STONE_LIGHT, mx, starY + 0.025f, mz, lx, starY, lz, tx, starY, tz, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.78f, 0.76f, 0.72f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addTri(MatId.STONE_LIGHT, mx, starY + 0.025f, mz, tx, starY, tz, rx, starY, rz, 0f, 0f, 0.5f, 1f, 1f, 0f, 0.90f, 0.87f, 0.81f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }
        // Embossed Central Gilded-Bronze Imperial Sunburst Medallion
        m.addCylinder(MatId.CANVAS_COLOR, cX, starY, cZ, 1.18f, 1.06f, 0.08f, 20, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addCylinder(MatId.CANVAS_COLOR, cX, starY + 0.08f, cZ, 0.82f, 0.76f, 0.045f, 20, 0.74f, 0.15f, 0.15f, CustomWorldMat.MARKET_AWNING)
        m.addSphere(MatId.CANVAS_COLOR, cX, starY + 0.12f, cZ, 0.36f, 0.11f, 0.36f, 5, 12, 1.00f, 0.85f, 0.32f, CustomWorldMat.PALACE_GOLD)

        // 4 Low Carved Limestone & Forged-Iron Inspection Benches on the outer diagonal rim (clear of avenues!)
        for (k in 0 until 4) {
            val ba = (PI.toFloat() * 0.25f) + k * (PI.toFloat() * 0.5f)
            val bx = cX + cos(ba) * 5.75f
            val bz = cZ + sin(ba) * 5.75f
            val by = m.gy(bx, bz) - 0.02f
            val rot = -ba + PI.toFloat() * 0.5f
            m.addBox(MatId.STONE_LIGHT, bx, by + 0.38f, bz, 1.72f, 0.14f, 0.56f, 0.94f, 0.92f, 0.87f, 0.55f, CustomWorldMat.PALACE_LIMESTONE, rot)
            val cs = cos(rot); val sn = sin(rot)
            for (lx in floatArrayOf(-0.62f, 0.62f)) {
                val px = bx + lx * cs; val pz = bz + lx * sn
                m.addBox(MatId.CANVAS_COLOR, px, by, pz, 0.16f, 0.38f, 0.48f, 0.34f, 0.36f, 0.40f, 0.6f, CustomWorldMat.SMELTER_IRON, rot)
            }
        }
    }

    private fun buildDivisionSectors(m: RallyMeshBuilder) {
        data class SectorSpec(val cx: Float, val cz: Float, val w: Float, val d: Float, val r: Float, val g: Float, val b: Float, val kind: Int)
        val sectors = arrayOf(
            SectorSpec(-11.2f, -11.4f, 11.4f, 8.6f, 0.78f, 0.19f, 0.17f, 0), // NW: Infantry Vanguard
            SectorSpec( 11.2f, -11.4f, 11.4f, 8.6f, 0.17f, 0.39f, 0.76f, 1), // NE: Spearman Phalanx
            SectorSpec(-11.2f,   5.4f, 11.4f, 7.6f, 0.18f, 0.56f, 0.28f, 2), // SW: Archer Company
            SectorSpec( 11.2f,   5.4f, 11.4f, 7.6f, 0.66f, 0.17f, 0.28f, 3)  // SE: Cavalry & Siege
        )
        for (sec in sectors) {
            val hw = sec.w * 0.5f; val hd = sec.d * 0.5f
            // Dressed limestone outer curb framing a finely paved staging pad
            m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.FORTRESS_ASHLAR, sec.cx - hw - 0.32f, sec.cz - hd - 0.32f, sec.cx + hw + 0.32f, sec.cz + hd + 0.32f, 4, 3, 0.056f, 0.34f, 0.88f, 0.86f, 0.81f)
            m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, sec.cx - hw, sec.cz - hd, sec.cx + hw, sec.cz + hd, 4, 3, 0.066f, 0.30f, 0.93f, 0.91f, 0.86f)
            // Recessed branch-colored heraldic border strips (woven mosaic tint)
            val bw = 0.38f
            m.addTerrainPatch(MatId.CANVAS_COLOR, CustomWorldMat.MARKET_AWNING, sec.cx - hw, sec.cz - hd, sec.cx + hw, sec.cz - hd + bw, 4, 1, 0.076f, 0.5f, sec.r, sec.g, sec.b)
            m.addTerrainPatch(MatId.CANVAS_COLOR, CustomWorldMat.MARKET_AWNING, sec.cx - hw, sec.cz + hd - bw, sec.cx + hw, sec.cz + hd, 4, 1, 0.076f, 0.5f, sec.r, sec.g, sec.b)
            m.addTerrainPatch(MatId.CANVAS_COLOR, CustomWorldMat.MARKET_AWNING, sec.cx - hw, sec.cz - hd, sec.cx - hw + bw, sec.cz + hd, 1, 3, 0.076f, 0.5f, sec.r, sec.g, sec.b)
            m.addTerrainPatch(MatId.CANVAS_COLOR, CustomWorldMat.MARKET_AWNING, sec.cx + hw - bw, sec.cz - hd, sec.cx + hw, sec.cz + hd, 1, 3, 0.076f, 0.5f, sec.r, sec.g, sec.b)
            // Crisp travertine squad-alignment rank lines + gilded commander marker square at center front
            for (row in -1..1) {
                val rz = sec.cz + row * (sec.d * 0.24f)
                m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, sec.cx - hw + 0.95f, rz - 0.08f, sec.cx + hw - 0.95f, rz + 0.08f, 3, 1, 0.078f, 0.5f, 0.99f, 0.97f, 0.91f)
            }
            val cmdZ = sec.cz - hd + 1.05f
            val cmdY = m.gy(sec.cx, cmdZ) + 0.076f
            m.addBox(MatId.CANVAS_COLOR, sec.cx, cmdY, cmdZ, 0.92f, 0.03f, 0.92f, 0.96f, 0.80f, 0.28f, 0.6f, CustomWorldMat.PALACE_GOLD)
            m.addBox(MatId.STONE_LIGHT, sec.cx, cmdY + 0.025f, cmdZ, 0.68f, 0.025f, 0.68f, 0.95f, 0.93f, 0.88f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)

            // 4 Sculpted Octagonal Limestone Corner Bollards with Branch Collars & Brass Acorn Finials
            for (sx in floatArrayOf(-hw, hw)) {
                for (sz in floatArrayOf(-hd, hd)) {
                    val bx = sec.cx + sx; val bz = sec.cz + sz
                    val by = m.gy(bx, bz) - 0.05f
                    m.addCylinder(MatId.STONE_LIGHT, bx, by, bz, 0.34f, 0.28f, 0.22f, 8, 0.85f, 0.83f, 0.78f, CustomWorldMat.FORTRESS_PLINTH)
                    m.addCylinder(MatId.STONE_LIGHT, bx, by + 0.22f, bz, 0.24f, 0.21f, 0.64f, 8, 0.93f, 0.91f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)
                    m.addCylinder(MatId.CANVAS_COLOR, bx, by + 0.86f, bz, 0.26f, 0.26f, 0.14f, 8, sec.r, sec.g, sec.b, CustomWorldMat.MARKET_AWNING)
                    m.addCylinder(MatId.STONE_LIGHT, bx, by + 1.00f, bz, 0.28f, 0.20f, 0.10f, 8, 0.96f, 0.94f, 0.89f, CustomWorldMat.PALACE_LIMESTONE)
                    m.addSphere(MatId.CANVAS_COLOR, bx, by + 1.22f, bz, 0.13f, 0.16f, 0.13f, 5, 8, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
                }
            }
            // Drooping forged-iron swag chain linking the two outer corner bollards!
            val outerX = if (sec.cx < 0) sec.cx - hw else sec.cx + hw
            val chainSegs = 6
            for (k in 0 until chainSegs) {
                val t0 = k.toFloat() / chainSegs; val t1 = (k + 1).toFloat() / chainSegs
                val z0 = sec.cz - hd + sec.d * t0; val z1 = sec.cz - hd + sec.d * t1
                val sag0 = sin(t0 * PI.toFloat()) * 0.36f; val sag1 = sin(t1 * PI.toFloat()) * 0.36f
                m.addBeam(
                    MatId.CANVAS_COLOR,
                    outerX, m.gy(outerX, z0) + 0.80f - sag0, z0,
                    outerX, m.gy(outerX, z1) + 0.80f - sag1, z1,
                    0.026f, 0.026f, 5, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON
                )
            }

            // Ultra-detailed branch-specific stationary armory & staging equipment along outer flank
            val px = if (sec.cx < 0) sec.cx - hw - 1.15f else sec.cx + hw + 1.15f
            val py = m.gy(px, sec.cz) - 0.04f
            when (sec.kind) {
                0 -> buildInfantryArmoryRack(m, px, py, sec.cz)
                1 -> buildSpearmanPikeRack(m, px, py, sec.cz)
                2 -> buildArcherBowyerRack(m, px, py, sec.cz)
                3 -> buildCavalrySiegeRack(m, px, py, sec.cz)
            }
            // Branch Guidon Marker Standard at inner front corner
            val fx = if (sec.cx < 0) sec.cx + hw + 0.58f else sec.cx - hw - 0.58f
            val fz = sec.cz - hd + 0.55f
            m.addHeraldicFlagpole(fx, fz, 4.7f, 1.65f, 0.76f, sec.r, sec.g, sec.b, 0.96f, 0.82f, 0.28f, dirX = if (sec.cx < 0) -0.9f else 0.9f, dirZ = 0.35f)
        }
    }

    private fun buildInfantryArmoryRack(m: RallyMeshBuilder, px: Float, py: Float, cz: Float) {
        // Heavy oak A-frame inspection rack with 5 beveled kite shields, hanging steel broadswords & morion helmets
        for (dz in floatArrayOf(-1.75f, 1.75f)) {
            m.addBeam(MatId.TIMBER_DARK, px - 0.48f, py, cz + dz, px, py + 1.72f, cz + dz, 0.085f, 0.075f, 6)
            m.addBeam(MatId.TIMBER_DARK, px + 0.48f, py, cz + dz, px, py + 1.72f, cz + dz, 0.085f, 0.075f, 6)
            m.addBox(MatId.TIMBER_BARN, px, py + 0.35f, cz + dz, 0.96f, 0.10f, 0.14f, 0.82f, 0.72f, 0.58f)
        }
        m.addBox(MatId.TIMBER_BARN, px, py + 0.58f, cz, 0.18f, 0.14f, 3.85f, 0.86f, 0.76f, 0.62f)
        m.addBox(MatId.TIMBER_BARN, px, py + 1.32f, cz, 0.18f, 0.14f, 3.85f, 0.86f, 0.76f, 0.62f)
        m.addBox(MatId.TIMBER_DARK, px, py + 1.68f, cz, 0.22f, 0.14f, 3.95f, 0.76f, 0.66f, 0.52f)
        for (k in -2..2) {
            val sz = cz + k * 0.68f
            // Iron-rimmed beveled heater shield with crimson livery & gilded central boss
            m.addBox(MatId.CANVAS_COLOR, px + 0.16f, py + 0.64f, sz, 0.07f, 0.82f, 0.50f, 0.38f, 0.40f, 0.44f, 0.6f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, px + 0.20f, py + 0.70f, sz, 0.06f, 0.70f, 0.40f, 0.78f, 0.17f, 0.16f, 0.6f, CustomWorldMat.MARKET_AWNING)
            m.addSphere(MatId.CANVAS_COLOR, px + 0.24f, py + 1.05f, sz, 0.06f, 0.10f, 0.10f, 4, 7, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
            // Polished steel morion helmet resting along top peg rail
            m.addSphere(MatId.CANVAS_COLOR, px, py + 1.92f, sz, 0.15f, 0.16f, 0.17f, 4, 8, 0.68f, 0.72f, 0.78f, CustomWorldMat.SMELTER_IRON)
            m.addCylinder(MatId.CANVAS_COLOR, px, py + 1.82f, sz, 0.20f, 0.18f, 0.04f, 8, 0.62f, 0.66f, 0.72f, CustomWorldMat.SMELTER_IRON)
            // Hanging steel broadsword with gilded crossguard on inner side
            m.addBeam(MatId.CANVAS_COLOR, px - 0.16f, py + 0.42f, sz, px - 0.16f, py + 1.24f, sz, 0.025f, 0.014f, 5, 0.76f, 0.80f, 0.86f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, px - 0.16f, py + 1.18f, sz, 0.05f, 0.05f, 0.26f, 0.96f, 0.80f, 0.28f, 0.6f, CustomWorldMat.PALACE_GOLD)
        }
        // Armorer's stone whetstone grinder beside rack
        val wz = cz + 2.45f
        m.addBox(MatId.TIMBER_DARK, px, py, wz, 0.62f, 0.68f, 0.72f, 0.78f, 0.66f, 0.50f)
        m.addBeam(MatId.STONE_LIGHT, px - 0.14f, py + 0.74f, wz, px + 0.14f, py + 0.74f, wz, 0.34f, 0.34f, 12, 0.82f, 0.80f, 0.75f, CustomWorldMat.FORTRESS_ASHLAR, capEnds = true)
    }

    private fun buildSpearmanPikeRack(m: RallyMeshBuilder, px: Float, py: Float, cz: Float) {
        // Tall notched oak pike & halberd rack with 7 angled pikes, forged steel heads & crimson tassels
        for (dz in floatArrayOf(-1.85f, 1.85f)) {
            m.addBox(MatId.TIMBER_DARK, px, py, cz + dz, 0.22f, 2.05f, 0.22f)
            m.addBox(MatId.TIMBER_DARK, px, py, cz + dz, 0.88f, 0.14f, 0.28f)
        }
        m.addBox(MatId.TIMBER_BARN, px, py + 1.72f, cz, 0.20f, 0.16f, 3.95f)
        m.addBox(MatId.TIMBER_BARN, px, py + 0.64f, cz, 0.18f, 0.14f, 3.95f)
        for (k in -3..3) {
            val pz = cz + k * 0.52f
            val isHalberd = (k % 2 == 0)
            m.addBeam(MatId.TIMBER_BARN, px - 0.42f, py + 0.04f, pz, px + 0.10f, py + 2.95f, pz, 0.032f, 0.026f, 6, 0.84f, 0.68f, 0.46f)
            // Forged-steel spearhead (and curved halberd axe blade on alternating shafts!)
            m.addBeam(MatId.CANVAS_COLOR, px + 0.10f, py + 2.95f, pz, px + 0.18f, py + 3.48f, pz, 0.044f, 0.006f, 6, 0.78f, 0.82f, 0.88f, CustomWorldMat.SMELTER_IRON)
            if (isHalberd) {
                m.addBox(MatId.CANVAS_COLOR, px + 0.24f, py + 2.98f, pz, 0.24f, 0.28f, 0.04f, 0.74f, 0.78f, 0.84f, 0.6f, CustomWorldMat.SMELTER_IRON)
            }
            // Crimson silk regimental tassel below spear socket
            m.addCylinder(MatId.CANVAS_COLOR, px + 0.08f, py + 2.74f, pz, 0.068f, 0.038f, 0.18f, 6, 0.80f, 0.16f, 0.16f, CustomWorldMat.MARKET_AWNING)
        }
    }

    private fun buildArcherBowyerRack(m: RallyMeshBuilder, px: Float, py: Float, cz: Float) {
        // Oak fletching bench + 3 bilged arrow barrels bristling with fletched arrows + 2 THATCH archery targets on tripods
        m.addBox(MatId.TIMBER_BARN, px, py + 0.58f, cz, 0.82f, 0.14f, 3.05f, 0.86f, 0.76f, 0.62f)
        for (dz in floatArrayOf(-1.25f, 1.25f)) {
            m.addBox(MatId.TIMBER_DARK, px - 0.30f, py, cz + dz, 0.14f, 0.58f, 0.14f)
            m.addBox(MatId.TIMBER_DARK, px + 0.30f, py, cz + dz, 0.14f, 0.58f, 0.14f)
        }
        for (dz in floatArrayOf(-0.98f, 0f, 0.98f)) {
            m.addBandedBarrel(px, py + 0.72f, cz + dz, 0.28f, 0.68f)
            // Bristling bundle of arrow shafts & emerald/ivory feather fletchings!
            for (a in 0 until 6) {
                val ang = a * (PI.toFloat() / 3f)
                val ax = px + cos(ang) * 0.12f; val az = cz + dz + sin(ang) * 0.12f
                m.addBeam(MatId.TIMBER_BARN, ax, py + 1.25f, az, ax + cos(ang) * 0.08f, py + 1.72f, az + sin(ang) * 0.08f, 0.016f, 0.014f, 4, 0.88f, 0.78f, 0.58f)
                m.addCylinder(MatId.CANVAS_COLOR, ax + cos(ang) * 0.07f, py + 1.56f, az + sin(ang) * 0.07f, 0.042f, 0.036f, 0.16f, 5, 0.18f, 0.60f, 0.28f, CustomWorldMat.MARKET_AWNING)
            }
        }
        // Braided straw (THATCH) archery calibration target on wooden tripod beside bench
        val tz = cz + 2.45f
        m.addBeam(MatId.TIMBER_DARK, px - 0.35f, py, tz - 0.35f, px, py + 1.58f, tz, 0.048f)
        m.addBeam(MatId.TIMBER_DARK, px - 0.35f, py, tz + 0.35f, px, py + 1.58f, tz, 0.048f)
        m.addBeam(MatId.TIMBER_DARK, px + 0.48f, py, tz, px, py + 1.58f, tz, 0.048f)
        m.addBeam(MatId.ROOF_THATCH, px - 0.12f, py + 1.12f, tz, px + 0.16f, py + 1.12f, tz, 0.54f, 0.54f, 12, 0.96f, 0.88f, 0.62f, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, px + 0.15f, py + 1.12f, tz, px + 0.19f, py + 1.12f, tz, 0.36f, 0.36f, 12, 0.96f, 0.94f, 0.90f, CustomWorldMat.MARKET_AWNING, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, px + 0.18f, py + 1.12f, tz, px + 0.22f, py + 1.12f, tz, 0.16f, 0.16f, 10, 0.82f, 0.16f, 0.16f, CustomWorldMat.MARKET_AWNING, capEnds = true)
    }

    private fun buildCavalrySiegeRack(m: RallyMeshBuilder, px: Float, py: Float, cz: Float) {
        // Heavy mortised oak hitching rail with iron tie-rings + carved grain manger + stacked cast-iron cannonball pyramid!
        for (dz in floatArrayOf(-2.0f, 0f, 2.0f)) {
            m.addBox(MatId.TIMBER_DARK, px, py, cz + dz, 0.22f, 1.28f, 0.22f)
            m.addSphere(MatId.CANVAS_COLOR, px - 0.12f, py + 0.98f, cz + dz, 0.07f, 0.07f, 0.07f, 4, 6, 0.36f, 0.38f, 0.42f, CustomWorldMat.SMELTER_IRON)
        }
        m.addBeam(MatId.TIMBER_BARN, px, py + 1.12f, cz - 2.30f, px, py + 1.12f, cz + 2.30f, 0.08f, 0.08f, 8)
        // Carved stone oat manger brimming with golden grain
        m.addBox(MatId.STONE_LIGHT, px + 0.72f, py, cz - 0.95f, 0.78f, 0.62f, 1.85f, 0.88f, 0.86f, 0.81f, 0.52f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.ROOF_THATCH, px + 0.72f, py + 0.56f, cz - 0.95f, 0.56f, 0.12f, 1.62f, 0.94f, 0.82f, 0.44f, 0.6f)
        // Cast-iron siege cannonball pyramid neatly nested inside an oak timber crib
        val cx = px + 0.72f; val bz = cz + 1.35f
        m.addBox(MatId.TIMBER_DARK, cx, py, bz, 1.18f, 0.16f, 1.18f, 0.74f, 0.62f, 0.46f)
        val br = 0.165f
        for (ix in -1..1) {
            for (iz in -1..1) {
                m.addSphere(MatId.CANVAS_COLOR, cx + ix * 0.33f, py + 0.28f, bz + iz * 0.33f, br, br, br, 5, 8, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
            }
        }
        for (ix in floatArrayOf(-0.165f, 0.165f)) {
            for (iz in floatArrayOf(-0.165f, 0.165f)) {
                m.addSphere(MatId.CANVAS_COLOR, cx + ix, py + 0.54f, bz + iz, br, br, br, 5, 8, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
            }
        }
        m.addSphere(MatId.CANVAS_COLOR, cx, py + 0.80f, bz, br, br, br, 5, 8, 0.30f, 0.32f, 0.36f, CustomWorldMat.SMELTER_IRON)
    }

    private fun buildPerimeterWallsAndBastions(m: RallyMeshBuilder) {
        fun addAshlarPalisadeWall(x0: Float, z0: Float, x1: Float, z1: Float, segs: Int) {
            val dx = (x1 - x0) / segs; val dz = (z1 - z0) / segs
            val alongX = abs(x1 - x0) >= abs(z1 - z0)
            val segLen = if (alongX) abs(dx) else abs(dz)
            for (i in 0 until segs) {
                val mx = x0 + (i + 0.5f) * dx
                val mz = z0 + (i + 0.5f) * dz
                val by = m.gy(mx, mz) - 0.12f
                val w = if (alongX) segLen + 0.06f else 0.78f
                val d = if (alongX) 0.78f else segLen + 0.06f
                // Heavy battered granite plinth + dressed ashlar dwarf wall + beveled limestone coping
                m.addTaperedBox(MatId.STONE_LIGHT, mx, by, mz, w + 0.18f, d + 0.18f, w, d, 0.36f, 0.82f, 0.80f, 0.76f, 0.50f, CustomWorldMat.FORTRESS_PLINTH)
                m.addBox(MatId.STONE_LIGHT, mx, by + 0.36f, mz, w, 0.76f, d, 0.90f, 0.88f, 0.83f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.STONE_LIGHT, mx, by + 1.12f, mz, w + 0.16f, 0.18f, d + 0.16f, 0.95f, 0.93f, 0.88f, 0.52f, CustomWorldMat.PALACE_LIMESTONE)

                // Carved stone bay pier at start of each segment with brass ball cap
                val px = x0 + i * dx; val pz = z0 + i * dz
                val pby = m.gy(px, pz) - 0.12f
                m.addBox(MatId.STONE_LIGHT, px, pby, pz, 1.04f, 1.38f, 1.04f, 0.92f, 0.90f, 0.85f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.STONE_LIGHT, px, pby + 1.38f, pz, 1.16f, 0.16f, 1.16f, 0.96f, 0.94f, 0.89f, 0.52f, CustomWorldMat.PALACE_LIMESTONE)
                m.addSphere(MatId.CANVAS_COLOR, px, pby + 1.66f, pz, 0.15f, 0.15f, 0.15f, 4, 7, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)

                // Ornate forged-iron horizontal rails & spear-tipped palisade pickets (SMELTER_IRON PBR!)
                val railW = if (alongX) segLen - 0.6f else 0.08f
                val railD = if (alongX) 0.08f else segLen - 0.6f
                m.addBox(MatId.CANVAS_COLOR, mx, by + 1.48f, mz, railW, 0.07f, railD, 0.32f, 0.34f, 0.38f, 0.6f, CustomWorldMat.SMELTER_IRON)
                m.addBox(MatId.CANVAS_COLOR, mx, by + 1.92f, mz, railW, 0.07f, railD, 0.34f, 0.36f, 0.40f, 0.6f, CustomWorldMat.SMELTER_IRON)
                val pickets = 5
                for (p in 1..pickets) {
                    val t = p.toFloat() / (pickets + 1)
                    val kx = x0 + (i + t) * dx; val kz = z0 + (i + t) * dz
                    val ky = m.gy(kx, kz) + 1.18f
                    m.addCylinder(MatId.CANVAS_COLOR, kx, ky, kz, 0.032f, 0.028f, 0.84f, 6, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON, capTop = false)
                    m.addCylinder(MatId.CANVAS_COLOR, kx, ky + 0.84f, kz, 0.048f, 0.006f, 0.18f, 6, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD, capTop = false)
                }
            }
        }
        // Split North Wall leaving the 10.4m North Triumphal Rally Gate wide open
        addAshlarPalisadeWall(-23.8f, -18.8f, -5.2f, -18.8f, 5)
        addAshlarPalisadeWall(  5.2f, -18.8f, 23.8f, -18.8f, 5)
        addAshlarPalisadeWall(-23.8f,  18.8f, 23.8f,  18.8f, 12)
        addAshlarPalisadeWall(-23.8f, -18.8f, -23.8f, 18.8f, 9)
        addAshlarPalisadeWall( 23.8f, -18.8f,  23.8f, 18.8f, 9)

        // 4 Octagonal Corner Ashlar Watch-Brazier Bastions with Corbeled Cornices & Forged Cauldrons!
        for (cx in floatArrayOf(-23.8f, 23.8f)) {
            for (cz in floatArrayOf(-18.8f, 18.8f)) {
                val by = m.gy(cx, cz) - 0.14f
                m.addCylinder(MatId.STONE_LIGHT, cx, by, cz, 1.48f, 1.24f, 0.72f, 8, 0.84f, 0.82f, 0.78f, CustomWorldMat.FORTRESS_PLINTH)
                m.addCylinder(MatId.STONE_LIGHT, cx, by + 0.72f, cz, 1.18f, 1.12f, 1.75f, 8, 0.92f, 0.90f, 0.85f, CustomWorldMat.FORTRESS_ASHLAR)
                // Stepped limestone machicolation cornice & dark slate crown cap
                m.addCylinder(MatId.STONE_LIGHT, cx, by + 2.47f, cz, 1.16f, 1.38f, 0.26f, 8, 0.95f, 0.93f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
                m.addCylinder(MatId.ROOF_SLATE, cx, by + 2.73f, cz, 1.42f, 1.32f, 0.22f, 8, 0.74f, 0.76f, 0.82f, CustomWorldMat.PALACE_MANSARD)
                m.addForgedBrazier(cx, by + 2.95f, cz, 1.25f)
                m.addShadowBlob(cx + 0.45f, cz + 0.45f, 1.85f, 1.85f)
            }
        }
    }

    private fun buildNorthTriumphalGate(m: RallyMeshBuilder) {
        val gz = -18.8f
        val gY = max(m.gy(-5.2f, gz), m.gy(5.2f, gz)) - 0.14f

        // Twin Monumental Roman-Baroque Triumphal Gate Piers (lx = ±5.2)
        for (sx in floatArrayOf(-5.2f, 5.2f)) {
            // Battered granite plinth + dressed ashlar shaft + carved molding belt + recessed arched sentry niche
            m.addTaperedBox(MatId.STONE_LIGHT, sx, gY, gz, 2.75f, 2.75f, 2.32f, 2.32f, 0.88f, 0.84f, 0.82f, 0.78f, 0.48f, CustomWorldMat.FORTRESS_PLINTH)
            m.addBox(MatId.STONE_LIGHT, sx, gY + 0.88f, gz, 2.18f, 4.45f, 2.18f, 0.92f, 0.90f, 0.85f, 0.46f, CustomWorldMat.FORTRESS_ASHLAR)
            // 4 Carved Limestone Corner Pilasters framing each gate pier
            for (px in floatArrayOf(-0.98f, 0.98f)) {
                for (pz in floatArrayOf(-0.98f, 0.98f)) {
                    m.addBox(MatId.STONE_LIGHT, sx + px, gY + 0.88f, gz + pz, 0.36f, 4.45f, 0.36f, 0.96f, 0.94f, 0.89f, 0.52f, CustomWorldMat.PALACE_LIMESTONE)
                    m.addBox(MatId.STONE_LIGHT, sx + px, gY + 5.10f, gz + pz, 0.46f, 0.26f, 0.46f, 0.98f, 0.96f, 0.91f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
            // Recessed arched guard lantern niche on front (-Z) face with glowing iron lantern!
            m.addBox(MatId.STONE_LIGHT, sx, gY + 1.55f, gz - 1.07f, 0.84f, 1.85f, 0.12f, 0.58f, 0.56f, 0.53f, 0.55f, CustomWorldMat.FORTRESS_PLINTH)
            m.addBox(MatId.STONE_LIGHT, sx, gY + 1.44f, gz - 1.15f, 1.06f, 0.14f, 0.24f, 0.96f, 0.94f, 0.89f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.CANVAS_COLOR, sx, gY + 2.42f, gz - 1.18f, 0.12f, 0.14f, 0.24f, 6, 1.18f, 0.84f, 0.32f, CustomWorldMat.SMELTER_MOLTEN)
            m.addCylinder(MatId.CANVAS_COLOR, sx, gY + 2.66f, gz - 1.18f, 0.18f, 0.04f, 0.12f, 6, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON)

            // Stepped Entablature Cornice & Tapered Slate Mansard Spire Turret (PALACE_MANSARD)
            m.addTaperedBox(MatId.STONE_LIGHT, sx, gY + 5.33f, gz, 2.26f, 2.26f, 2.64f, 2.64f, 0.42f, 0.96f, 0.94f, 0.89f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
            m.addTaperedBox(MatId.ROOF_SLATE, sx, gY + 5.75f, gz, 2.38f, 2.38f, 0.96f, 0.96f, 1.45f, 0.78f, 0.81f, 0.88f, 0.52f, CustomWorldMat.PALACE_MANSARD)
            m.addBox(MatId.CANVAS_COLOR, sx, gY + 7.18f, gz, 1.08f, 0.14f, 1.08f, 0.98f, 0.82f, 0.28f, 0.6f, CustomWorldMat.PALACE_GOLD)

            // Scrolled Stone Corbel & Blazing Wrought-Iron Gate Signal Cauldron
            val bx = sx + (if (sx < 0) -1.25f else 1.25f)
            m.addTaperedBox(MatId.STONE_LIGHT, bx, gY + 2.55f, gz - 1.18f, 0.42f, 0.46f, 0.76f, 0.78f, 0.52f, 0.93f, 0.91f, 0.86f, 0.52f, CustomWorldMat.PALACE_LIMESTONE)
            m.addForgedBrazier(bx, gY + 3.07f, gz - 1.18f, 0.98f)
            // Tall crimson-and-gold standards crowning both gate turrets
            m.addHeraldicFlagpole(sx, gz, 4.1f, 2.15f, 0.98f, 0.78f, 0.15f, 0.16f, 0.98f, 0.82f, 0.28f, dirX = if (sx < 0) -1f else 1f, dirZ = 0.25f)
        }

        // TRUE 14-SEGMENT SEMICIRCULAR STONE VOUSSOIR ARCH + EXACT CURVED ASHLAR SPANDRELS!
        val archSpringY = gY + 1.85f
        m.addStoneVoussoirArch(0f, archSpringY, gz, innerR = 3.85f, outerR = 4.55f, depth = 1.65f, segments = 14, spandrelTopY = gY + 6.38f)
        m.addBox(MatId.STONE_LIGHT, 0f, gY + 6.22f, gz, 10.6f, 0.58f, 1.86f, 0.95f, 0.93f, 0.88f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
        // Pitched Terracotta & Gold-Crested Gate Canopy Roof spanning between the two turrets!
        m.addTaperedBox(MatId.ROOF_TERRACOTTA, 0f, gY + 6.80f, gz, 11.4f, 2.15f, 9.8f, 0.24f, 1.05f, 0.92f, 0.80f, 0.72f, 0.55f)
        m.addBox(MatId.CANVAS_COLOR, 0f, gY + 7.82f, gz, 9.9f, 0.14f, 0.22f, 0.98f, 0.82f, 0.28f, 0.6f, CustomWorldMat.PALACE_GOLD)

        // Sculpted 3D Imperial Coat-of-Arms & Crossed Forged-Steel Broadswords on both Front & Back Facades!
        for (sz in floatArrayOf(gz - 0.96f, gz + 0.96f)) {
            val outSign = if (sz < gz) -1f else 1f
            // Full-detail crossed broadswords (steel blades + brass crossguards + leather grips + gold pommels)
            for (dir in floatArrayOf(-1f, 1f)) {
                m.addBeam(MatId.CANVAS_COLOR, -1.42f * dir, gY + 5.25f, sz, 1.42f * dir, gY + 7.15f, sz, 0.08f, 0.032f, 6, 0.80f, 0.84f, 0.90f, CustomWorldMat.SMELTER_IRON, capEnds = true)
                m.addBeam(MatId.CANVAS_COLOR, -1.05f * dir - 0.25f, gY + 5.65f + 0.22f, sz, -1.05f * dir + 0.25f, gY + 5.65f - 0.22f, sz, 0.055f, 0.055f, 6, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
                m.addSphere(MatId.CANVAS_COLOR, -1.48f * dir, gY + 5.20f, sz, 0.11f, 0.11f, 0.11f, 4, 7, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
            // Layered beveled Heraldic Shield (Gold frame -> Deep Crimson field -> Embossed Imperial Gold Crest)
            m.addTaperedBox(MatId.CANVAS_COLOR, 0f, gY + 5.42f, sz + outSign * 0.08f, 0.86f, 0.18f, 1.48f, 0.20f, 1.56f, 0.98f, 0.82f, 0.28f, 0.6f, CustomWorldMat.PALACE_GOLD)
            m.addTaperedBox(MatId.CANVAS_COLOR, 0f, gY + 5.54f, sz + outSign * 0.14f, 0.68f, 0.14f, 1.24f, 0.16f, 1.32f, 0.78f, 0.15f, 0.15f, 0.6f, CustomWorldMat.MARKET_AWNING)
            m.addSphere(MatId.CANVAS_COLOR, 0f, gY + 6.24f, sz + outSign * 0.22f, 0.34f, 0.42f, 0.12f, 5, 8, 1.00f, 0.85f, 0.30f, CustomWorldMat.PALACE_GOLD)
        }
        m.addShadowBlob(0f, -18.2f, 7.2f, 2.8f)
    }

    private fun buildMarshalsCommandDais(m: RallyMeshBuilder) {
        val dX = 0f; val dZ = 13.4f
        val dY = m.gy(dX, dZ) - 0.14f
        val dW = 12.8f; val dD = 7.0f

        // 3-Tier Cut-Stone Ceremonial Terrace (FORTRESS_PLINTH -> FORTRESS_ASHLAR -> PALACE_LIMESTONE bullnose deck)
        m.addBox(MatId.STONE_LIGHT, dX, dY, dZ, dW + 1.45f, 0.32f, dD + 1.45f, 0.84f, 0.82f, 0.78f, 0.48f, CustomWorldMat.FORTRESS_PLINTH)
        m.addBox(MatId.STONE_LIGHT, dX, dY + 0.32f, dZ, dW + 0.72f, 0.32f, dD + 0.72f, 0.90f, 0.88f, 0.83f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, dX, dY + 0.64f, dZ, dW, 0.30f, dD, 0.95f, 0.93f, 0.88f, 0.48f, CustomWorldMat.PALACE_LIMESTONE)
        val deckY = dY + 0.94f

        // Plush Woven Crimson Royal Carpet Runner with Gilded Brocade Borders & Brass Stair-Rods!
        val carpetSteps = arrayOf(
            floatArrayOf(dY + 0.32f, dZ - dD * 0.5f - 0.36f, 0.78f),
            floatArrayOf(dY + 0.64f, dZ - dD * 0.5f - 0.16f, 0.52f),
            floatArrayOf(deckY + 0.01f, dZ, dD - 0.32f)
        )
        for (st in carpetSteps) {
            m.addBox(MatId.CANVAS_COLOR, dX, st[0], st[1], 3.36f, 0.036f, st[2], 0.96f, 0.80f, 0.28f, 0.6f, CustomWorldMat.PALACE_GOLD)
            m.addBox(MatId.CANVAS_COLOR, dX, st[0] + 0.014f, st[1], 2.94f, 0.036f, st[2] - 0.04f, 0.78f, 0.14f, 0.16f, 0.7f, CustomWorldMat.MARKET_AWNING)
        }
        for (sr in arrayOf(dY + 0.35f to dZ - dD * 0.5f - 0.36f, dY + 0.67f to dZ - dD * 0.5f - 0.02f)) {
            m.addBeam(MatId.CANVAS_COLOR, -1.68f, sr.first, sr.second, 1.68f, sr.first, sr.second, 0.028f, 0.028f, 6, 0.98f, 0.84f, 0.30f, CustomWorldMat.PALACE_GOLD)
        }

        // Carved Stone Front Balustrade Wings & Ceremonial Pedestals with Forged Fire Cauldrons & Gilded Orbs
        val frontZ = dZ - dD * 0.5f + 0.38f
        for (side in floatArrayOf(-1f, 1f)) {
            val xStart = side * 3.15f; val xEnd = side * 6.05f
            val xMid = (xStart + xEnd) * 0.5f
            m.addBox(MatId.STONE_LIGHT, xMid, deckY, frontZ, 2.90f, 0.16f, 0.42f, 0.92f, 0.90f, 0.85f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, xMid, deckY + 0.84f, frontZ, 2.95f, 0.14f, 0.46f, 0.96f, 0.94f, 0.89f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            for (b in 0..4) {
                val bx = xStart + (xEnd - xStart) * (b + 0.5f) / 5f
                m.addCylinder(MatId.STONE_LIGHT, bx, deckY + 0.16f, frontZ, 0.085f, 0.072f, 0.68f, 8, 0.94f, 0.92f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }
        for (sx in floatArrayOf(-2.85f, 2.85f, -6.15f, 6.15f)) {
            m.addBox(MatId.STONE_LIGHT, sx, deckY, frontZ, 0.86f, 1.08f, 0.86f, 0.93f, 0.91f, 0.86f, 0.50f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, sx, deckY + 1.08f, frontZ, 0.98f, 0.14f, 0.98f, 0.96f, 0.94f, 0.89f, 0.52f, CustomWorldMat.PALACE_LIMESTONE)
            if (abs(sx) > 4.5f) {
                m.addForgedBrazier(sx, deckY + 1.22f, frontZ, 1.05f)
            } else {
                m.addCylinder(MatId.CANVAS_COLOR, sx, deckY + 1.22f, frontZ, 0.20f, 0.12f, 0.16f, 8, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
                m.addSphere(MatId.CANVAS_COLOR, sx, deckY + 1.54f, frontZ, 0.26f, 0.26f, 0.26f, 6, 10, 1.00f, 0.85f, 0.30f, CustomWorldMat.PALACE_GOLD)
            }
        }

        // Cathedral-Grade Open-Front Imperial Pavilion (8 Fluted Oak Columns, Gilded Capitals, Knee-Braces & Catenary Roof!)
        val pW = 10.8f; val pD = 5.5f; val pH = 3.65f; val pRidgeH = 2.65f
        val pHW = pW * 0.5f; val pHD = pD * 0.5f
        for (px in floatArrayOf(-pHW, -pHW * 0.36f, pHW * 0.36f, pHW)) {
            for (pz in floatArrayOf(dZ - pHD, dZ + pHD)) {
                m.addCylinder(MatId.STONE_LIGHT, px, deckY, pz, 0.24f, 0.19f, 0.26f, 10, 0.94f, 0.92f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
                m.addCylinder(MatId.TIMBER_DARK, px, deckY + 0.26f, pz, 0.135f, 0.115f, pH - 0.26f, 10, 0.86f, 0.76f, 0.62f)
                m.addCylinder(MatId.CANVAS_COLOR, px, deckY + pH - 0.30f, pz, 0.18f, 0.21f, 0.28f, 10, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
        }
        // Timber eaves ring beams & decorative corner knee-braces
        m.addBox(MatId.TIMBER_DARK, 0f, deckY + pH - 0.14f, dZ - pHD, pW + 0.24f, 0.18f, 0.22f, 0.82f, 0.72f, 0.58f)
        m.addBox(MatId.TIMBER_DARK, 0f, deckY + pH - 0.14f, dZ + pHD, pW + 0.24f, 0.18f, 0.22f, 0.82f, 0.72f, 0.58f)
        for (px in floatArrayOf(-pHW, pHW)) {
            m.addBeam(MatId.TIMBER_DARK, px, deckY + pH - 0.82f, dZ - pHD, px + (if (px < 0) 0.72f else -0.72f), deckY + pH - 0.12f, dZ - pHD, 0.06f)
        }

        // Corrugated/Pleated Royal Crimson Velvet Backdrop & Side Curtains with Gold Silk Tiebacks!
        val backPleats = 16
        for (i in 0 until backPleats) {
            val t0 = i.toFloat() / backPleats; val t1 = (i + 1).toFloat() / backPleats
            val x0 = -pHW + pW * t0; val x1 = -pHW + pW * t1
            val wave0 = if (i % 2 == 0) 0.09f else -0.09f
            val wave1 = if ((i + 1) % 2 == 0) 0.09f else -0.09f
            val sh = 0.92f + 0.08f * (i % 2)
            m.addDoubleSidedQuad(MatId.CANVAS_COLOR, x0, deckY, dZ + pHD + wave0, x1, deckY, dZ + pHD + wave1, x1, deckY + pH, dZ + pHD + wave1, x0, deckY + pH, dZ + pHD + wave0, 0.70f * sh, 0.14f * sh, 0.16f * sh, CustomWorldMat.MARKET_AWNING, aoBot = 0.78f)
        }
        // Parted & pleated side curtains tied back with gilded cords
        for (side in floatArrayOf(-1f, 1f)) {
            val sx = side * pHW
            m.addDoubleSidedQuad(MatId.CANVAS_COLOR, sx, deckY, dZ + pHD, sx, deckY, dZ + pHD - 2.65f, sx, deckY + pH, dZ + pHD - 2.65f, sx, deckY + pH, dZ + pHD, 0.74f, 0.15f, 0.17f, CustomWorldMat.MARKET_AWNING, aoBot = 0.80f)
            m.addCylinder(MatId.CANVAS_COLOR, sx, deckY + 1.38f, dZ + pHD - 2.58f, 0.16f, 0.16f, 0.12f, 8, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }

        // CATENARY-CURVED 8-STRIPE CRIMSON & IVORY ROYAL PAVILION ROOF (4 subdivisions per slope!)
        val eaveY = deckY + pH; val topY = eaveY + pRidgeH
        val rHalf = 2.75f
        val roofStripes = 8
        val catSegs = 4
        for (i in 0 until roofStripes) {
            val t0 = i.toFloat() / roofStripes; val t1 = (i + 1).toFloat() / roofStripes
            val x0e = -pHW - 0.52f + (pW + 1.04f) * t0; val x1e = -pHW - 0.52f + (pW + 1.04f) * t1
            val rx0 = -rHalf + rHalf * 2f * t0; val rx1 = -rHalf + rHalf * 2f * t1
            val isRed = (i % 2 == 0)
            val rr = if (isRed) 0.78f else 0.96f
            val rg = if (isRed) 0.15f else 0.93f
            val rb = if (isRed) 0.16f else 0.85f
            for (k in 0 until catSegs) {
                val u0 = k.toFloat() / catSegs; val u1 = (k + 1).toFloat() / catSegs
                val sag0 = sin(u0 * PI.toFloat()) * 0.28f
                val sag1 = sin(u1 * PI.toFloat()) * 0.28f
                val xa0 = x0e + (rx0 - x0e) * u0; val xb0 = x1e + (rx1 - x1e) * u0
                val xa1 = x0e + (rx0 - x0e) * u1; val xb1 = x1e + (rx1 - x1e) * u1
                val yA = (eaveY - 0.14f) + (topY - eaveY + 0.14f) * u0 - sag0
                val yB = (eaveY - 0.14f) + (topY - eaveY + 0.14f) * u1 - sag1
                val zFrontA = (dZ - pHD - 0.52f) + (pHD + 0.52f) * u0
                val zFrontB = (dZ - pHD - 0.52f) + (pHD + 0.52f) * u1
                val zBackA = (dZ + pHD + 0.52f) - (pHD + 0.52f) * u0
                val zBackB = (dZ + pHD + 0.52f) - (pHD + 0.52f) * u1
                m.addDoubleSidedQuad(MatId.CANVAS_COLOR, xb0, yA, zFrontA, xa0, yA, zFrontA, xa1, yB, zFrontB, xb1, yB, zFrontB, rr, rg, rb, CustomWorldMat.MARKET_AWNING)
                m.addDoubleSidedQuad(MatId.CANVAS_COLOR, xa0, yA, zBackA, xb0, yA, zBackA, xb1, yB, zBackB, xa1, yB, zBackB, rr * 0.88f, rg * 0.88f, rb * 0.88f, CustomWorldMat.MARKET_AWNING)
            }
            // Scalloped gold-fringed valance skirt across the front & back eaves!
            for (vz in floatArrayOf(dZ - pHD - 0.44f, dZ + pHD + 0.44f)) {
                m.addBox(MatId.CANVAS_COLOR, (x0e + x1e) * 0.5f, eaveY - 0.52f, vz, (x1e - x0e) * 0.95f, 0.40f, 0.09f, rr, rg, rb, 0.6f, CustomWorldMat.MARKET_AWNING)
                m.addBox(MatId.CANVAS_COLOR, (x0e + x1e) * 0.5f, eaveY - 0.59f, vz, (x1e - x0e) * 0.95f, 0.09f, 0.11f, 0.98f, 0.82f, 0.28f, 0.6f, CustomWorldMat.PALACE_GOLD)
            }
        }
        // Catenary-curved Left & Right hipped roof slopes
        for (k in 0 until catSegs) {
            val u0 = k.toFloat() / catSegs; val u1 = (k + 1).toFloat() / catSegs
            val sag0 = sin(u0 * PI.toFloat()) * 0.26f; val sag1 = sin(u1 * PI.toFloat()) * 0.26f
            val yA = (eaveY - 0.14f) + (topY - eaveY + 0.14f) * u0 - sag0
            val yB = (eaveY - 0.14f) + (topY - eaveY + 0.14f) * u1 - sag1
            val xLA = (-pHW - 0.52f) + (-rHalf - (-pHW - 0.52f)) * u0; val xLB = (-pHW - 0.52f) + (-rHalf - (-pHW - 0.52f)) * u1
            val xRA = ( pHW + 0.52f) + ( rHalf - ( pHW + 0.52f)) * u0; val xRB = ( pHW + 0.52f) + ( rHalf - ( pHW + 0.52f)) * u1
            val zFA = (dZ - pHD - 0.52f) + (pHD + 0.52f) * u0; val zFB = (dZ - pHD - 0.52f) + (pHD + 0.52f) * u1
            val zBA = (dZ + pHD + 0.52f) - (pHD + 0.52f) * u0; val zBB = (dZ + pHD + 0.52f) - (pHD + 0.52f) * u1
            m.addDoubleSidedQuad(MatId.CANVAS_COLOR, xLA, yA, zFA, xLA, yA, zBA, xLB, yB, zBB, xLB, yB, zFB, 0.76f, 0.15f, 0.16f, CustomWorldMat.MARKET_AWNING)
            m.addDoubleSidedQuad(MatId.CANVAS_COLOR, xRA, yA, zBA, xRA, yA, zFA, xRB, yB, zFB, xRB, yB, zBB, 0.76f, 0.15f, 0.16f, CustomWorldMat.MARKET_AWNING)
        }
        // Gilded Ridge Beam, Twin Finial Spires & Miniature Pavilion Pennants!
        m.addBox(MatId.CANVAS_COLOR, 0f, topY - 0.06f, dZ, rHalf * 2.08f, 0.20f, 0.20f, 0.98f, 0.82f, 0.28f, 0.6f, CustomWorldMat.PALACE_GOLD)
        for (fx in floatArrayOf(-rHalf, rHalf)) {
            m.addCylinder(MatId.CANVAS_COLOR, fx, topY, dZ, 0.08f, 0.018f, 1.35f, 8, 0.98f, 0.84f, 0.30f, CustomWorldMat.PALACE_GOLD)
            m.addSphere(MatId.CANVAS_COLOR, fx, topY + 0.30f, dZ, 0.24f, 0.24f, 0.24f, 6, 10, 1.00f, 0.86f, 0.32f, CustomWorldMat.PALACE_GOLD)
            m.addDoubleSidedQuad(MatId.CANVAS_COLOR, fx, topY + 0.85f, dZ, fx + 0.95f, topY + 0.98f, dZ + 0.18f, fx + 0.95f, topY + 1.18f, dZ + 0.18f, fx, topY + 1.24f, dZ, 0.82f, 0.16f, 0.16f, CustomWorldMat.MARKET_AWNING)
        }

        // MUSEUM-GRADE INTERIOR COMMAND FURNITURE (War-Map Table, Marshal Throne & Twin Signal Kettledrums!)
        val tZ = dZ - 0.35f
        for (lx in floatArrayOf(-1.32f, 1.32f)) {
            for (lz in floatArrayOf(-0.68f, 0.68f)) {
                m.addCylinder(MatId.TIMBER_DARK, lx, deckY, tZ + lz, 0.12f, 0.09f, 0.88f, 8, 0.76f, 0.62f, 0.46f)
            }
            m.addBox(MatId.TIMBER_DARK, lx, deckY + 0.22f, tZ, 0.14f, 0.12f, 1.48f, 0.74f, 0.60f, 0.44f)
        }
        m.addBox(MatId.TIMBER_DARK, 0f, deckY + 0.22f, tZ, 2.75f, 0.12f, 0.14f, 0.74f, 0.60f, 0.44f)
        m.addBox(MatId.TIMBER_BARN, 0f, deckY + 0.88f, tZ, 3.52f, 0.13f, 2.10f, 0.88f, 0.74f, 0.54f)
        // Unrolled Parchment Campaign Map with Brass Corner Paperweights & Miniature Colored Regiment Blocks!
        m.addBox(MatId.CANVAS_COLOR, 0f, deckY + 1.01f, tZ, 2.82f, 0.036f, 1.52f, 0.96f, 0.91f, 0.77f, 0.6f, CustomWorldMat.MARKET_AWNING)
        for (wx in floatArrayOf(-1.32f, 1.32f)) {
            for (wz in floatArrayOf(-0.68f, 0.68f)) {
                m.addCylinder(MatId.CANVAS_COLOR, wx, deckY + 1.04f, tZ + wz, 0.06f, 0.05f, 0.07f, 6, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
        }
        m.addBox(MatId.CANVAS_COLOR, -0.68f, deckY + 1.045f, tZ - 0.24f, 0.36f, 0.14f, 0.22f, 0.82f, 0.17f, 0.16f)
        m.addBox(MatId.CANVAS_COLOR,  0.12f, deckY + 1.045f, tZ - 0.28f, 0.38f, 0.14f, 0.20f, 0.18f, 0.42f, 0.82f)
        m.addBox(MatId.CANVAS_COLOR,  0.74f, deckY + 1.045f, tZ + 0.20f, 0.34f, 0.14f, 0.24f, 0.18f, 0.60f, 0.28f)
        m.addBox(MatId.CANVAS_COLOR, -0.32f, deckY + 1.045f, tZ + 0.28f, 0.36f, 0.14f, 0.22f, 0.96f, 0.80f, 0.26f, 0.6f, CustomWorldMat.PALACE_GOLD)
        // Carved Marshal's Velvet Throne-Chair behind table
        m.addBox(MatId.TIMBER_DARK, 0f, deckY, dZ + 1.52f, 0.98f, 0.56f, 0.86f, 0.78f, 0.64f, 0.48f)
        m.addBox(MatId.CANVAS_COLOR, 0f, deckY + 0.56f, dZ + 1.52f, 0.86f, 0.11f, 0.76f, 0.78f, 0.14f, 0.16f, 0.6f, CustomWorldMat.MARKET_AWNING)
        m.addBox(MatId.TIMBER_DARK, 0f, deckY + 0.56f, dZ + 1.88f, 0.98f, 1.42f, 0.15f, 0.78f, 0.64f, 0.48f)
        m.addBox(MatId.CANVAS_COLOR, 0f, deckY + 0.72f, dZ + 1.81f, 0.74f, 1.08f, 0.08f, 0.76f, 0.14f, 0.16f, 0.6f, CustomWorldMat.MARKET_AWNING)
        for (cx in floatArrayOf(-0.46f, 0.46f)) {
            m.addSphere(MatId.CANVAS_COLOR, cx, deckY + 2.04f, dZ + 1.88f, 0.09f, 0.09f, 0.09f, 4, 7, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }
        // Twin Ceremonial Hammered-Copper Signal Kettledrums (left & right of dais!)
        for (drX in floatArrayOf(-4.25f, 4.25f)) {
            val drZ = dZ - 1.12f
            m.addBeam(MatId.TIMBER_DARK, drX - 0.44f, deckY, drZ - 0.36f, drX + 0.44f, deckY + 1.02f, drZ + 0.36f, 0.044f)
            m.addBeam(MatId.TIMBER_DARK, drX + 0.44f, deckY, drZ - 0.36f, drX - 0.44f, deckY + 1.02f, drZ + 0.36f, 0.044f)
            m.addCylinder(MatId.CANVAS_COLOR, drX, deckY + 0.56f, drZ, 0.32f, 0.48f, 0.56f, 14, 0.90f, 0.62f, 0.26f, CustomWorldMat.PALACE_GOLD)
            m.addCylinder(MatId.CANVAS_COLOR, drX, deckY + 1.04f, drZ, 0.50f, 0.50f, 0.10f, 14, 0.78f, 0.16f, 0.16f, CustomWorldMat.MARKET_AWNING)
            m.addCylinder(MatId.CANVAS_COLOR, drX, deckY + 1.14f, drZ, 0.48f, 0.48f, 0.045f, 14, 0.97f, 0.92f, 0.80f)
            // Crossed oak drumsticks resting atop the taut calfskin drumhead
            m.addBeam(MatId.TIMBER_BARN, drX - 0.28f, deckY + 1.21f, drZ - 0.20f, drX + 0.26f, deckY + 1.21f, drZ + 0.22f, 0.022f, 0.018f, 5)
            m.addBeam(MatId.TIMBER_BARN, drX + 0.28f, deckY + 1.21f, drZ - 0.20f, drX - 0.26f, deckY + 1.21f, drZ + 0.22f, 0.022f, 0.018f, 5)
        }
        m.addShadowBlob(dX + 0.6f, dZ + 0.5f, 7.9f, 5.1f)

        // Monumental 12.2m Imperial Rally Standard Mast + 4 Division Guidon Standards behind the Dais!
        m.addHeraldicFlagpole(0f, 17.5f, 10.8f, 4.6f, 2.15f, 0.78f, 0.14f, 0.16f, 0.98f, 0.84f, 0.28f, dirX = 1.0f, dirZ = 0.22f, hasPlinth = true)
        m.addHeraldicFlagpole(-8.4f, 16.4f, 7.0f, 2.6f, 1.15f, 0.80f, 0.17f, 0.16f, 0.98f, 0.82f, 0.28f, dirX = 0.95f, dirZ = 0.28f)
        m.addHeraldicFlagpole(-5.4f, 17.1f, 7.6f, 2.7f, 1.20f, 0.17f, 0.39f, 0.78f, 0.98f, 0.82f, 0.28f, dirX = 0.95f, dirZ = 0.25f)
        m.addHeraldicFlagpole( 5.4f, 17.1f, 7.6f, 2.7f, 1.20f, 0.18f, 0.58f, 0.28f, 0.98f, 0.82f, 0.28f, dirX = 0.95f, dirZ = 0.25f)
        m.addHeraldicFlagpole( 8.4f, 16.4f, 7.0f, 2.6f, 1.15f, 0.68f, 0.16f, 0.30f, 0.98f, 0.82f, 0.28f, dirX = 0.95f, dirZ = 0.28f)
    }

    private fun buildCoveredSupplyWagon(m: RallyMeshBuilder, wx: Float, wz: Float) {
        val wy = m.gy(wx, wz)
        // 4 12-Spoke Iron-Rimmed Cambered Wheels + Forged-Iron Axles & Reach Pole
        for (axZ in floatArrayOf(wz - 1.58f, wz + 1.58f)) {
            m.addBeam(MatId.CANVAS_COLOR, wx - 1.28f, wy + 0.58f, axZ, wx + 1.28f, wy + 0.58f, axZ, 0.075f, 0.075f, 8, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON)
            m.addDetailedSpokedWheel(wx - 1.20f, wy + 0.58f, axZ, 0.58f, 0.15f, 12)
            m.addDetailedSpokedWheel(wx + 1.20f, wy + 0.58f, axZ, 0.58f, 0.15f, 12)
        }
        m.addBeam(MatId.TIMBER_DARK, wx, wy + 0.62f, wz - 1.65f, wx, wy + 0.62f, wz + 1.65f, 0.08f, 0.08f, 6)
        // Planked Oak Wagon Bed, Framed Side Rails & Vertical Forged-Iron Strapping
        m.addBox(MatId.TIMBER_BARN, wx, wy + 0.76f, wz, 2.08f, 0.22f, 4.52f, 0.86f, 0.74f, 0.56f)
        m.addBox(MatId.TIMBER_DARK, wx - 0.98f, wy + 0.98f, wz, 0.14f, 0.70f, 4.46f, 0.84f, 0.72f, 0.56f)
        m.addBox(MatId.TIMBER_DARK, wx + 0.98f, wy + 0.98f, wz, 0.14f, 0.70f, 4.46f, 0.84f, 0.72f, 0.56f)
        m.addBox(MatId.TIMBER_DARK, wx, wy + 0.98f, wz + 2.18f, 2.06f, 0.70f, 0.14f, 0.84f, 0.72f, 0.56f)
        for (sz in floatArrayOf(wz - 1.9f, wz - 0.6f, wz + 0.7f, wz + 2.0f)) {
            for (sx in floatArrayOf(wx - 1.04f, wx + 1.04f)) {
                m.addBox(MatId.CANVAS_COLOR, sx, wy + 0.94f, sz, 0.05f, 0.76f, 0.10f, 0.34f, 0.36f, 0.40f, 0.6f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Driver's Cushioned Bench, Sloped Footplate, Hanging Glowing Brass Coach Lantern & Draft Shafts
        m.addBox(MatId.TIMBER_BARN, wx, wy + 1.20f, wz - 1.98f, 1.94f, 0.14f, 0.54f, 0.88f, 0.76f, 0.58f)
        m.addBox(MatId.CANVAS_COLOR, wx, wy + 1.34f, wz - 1.98f, 1.78f, 0.09f, 0.44f, 0.56f, 0.32f, 0.20f, 0.6f, CustomWorldMat.MARKET_AWNING)
        m.addCylinder(MatId.CANVAS_COLOR, wx - 1.12f, wy + 1.54f, wz - 1.95f, 0.10f, 0.12f, 0.22f, 6, 1.18f, 0.86f, 0.32f, CustomWorldMat.SMELTER_MOLTEN)
        m.addCylinder(MatId.CANVAS_COLOR, wx - 1.12f, wy + 1.76f, wz - 1.95f, 0.15f, 0.04f, 0.10f, 6, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        for (sx in floatArrayOf(-0.62f, 0.62f)) {
            m.addBeam(MatId.TIMBER_DARK, wx + sx, wy + 0.80f, wz - 2.18f, wx + sx, wy + 0.24f, wz - 4.05f, 0.058f, 0.045f, 6)
        }
        // 12-Segment Ribbed Woven-Canvas Tilt Cover (MARKET_AWNING PBR) with Wooden Hoop Ribs!
        val archSegs = 12
        val archR = 1.10f
        val archBaseY = wy + 1.58f
        val tiltBays = 4
        val zStart = wz - 1.72f; val zEnd = wz + 2.22f
        val bayLen = (zEnd - zStart) / tiltBays
        for (bay in 0 until tiltBays) {
            val zb0 = zStart + bay * bayLen
            val zb1 = zb0 + bayLen
            val zbMid = (zb0 + zb1) * 0.5f
            for (i in 0 until archSegs) {
                val a0 = i.toFloat() / archSegs * PI.toFloat()
                val a1 = (i + 1).toFloat() / archSegs * PI.toFloat()
                val x0 = wx + cos(a0) * archR; val y0 = archBaseY + sin(a0) * 1.22f
                val x1 = wx + cos(a1) * archR; val y1 = archBaseY + sin(a1) * 1.22f
                // Subtle inward taut fabric dip midway between wooden bows!
                val xm0 = wx + cos(a0) * (archR - 0.05f); val ym0 = archBaseY + sin(a0) * 1.17f
                val xm1 = wx + cos(a1) * (archR - 0.05f); val ym1 = archBaseY + sin(a1) * 1.17f
                val sh = 0.86f + 0.15f * sin((a0 + a1) * 0.5f)
                m.addDoubleSidedQuad(MatId.CANVAS_COLOR, x0, y0, zb0, xm0, ym0, zbMid, xm1, ym1, zbMid, x1, y1, zb0, 0.95f * sh, 0.91f * sh, 0.81f * sh, CustomWorldMat.MARKET_AWNING)
                m.addDoubleSidedQuad(MatId.CANVAS_COLOR, xm0, ym0, zbMid, x0, y0, zb1, x1, y1, zb1, xm1, ym1, zbMid, 0.93f * sh, 0.89f * sh, 0.79f * sh, CustomWorldMat.MARKET_AWNING)
                // Curved exposed hardwood rib hoops at the front & rear arch ends
                if (bay == 0 || bay == tiltBays - 1) {
                    val ribZ = if (bay == 0) zb0 else zb1
                    m.addBeam(MatId.TIMBER_DARK, x0, y0, ribZ, x1, y1, ribZ, 0.036f, 0.036f, 5)
                }
            }
        }
        // Visible bilged oak cargo barrels & ration crate inside the open rear wagon bed
        m.addBandedBarrel(wx - 0.44f, wy + 0.98f, wz + 1.48f, 0.34f, 0.86f)
        m.addBandedBarrel(wx + 0.44f, wy + 0.98f, wz + 1.48f, 0.34f, 0.86f)
        m.addDetailedCrate(wx, wy + 0.98f, wz + 0.42f, 0.92f, 0.76f, 0.92f, 0.08f)
        m.addShadowBlob(wx + 0.45f, wz + 0.35f, 2.4f, 3.4f)
    }

    private fun buildStoneWateringTroughAndHay(m: RallyMeshBuilder, trX: Float, trZ: Float) {
        val trY = m.gy(trX, trZ) - 0.06f
        // True 4-walled hollow carved ashlar stone trough with beveled limestone coping & dark wet floor!
        val outW = 1.62f; val outD = 3.92f; val wallT = 0.24f; val troughH = 0.92f
        m.addBox(MatId.STONE_LIGHT, trX, trY, trZ, outW + 0.14f, 0.20f, outD + 0.14f, 0.84f, 0.82f, 0.78f, 0.50f, CustomWorldMat.FORTRESS_PLINTH)
        // Dark wet basin floor
        m.addBox(MatId.STONE_LIGHT, trX, trY + 0.20f, trZ, outW - wallT * 1.6f, 0.12f, outD - wallT * 1.6f, 0.42f, 0.46f, 0.48f, 0.55f, CustomWorldMat.FORTRESS_PLINTH)
        // Left, Right, North & South carved stone trough walls + chamfered limestone lip
        m.addBox(MatId.STONE_LIGHT, trX - (outW - wallT) * 0.5f, trY + 0.20f, trZ, wallT, troughH - 0.20f, outD, 0.90f, 0.88f, 0.83f, 0.52f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, trX + (outW - wallT) * 0.5f, trY + 0.20f, trZ, wallT, troughH - 0.20f, outD, 0.90f, 0.88f, 0.83f, 0.52f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, trX, trY + 0.20f, trZ - (outD - wallT) * 0.5f, outW, troughH - 0.20f, wallT, 0.90f, 0.88f, 0.83f, 0.52f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, trX, trY + 0.20f, trZ + (outD - wallT) * 0.5f, outW, troughH - 0.20f, wallT, 0.90f, 0.88f, 0.83f, 0.52f, CustomWorldMat.FORTRESS_ASHLAR)
        // Chamfered limestone coping rim along all 4 top edges
        m.addBox(MatId.STONE_LIGHT, trX - (outW - wallT) * 0.5f, trY + troughH, trZ, wallT + 0.08f, 0.09f, outD + 0.08f, 0.96f, 0.94f, 0.89f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, trX + (outW - wallT) * 0.5f, trY + troughH, trZ, wallT + 0.08f, 0.09f, outD + 0.08f, 0.96f, 0.94f, 0.89f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, trX, trY + troughH, trZ - (outD - wallT) * 0.5f, outW + 0.08f, 0.09f, wallT + 0.08f, 0.96f, 0.94f, 0.89f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, trX, trY + troughH, trZ + (outD - wallT) * 0.5f, outW + 0.08f, 0.09f, wallT + 0.08f, 0.96f, 0.94f, 0.89f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        // Shimmering animated water plane nestled inside the carved basin!
        m.addWaterRect(trX - 0.57f, trZ - 1.72f, trX + 0.57f, trZ + 1.72f, trY + 0.84f)

        // Carved Stone Fountain Pump Pillar, Forged-Iron Hand-Pump Lever & Bronze Spout at North end of trough!
        val pZ = trZ - outD * 0.5f - 0.34f
        m.addBox(MatId.STONE_LIGHT, trX, trY, pZ, 0.72f, 1.85f, 0.72f, 0.91f, 0.89f, 0.84f, 0.52f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addTaperedBox(MatId.STONE_LIGHT, trX, trY + 1.85f, pZ, 0.86f, 0.86f, 0.24f, 0.24f, 0.36f, 0.96f, 0.94f, 0.89f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addSphere(MatId.CANVAS_COLOR, trX, trY + 2.30f, pZ, 0.14f, 0.14f, 0.14f, 5, 8, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
        // Bronze spout pipe + forged iron pump handle
        m.addBeam(MatId.CANVAS_COLOR, trX, trY + 1.38f, pZ + 0.28f, trX, trY + 1.30f, pZ + 0.78f, 0.06f, 0.048f, 8, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, trX + 0.32f, trY + 1.48f, pZ, trX + 0.92f, trY + 1.18f, pZ, 0.036f, 0.032f, 6, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON)

        // Authentic Golden THATCH Straw Fodder Bales bound with Dark Hemp Twine & Leaning Pitchfork!
        fun addStrawBale(bx: Float, by: Float, bz: Float, rot: Float) {
            m.addBox(MatId.ROOF_THATCH, bx, by, bz, 1.18f, 0.72f, 0.78f, 0.96f, 0.86f, 0.52f, 0.65f, rotY = rot)
            val cs = cos(rot); val sn = sin(rot)
            for (lx in floatArrayOf(-0.34f, 0.34f)) {
                m.addBox(MatId.TIMBER_DARK, bx + lx * cs, by - 0.01f, bz + lx * sn, 0.045f, 0.74f, 0.81f, 0.52f, 0.42f, 0.28f, 0.5f, rotY = rot)
            }
        }
        addStrawBale(17.55f, trY, 15.65f, 0.18f)
        addStrawBale(18.85f, trY, 16.05f, -0.14f)
        addStrawBale(18.20f, trY + 0.72f, 15.85f, 0.08f)
        // Oak-handled forged-iron pitchfork leaning against the straw stack
        m.addBeam(MatId.TIMBER_BARN, 17.05f, trY + 0.06f, 14.95f, 17.42f, trY + 1.62f, 15.32f, 0.028f, 0.024f, 6)
        m.addBox(MatId.CANVAS_COLOR, 17.05f, trY + 0.22f, 14.95f, 0.32f, 0.04f, 0.04f, 0.36f, 0.38f, 0.42f, 0.6f, CustomWorldMat.SMELTER_IRON)
        m.addShadowBlob(trX + 0.35f, trZ + 0.35f, 1.65f, 2.65f)
    }
}
