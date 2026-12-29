package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class ResearchScientistRole { ASTRONOMER, ALCHEMIST, RESEARCH_STROLLER }

data class ResearchScientistActor(
    val role: ResearchScientistRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val coatR: Float,
    val coatG: Float,
    val coatB: Float,
    val phaseOffset: Float,
    val loopIndex: Int
)

data class ResearchScientistUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

/**
 * Anno 1800 Imperial Royal Science & Invention Research Institute ("아노 연구소")
 * Sited on the NE Royal Academic Boulevard directly east of the University (x = 212, z = -204),
 * strictly inside the Royal Citadel Wall.
 *
 * 100% Distinct Circular-Radial Victorian World's-Fair Science Complex:
 * - Centerpiece 12-Sided Victorian Iron-and-Glass Crystal Pavilion & Revolving Brass Astronomical Observatory
 *   Dome with an open shutter slit and massive 6.4m polished-brass refractor telescope barrel aimed skyward!
 * - West Scientific Terrace showcasing a monumental 5.4m Gilded Brass Armillary Sphere & Planetary Orrery
 *   (3 tilted brass ecliptic rings, central golden Sun, orbiting turquoise Earth & ivory Moon).
 * - East Vaulted Victorian Iron-and-Glass Botanical Conservatory Greenhouse packed with exotic living foliage,
 *   paired with an outdoor Alchemical Copper Alembic Distillation & Colored Glass Retort Bench!
 * - North-East Tall Lattice Iron & Copper-Coiled Electrostatic / Lightning Telemetry Spire!
 * - South-East Octagonal Hydrodynamics Water-Turbine Testing Basin (live water!) & SW Optical Instrument Wagon!
 * - 4 Living Alpha-Cutout Campus Trees & 8 animated white-coated Victorian scientists, astronomers & engineers!
 */
object WorldResearchInstituteBuilder {

    fun buildResearchInstitute(): WorldArsenalMeshData {
        val m = ArsenalMeshBuilder(WorldGeography.RESEARCH_INSTITUTE_X, WorldGeography.RESEARCH_INSTITUTE_Z)
        buildRadialSciencePlazaAndIronFence(m)
        buildCrystalPavilionAndBrassObservatory(m)
        buildBrassArmillaryOrreryTerrace(m)
        buildGlassConservatoryAndAlchemyBench(m)
        buildElectrostaticSpireAndHydrodynamicsBasin(m)
        buildInstrumentWagonAndLivingTrees(m)
        return m.build()
    }

    private fun buildRadialSciencePlazaAndIronFence(m: ArsenalMeshBuilder) {
        val hw = 21.0f
        val hd = 17.0f
        // Cool Victorian slate-gray cobblestone scientific courtyard (visually distinct from University's warm travertine!)
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT,
            -hw, -hd, hw, hd,
            yOffset = 0.05f, uvScale = 0.25f,
            r = 0.78f, g = 0.81f, b = 0.85f,
            custom = CustomWorldMat.MARKET_COBBLESTONE,
            subX = 8, subZ = 6
        )
        // Circular cut-stone astrolabe ring pavement encircling the Central Crystal Observatory
        val cy = m.gy(0f, -3.4f)
        m.addCylinder(MatId.STONE_LIGHT, 0f, cy - 0.04f, -3.4f, 8.8f, 8.7f, 0.16f, 20, 0.86f, 0.87f, 0.89f, CustomWorldMat.FORTRESS_ASHLAR)
        // Radial stone avenues to West Academic Promenade (toward University) & South Main Gate
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT,
            -hw + 0.3f, 7.4f, hw - 0.3f, 10.6f,
            yOffset = 0.085f, uvScale = 0.28f,
            r = 0.85f, g = 0.86f, b = 0.88f,
            custom = CustomWorldMat.FORTRESS_ASHLAR,
            subX = 6, subZ = 2
        )
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT,
            -2.1f, 3.8f, 2.1f, hd - 0.3f,
            yOffset = 0.09f, uvScale = 0.28f,
            r = 0.86f, g = 0.88f, b = 0.90f,
            custom = CustomWorldMat.FORTRESS_ASHLAR,
            subX = 2, subZ = 4
        )

        // Red-brick & riveted dark-iron scientific perimeter enclosure (open at South Gate & West Academic Gate)
        fun addBrickIronFence(x0: Float, z0: Float, x1: Float, z1: Float) {
            val midX = (x0 + x1) * 0.5f; val midZ = (z0 + z1) * 0.5f
            val y = m.gy(midX, midZ)
            val dx = x1 - x0; val dz = z1 - z0
            val len = kotlin.math.sqrt(dx * dx + dz * dz)
            if (len < 0.2f) return
            val isHoriz = kotlin.math.abs(dx) >= kotlin.math.abs(dz)
            val w = if (isHoriz) len else 0.44f
            val d = if (isHoriz) 0.44f else len
            m.addBox(MatId.WALL_BRICK, midX, y - 0.10f, midZ, w, 0.72f, d, 0.74f, 0.38f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
            m.addBox(MatId.CANVAS_COLOR, midX, y + 0.62f, midZ, w + 0.08f, 0.12f, d + 0.08f, 0.26f, 0.29f, 0.34f, 0.7f, CustomWorldMat.SMELTER_IRON)
            val posts = (len / 0.90f).toInt().coerceIn(2, 22)
            for (k in 0..posts) {
                val t = k.toFloat() / posts
                val px = x0 + dx * t; val pz = z0 + dz * t
                val py = m.gy(px, pz)
                m.addCylinder(MatId.CANVAS_COLOR, px, py + 0.72f, pz, 0.022f, 0.018f, 0.94f, 5, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON)
            }
            m.addBeam(MatId.CANVAS_COLOR, x0, m.gy(x0, z0) + 1.56f, z0, x1, m.gy(x1, z1) + 1.56f, z1, 0.032f, 0.032f, 5, 0.86f, 0.70f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }

        addBrickIronFence(-hw + 0.5f, -hd + 0.5f, hw - 0.5f, -hd + 0.5f)
        addBrickIronFence(-hw + 0.5f, hd - 0.5f, -3.5f, hd - 0.5f)
        addBrickIronFence(3.5f, hd - 0.5f, hw - 0.5f, hd - 0.5f)
        addBrickIronFence(-hw + 0.5f, -hd + 0.5f, -hw + 0.5f, 6.6f)
        addBrickIronFence(-hw + 0.5f, 11.4f, -hw + 0.5f, hd - 0.5f)
        addBrickIronFence(hw - 0.5f, -hd + 0.5f, hw - 0.5f, hd - 0.5f)

        // Iron-and-brass Academy Gate Archway on the South Entrance (x = 0, z = +16.5)
        val gz = hd - 0.5f
        val gy = m.gy(0f, gz)
        for (side in floatArrayOf(-3.5f, 3.5f)) {
            m.addBox(MatId.WALL_BRICK, side, gy - 0.14f, gz, 1.24f, 4.10f, 1.24f, 0.76f, 0.40f, 0.30f, 0.5f, CustomWorldMat.SMELTER_BRICK)
            m.addBox(MatId.CANVAS_COLOR, side, gy + 3.96f, gz, 1.44f, 0.24f, 1.44f, 0.26f, 0.29f, 0.34f, 0.7f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(side, gy + 4.24f, gz, scale = 0.88f, warmTint = false)
            // Teal-and-brass Royal Science Institute banners
            m.addBox(MatId.CANVAS_COLOR, side, gy + 1.45f, gz + 0.68f, 0.68f, 1.95f, 0.08f, 0.14f, 0.48f, 0.54f, 0.7f, CustomWorldMat.RALLY_VELVET_DAMASK)
        }
        for (k in 0 until 8) {
            val t0 = k / 8f; val t1 = (k + 1) / 8f
            val x0 = -3.3f + t0 * 6.6f; val x1 = -3.3f + t1 * 6.6f
            val ay0 = gy + 3.88f + sin(t0 * PI.toFloat()) * 1.35f
            val ay1 = gy + 3.88f + sin(t1 * PI.toFloat()) * 1.35f
            m.addBeam(MatId.CANVAS_COLOR, x0, ay0, gz, x1, ay1, gz, 0.08f, 0.08f, 6, 0.26f, 0.29f, 0.34f, CustomWorldMat.SMELTER_IRON)
        }
        // Golden gear-and-atom scientific emblem crowning the South Gate arch!
        m.addDisk(MatId.CANVAS_COLOR, 0f, gy + 5.20f, gz, 0.58f, 12, 0f, 0f, 1f, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, 0f, gy + 5.20f, gz, 0.24f, 0.24f, 0.24f, 4, 8, 0.34f, 0.78f, 0.92f, CustomWorldMat.NONE)
    }

    /**
     * CENTERPIECE (0, -3.4): 12-Sided Victorian Iron-and-Glass Crystal Pavilion & Revolving Brass
     * Astronomical Observatory Dome with Massive 6.4m Protruding Brass Refractor Telescope!
     */
    private fun buildCrystalPavilionAndBrassObservatory(m: ArsenalMeshBuilder) {
        val cx = 0.0f
        val cz = -3.4f
        val y0 = m.gy(cx, cz)
        val baseR = 6.6f
        val baseH = 4.45f
        val glassR = 5.45f
        val glassH = 3.85f
        val domeR = 5.25f

        // 1. Stepped Cut-Stone Circular Foundation Plinth + South Entrance Steps
        m.addCylinder(MatId.STONE_LIGHT, cx, y0 - 0.16f, cz, baseR + 0.85f, baseR + 0.65f, 0.78f, 16, 0.82f, 0.84f, 0.86f, CustomWorldMat.FORTRESS_ASHLAR)
        for (st in 0..2) {
            m.addBox(MatId.STONE_LIGHT, cx, y0 + st * 0.24f, cz + baseR + 1.45f - st * 0.44f, 4.4f - st * 0.3f, 0.26f, 0.54f, 0.88f, 0.89f, 0.90f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        }

        // 2. Ground Floor 12-Sided Victorian Red-Brick & Riveted Iron Laboratory Rotunda
        val floor1Y = y0 + 0.60f
        m.addCylinder(MatId.WALL_BRICK, cx, floor1Y, cz, baseR, baseR, baseH, 12, 0.78f, 0.42f, 0.31f, CustomWorldMat.SMELTER_BRICK)
        // 12 vertical riveted dark-iron exterior buttress ribs & glowing arched laboratory windows
        for (i in 0 until 12) {
            val a = i * (2f * PI.toFloat() / 12f)
            val rx = cx + cos(a) * (baseR + 0.12f)
            val rz = cz + sin(a) * (baseR + 0.12f)
            m.addCylinder(MatId.CANVAS_COLOR, rx, floor1Y, rz, 0.24f, 0.22f, baseH + 0.20f, 6, 0.25f, 0.28f, 0.33f, CustomWorldMat.SMELTER_IRON)
            // Sky-reflective arched laboratory window bays around the rotunda (skip south portal)
            val aMid = a + PI.toFloat() / 12f
            val wx = cx + cos(aMid) * (baseR + 0.04f)
            val wz = cz + sin(aMid) * (baseR + 0.04f)
            if (sin(aMid) < 0.85f) {
                m.addRotatedBox(MatId.CANVAS_COLOR, wx, floor1Y + 1.05f, wz, 0.16f, 2.35f, 1.85f, -aMid, 0.36f, 0.62f, 0.78f, 0.7f, CustomWorldMat.NONE)
                m.addRotatedBox(MatId.CANVAS_COLOR, wx, floor1Y + 2.15f, wz, 0.22f, 0.10f, 1.92f, -aMid, 0.24f, 0.27f, 0.32f, 0.7f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Grand Arched Iron-and-Glass South Laboratory Portal
        val portZ = cz + baseR + 0.45f
        m.addBox(MatId.CANVAS_COLOR, cx, floor1Y, portZ, 3.85f, 3.95f, 1.35f, 0.26f, 0.29f, 0.35f, 0.6f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.TIMBER_DARK, cx, floor1Y, portZ + 0.62f, 2.45f, 3.10f, 0.18f, 0.32f, 0.22f, 0.14f, 0.65f)
        m.addBox(MatId.CANVAS_COLOR, cx, floor1Y + 3.92f, portZ, 4.15f, 0.28f, 1.55f, 0.92f, 0.76f, 0.28f, 0.6f, CustomWorldMat.PALACE_GOLD)

        // Heavy wrought-iron observation gallery deck & brass railing ring wrapping Level 2!
        val deck2Y = floor1Y + baseH
        m.addCylinder(MatId.CANVAS_COLOR, cx, deck2Y - 0.18f, cz, baseR + 0.55f, baseR + 0.55f, 0.42f, 16, 0.26f, 0.29f, 0.34f, CustomWorldMat.SMELTER_IRON)
        for (i in 0 until 16) {
            val a = i * (2f * PI.toFloat() / 16f)
            val aNext = (i + 1) * (2f * PI.toFloat() / 16f)
            val rRail = baseR + 0.40f
            m.addCylinder(MatId.CANVAS_COLOR, cx + cos(a) * rRail, deck2Y + 0.22f, cz + sin(a) * rRail, 0.04f, 0.04f, 0.92f, 5, 0.26f, 0.29f, 0.34f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, cx + cos(a) * rRail, deck2Y + 1.12f, cz + sin(a) * rRail, cx + cos(aNext) * rRail, deck2Y + 1.12f, cz + sin(aNext) * rRail, 0.045f, 0.045f, 5, 0.92f, 0.77f, 0.30f, CustomWorldMat.PALACE_GOLD)
        }

        // 3. Level 2: Sparkling 12-Faceted Victorian Crystal-Palace Iron-and-Glass Atrium!
        val glassY = deck2Y + 0.22f
        m.addCylinder(MatId.CANVAS_COLOR, cx, glassY, cz, glassR, glassR, glassH, 12, 0.44f, 0.72f, 0.88f, CustomWorldMat.NONE)
        // Dark wrought-iron mullion arches + twin horizontal gleaming brass tension rings
        for (i in 0 until 12) {
            val a = i * (2f * PI.toFloat() / 12f)
            m.addCylinder(MatId.CANVAS_COLOR, cx + cos(a) * (glassR + 0.08f), glassY, cz + sin(a) * (glassR + 0.08f), 0.14f, 0.14f, glassH + 0.12f, 6, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON)
        }
        m.addCylinder(MatId.CANVAS_COLOR, cx, glassY + glassH * 0.48f, cz, glassR + 0.16f, glassR + 0.16f, 0.18f, 16, 0.92f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, cx, glassY + glassH - 0.12f, cz, glassR + 0.32f, glassR + 0.32f, 0.38f, 16, 0.26f, 0.29f, 0.35f, CustomWorldMat.SMELTER_IRON)

        // 4. REVOLVING BRASS & COPPER ASTRONOMICAL OBSERVATORY DOME + HUGE PROTRUDING REFRACTOR TELESCOPE!
        val domeY = glassY + glassH + 0.18f
        // Gleaming warm burnished copper-brass hemispherical observatory dome (peak ~14.8m!)
        m.addSphere(MatId.CANVAS_COLOR, cx, domeY, cz, domeR, domeR * 0.96f, domeR, 8, 16, 0.78f, 0.56f, 0.26f, CustomWorldMat.PALACE_GOLD)
        // Riveted dark-iron equatorial azimuth rotation track + 8 dome structural meridian ribs
        m.addCylinder(MatId.CANVAS_COLOR, cx, domeY - 0.06f, cz, domeR + 0.18f, domeR + 0.18f, 0.36f, 18, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON, capTop = false)
        for (i in 0 until 8) {
            val a = i * (2f * PI.toFloat() / 8f)
            val cs = cos(a); val sn = sin(a)
            for (s in 0 until 4) {
                val p0 = s * (PI.toFloat() * 0.48f / 4f)
                val p1 = (s + 1) * (PI.toFloat() * 0.48f / 4f)
                m.addBeam(
                    MatId.CANVAS_COLOR,
                    cx + cs * cos(p0) * (domeR + 0.08f), domeY + sin(p0) * (domeR * 0.97f), cz + sn * cos(p0) * (domeR + 0.08f),
                    cx + cs * cos(p1) * (domeR + 0.08f), domeY + sin(p1) * (domeR * 0.97f), cz + sn * cos(p1) * (domeR + 0.08f),
                    0.075f, 0.065f, 5, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON
                )
            }
        }
        // Dark open observatory shutter slot facing SW (+Z, -X) + twin parted brass shutter doors!
        val slitYaw = 0.62f // Aiming gracefully South-West toward the sky
        val sx = -sin(slitYaw); val sz = cos(slitYaw)
        val px = cos(slitYaw); val pz = sin(slitYaw)
        for (step in 0..4) {
            val phi = 0.16f + step * 0.24f
            val rArc = domeR + 0.10f
            val ax = cx + sx * cos(phi) * rArc
            val ay = domeY + sin(phi) * (domeR * 0.96f)
            val az = cz + sz * cos(phi) * rArc
            // Recessed dark viewing channel
            m.addRotatedBox(MatId.TIMBER_DARK, ax, ay - 0.55f, az, 1.38f, 1.20f, 0.34f, -slitYaw, 0.10f, 0.12f, 0.16f, 0.7f)
            // Twin folded-back iron-and-brass shutter rails flanking the slot
            for (sd in floatArrayOf(-0.88f, 0.88f)) {
                m.addRotatedBox(MatId.CANVAS_COLOR, ax + px * sd, ay - 0.50f, az + pz * sd, 0.32f, 1.15f, 0.38f, -slitYaw, 0.26f, 0.29f, 0.35f, 0.7f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // MASSIVE 6.4m POLISHED-BRASS REFRACTOR TELESCOPE BARREL protruding boldly out of the open dome slit!
        val teleBaseX = cx + sx * 1.4f
        val teleBaseY = domeY + 1.45f
        val teleBaseZ = cz + sz * 1.4f
        val teleTipX = cx + sx * 7.1f
        val teleTipY = domeY + 6.45f
        val teleTipZ = cz + sz * 7.1f
        // Main tapered polished-brass optical tube + reinforcing iron rings + gleaming sapphire objective lens!
        m.addBeam(MatId.CANVAS_COLOR, teleBaseX, teleBaseY, teleBaseZ, teleTipX, teleTipY, teleTipZ, 0.62f, 0.46f, 12, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        for (rf in floatArrayOf(0.45f, 0.72f, 0.94f)) {
            val rx0 = teleBaseX + (teleTipX - teleBaseX) * rf
            val ry0 = teleBaseY + (teleTipY - teleBaseY) * rf
            val rz0 = teleBaseZ + (teleTipZ - teleBaseZ) * rf
            val rx1 = teleBaseX + (teleTipX - teleBaseX) * (rf + 0.045f)
            val ry1 = teleBaseY + (teleTipY - teleBaseY) * (rf + 0.045f)
            val rz1 = teleBaseZ + (teleTipZ - teleBaseZ) * (rf + 0.045f)
            val rr = 0.64f - rf * 0.14f
            m.addBeam(MatId.CANVAS_COLOR, rx0, ry0, rz0, rx1, ry1, rz1, rr, rr, 10, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON)
        }
        // Gleaming cyan-sapphire optical glass objective lens at the tip of the brass telescope!
        m.addSphere(MatId.CANVAS_COLOR, teleTipX, teleTipY, teleTipZ, 0.42f, 0.42f, 0.42f, 5, 10, 0.32f, 0.78f, 0.96f, CustomWorldMat.NONE)
        // Secondary finder-scope mounted parallel along the main brass tube
        m.addBeam(MatId.CANVAS_COLOR, teleBaseX + px * 0.58f, teleBaseY + 0.38f, teleBaseZ + pz * 0.58f, teleTipX - sx * 1.1f + px * 0.48f, teleTipY - 0.85f + 0.32f, teleTipZ - sz * 1.1f + pz * 0.48f, 0.14f, 0.11f, 8, 0.92f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)

        // Brass astronomical wind-vane pinnacle at top of the dome
        m.addBeam(MatId.CANVAS_COLOR, cx, domeY + domeR * 0.94f, cz, cx, domeY + domeR * 0.94f + 1.85f, cz, 0.055f, 0.018f, 6, 0.96f, 0.82f, 0.32f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addSphere(MatId.CANVAS_COLOR, cx, domeY + domeR * 0.94f + 1.15f, cz, 0.26f, 0.26f, 0.26f, 4, 8, 0.96f, 0.82f, 0.32f, CustomWorldMat.PALACE_GOLD)

        m.addShadowQuad(cx, cz + 0.5f, baseR + 1.6f, baseR + 1.6f, 0.56f)
    }

    /**
     * WEST SCIENTIFIC TERRACE (-12.8, -1.8): Monumental 5.4m Gilded Brass Armillary Sphere & Planetary Orrery!
     * 3 orthogonal tilted brass ecliptic/meridian rings, central golden Sun orb, turquoise Earth & ivory Moon!
     */
    private fun buildBrassArmillaryOrreryTerrace(m: ArsenalMeshBuilder) {
        val ox = -12.8f
        val oz = -1.8f
        val y0 = m.gy(ox, oz)

        // Raised 12-sided stone astrolabe dais with gilded compass ticks
        m.addCylinder(MatId.STONE_LIGHT, ox, y0 - 0.10f, oz, 4.45f, 4.30f, 0.42f, 12, 0.84f, 0.86f, 0.89f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addCylinder(MatId.STONE_LIGHT, ox, y0 + 0.30f, oz, 3.45f, 3.30f, 0.32f, 12, 0.92f, 0.93f, 0.94f, CustomWorldMat.PALACE_LIMESTONE)
        // Heavy cast-iron & gilded brass central pedestal tripod
        m.addCylinder(MatId.CANVAS_COLOR, ox, y0 + 0.60f, oz, 1.15f, 0.62f, 1.35f, 10, 0.25f, 0.28f, 0.34f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.CANVAS_COLOR, ox, y0 + 1.92f, oz, 0.68f, 0.72f, 0.24f, 10, 0.94f, 0.79f, 0.30f, CustomWorldMat.PALACE_GOLD)

        // Monumental Armillary Sphere centered at cy = y0 + 4.35f (radius = 2.30m!)
        val scy = y0 + 4.35f
        val armR = 2.30f
        val ringSegs = 18
        fun addRing(rxAxis: Int, tiltRad: Float, radius: Float, thick: Float) {
            val ct = cos(tiltRad); val st = sin(tiltRad)
            val twoPi = (PI * 2.0).toFloat()
            for (i in 0 until ringSegs) {
                val a0 = i.toFloat() / ringSegs * twoPi
                val a1 = (i + 1).toFloat() / ringSegs * twoPi
                fun pt(a: Float): FloatArray {
                    val ca = cos(a) * radius; val sa = sin(a) * radius
                    return when (rxAxis) {
                        0 -> floatArrayOf(ca, sa * st, sa * ct)      // Tilted equatorial / ecliptic ring
                        1 -> floatArrayOf(ca * ct, sa, ca * st)      // Meridian ring 1
                        else -> floatArrayOf(-ca * st, sa, ca * ct)  // Meridian ring 2
                    }
                }
                val p0 = pt(a0); val p1 = pt(a1)
                m.addBeam(
                    MatId.CANVAS_COLOR,
                    ox + p0[0], scy + p0[1], oz + p0[2],
                    ox + p1[0], scy + p1[1], oz + p1[2],
                    thick, thick, 6, 0.95f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD
                )
            }
        }
        // 3 Dramatic Intersecting Gilded Brass Armillary Rings + Polar Axis Rod!
        addRing(0, 0.41f, armR, 0.095f)       // 23.5 deg tilted Ecliptic Zodiac Ring
        addRing(1, 0.35f, armR * 0.94f, 0.075f)
        addRing(2, 0.35f, armR * 0.88f, 0.075f)
        // Diagonal polar axis arrow piercing the sphere
        m.addBeam(MatId.CANVAS_COLOR, ox - 1.25f, scy - 2.35f, oz - 0.65f, ox + 1.45f, scy + 2.75f, oz + 0.75f, 0.055f, 0.025f, 6, 0.24f, 0.27f, 0.33f, CustomWorldMat.SMELTER_IRON, capEnds = true)

        // Central Radiant Golden Sun + Orbiting Turquoise Earth & Ivory Moon on slender brass arms!
        m.addSphere(MatId.CANVAS_COLOR, ox, scy, oz, 0.56f, 0.56f, 0.56f, 6, 12, 0.99f, 0.84f, 0.26f, CustomWorldMat.PALACE_GOLD)
        // Earth orbiting at r = 1.42m
        val ex = ox + 1.25f; val ey = scy + 0.42f; val ez = oz + 0.58f
        m.addBeam(MatId.CANVAS_COLOR, ox, scy, oz, ex, ey, ez, 0.032f, 0.032f, 5, 0.92f, 0.77f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, ex, ey, ez, 0.30f, 0.30f, 0.30f, 5, 10, 0.16f, 0.54f, 0.82f, CustomWorldMat.NONE)
        // Saturn / Ringed outer planet on opposite brass arm
        val sx = ox - 1.38f; val sy = scy - 0.36f; val sz = oz - 0.44f
        m.addBeam(MatId.CANVAS_COLOR, ox, scy, oz, sx, sy, sz, 0.032f, 0.032f, 5, 0.92f, 0.77f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, sx, sy, sz, 0.26f, 0.26f, 0.26f, 5, 10, 0.88f, 0.74f, 0.46f, CustomWorldMat.NONE)
        m.addCylinder(MatId.CANVAS_COLOR, sx, sy - 0.02f, sz, 0.46f, 0.46f, 0.04f, 12, 0.94f, 0.82f, 0.48f, CustomWorldMat.PALACE_GOLD, capTop = false)
        // Ivory Moon orbiting Earth
        m.addSphere(MatId.CANVAS_COLOR, ex + 0.42f, ey + 0.22f, ez + 0.18f, 0.11f, 0.11f, 0.11f, 4, 8, 0.94f, 0.93f, 0.88f, CustomWorldMat.NONE)

        // Small brass viewing surveyor's brass telescope on a wooden tripod overlooking the orrery
        val tx = ox + 3.1f; val tz = oz + 3.4f; val ty = m.gy(tx, tz)
        for (k in 0..2) {
            val a = k * 2.094f
            m.addBeam(MatId.TIMBER_DARK, tx + cos(a) * 0.42f, ty, tz + sin(a) * 0.42f, tx, ty + 1.32f, tz, 0.032f, 0.024f, 5, 0.42f, 0.28f, 0.17f)
        }
        m.addBeam(MatId.CANVAS_COLOR, tx - 0.35f, ty + 1.24f, tz - 0.18f, tx + 0.48f, ty + 1.62f, tz + 0.24f, 0.075f, 0.052f, 8, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addShadowQuad(ox, oz, 4.6f, 4.6f, 0.46f)
    }

    /**
     * EAST WING (+12.6, -1.6): Vaulted Victorian Iron-and-Glass Botanical Conservatory Greenhouse
     * + Outdoor Copper Alembic Distillation & Colored Glass Retort Experiment Bench (+12.4, +6.6)!
     */
    private fun buildGlassConservatoryAndAlchemyBench(m: ArsenalMeshBuilder) {
        val gx = 12.6f
        val gz = -1.6f
        val gy = m.gy(gx, gz)
        val gW = 7.4f
        val gD = 9.2f
        val wallH = 3.25f

        // Brick foundation knee-wall + vaulted sky-reflective glass conservatory walls
        m.addBox(MatId.WALL_BRICK, gx, gy - 0.14f, gz, gW + 0.35f, 1.05f, gD + 0.35f, 0.76f, 0.40f, 0.30f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.CANVAS_COLOR, gx, gy + 0.90f, gz, gW, wallH, gD, 0.46f, 0.76f, 0.88f, 0.45f, CustomWorldMat.NONE)
        // Barrel-vaulted arched glass roof (segmented ribs!)
        val vaultBaseY = gy + 0.90f + wallH
        val vaultH = 2.45f
        val segs = 6
        for (i in 0 until segs) {
            val a0 = i * (PI.toFloat() / segs)
            val a1 = (i + 1) * (PI.toFloat() / segs)
            val x0 = gx + cos(a0) * (gW * 0.5f)
            val yA0 = vaultBaseY + sin(a0) * vaultH
            val x1 = gx + cos(a1) * (gW * 0.5f)
            val yA1 = vaultBaseY + sin(a1) * vaultH
            val z0 = gz - gD * 0.5f; val z1 = gz + gD * 0.5f
            m.addQuad(MatId.CANVAS_COLOR, x0, yA0, z1, x1, yA1, z1, x1, yA1, z0, x0, yA0, z0, 0f, 0f, 1f, 2f, 0.52f, 0.80f, 0.92f, CustomWorldMat.NONE)
            // Dark wrought-iron conservatory arch ribs at 5 bays along the length
            for (b in 0..4) {
                val bz = z0 + b * (gD / 4f)
                m.addBeam(MatId.CANVAS_COLOR, x0, yA0, bz, x1, yA1, bz, 0.068f, 0.068f, 5, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Vertical iron greenhouse wall mullions + ornate gilded ridge crest
        for (b in 0..4) {
            val bz = gz - gD * 0.5f + b * (gD / 4f)
            m.addCylinder(MatId.CANVAS_COLOR, gx - gW * 0.5f - 0.04f, gy + 0.90f, bz, 0.075f, 0.075f, wallH, 6, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON)
            m.addCylinder(MatId.CANVAS_COLOR, gx + gW * 0.5f + 0.04f, gy + 0.90f, bz, 0.075f, 0.075f, wallH, 6, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON)
        }
        m.addBeam(MatId.CANVAS_COLOR, gx, vaultBaseY + vaultH + 0.08f, gz - gD * 0.5f, gx, vaultBaseY + vaultH + 0.08f, gz + gD * 0.5f, 0.085f, 0.085f, 6, 0.94f, 0.79f, 0.30f, CustomWorldMat.PALACE_GOLD)
        // Lush potted botanical specimens placed along the sunlit conservatory porch!
        for (pz in floatArrayOf(-3.2f, 0.0f, 3.2f)) {
            val px = gx - gW * 0.5f - 0.95f
            val py = m.gy(px, gz + pz)
            m.addCylinder(MatId.ROOF_TERRACOTTA, px, py, gz + pz, 0.30f, 0.38f, 0.54f, 8, 0.86f, 0.46f, 0.28f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            for (k in 0 until 4) {
                val a = k * 1.57f + pz
                m.addLeafBoughCard(px + cos(a) * 0.22f, py + 0.74f, gz + pz + sin(a) * 0.22f, 0.62f, 0.68f, a + 1.57f, 0.16f, 0.24f, 0.60f, 0.24f, row = 0, col = k % 3, crownCx = px, crownCy = py + 0.60f, crownCz = gz + pz)
            }
        }
        m.addShadowQuad(gx, gz, gW * 0.58f, gD * 0.56f, 0.44f)

        // OUTDOOR ALCHEMICAL COPPER ALEMBIC STILLS & COLORED GLASS FLASK BENCH (x = +12.4, z = +6.6)
        val ax = 12.4f
        val az = 6.6f
        val ay = m.gy(ax, az)
        // Heavy oak scientific experiment table
        m.addBox(MatId.TIMBER_BARN, ax, ay + 0.92f, az, 4.80f, 0.14f, 1.35f, 0.56f, 0.38f, 0.23f, 0.65f)
        for (lx in floatArrayOf(ax - 2.05f, ax, ax + 2.05f)) {
            m.addBox(MatId.TIMBER_DARK, lx, ay, az - 0.52f, 0.16f, 0.94f, 0.16f, 0.36f, 0.24f, 0.14f, 0.65f)
            m.addBox(MatId.TIMBER_DARK, lx, ay, az + 0.52f, 0.16f, 0.94f, 0.16f, 0.36f, 0.24f, 0.14f, 0.65f)
        }
        // Bulbous gleaming copper alembic boiler + arched swan-neck condenser coil + receiving flask!
        m.addSphere(MatId.CANVAS_COLOR, ax - 1.45f, ay + 1.46f, az, 0.44f, 0.40f, 0.44f, 5, 10, 0.84f, 0.46f, 0.22f, CustomWorldMat.PALACE_GOLD)
        m.addCylinder(MatId.CANVAS_COLOR, ax - 1.45f, ay + 1.82f, az, 0.16f, 0.10f, 0.48f, 8, 0.88f, 0.52f, 0.24f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, ax - 1.45f, ay + 2.26f, az, ax - 0.35f, ay + 1.82f, az, 0.055f, 0.042f, 6, 0.90f, 0.58f, 0.26f, CustomWorldMat.PALACE_GOLD)
        m.addCylinder(MatId.CANVAS_COLOR, ax - 0.25f, ay + 1.06f, az, 0.34f, 0.34f, 0.78f, 10, 0.24f, 0.56f, 0.52f, CustomWorldMat.PALACE_MANSARD)
        // Trio of glowing emerald, sapphire & amber glass alchemical flasks & retorts on the bench!
        val flaskSpecs = arrayOf(
            floatArrayOf(0.55f, 0.18f, 0.82f, 0.46f),  // Emerald elixir flask
            floatArrayOf(1.18f, 0.22f, 0.62f, 0.96f),  // Sapphire solution flask
            floatArrayOf(1.78f, 0.96f, 0.66f, 0.18f)   // Golden amber retort
        )
        for (fl in flaskSpecs) {
            val fx = ax + fl[0]
            m.addSphere(MatId.CANVAS_COLOR, fx, ay + 1.30f, az, 0.22f, 0.22f, 0.22f, 4, 8, fl[1], fl[2], fl[3], CustomWorldMat.NONE)
            m.addCylinder(MatId.CANVAS_COLOR, fx, ay + 1.48f, az, 0.065f, 0.055f, 0.32f, 6, 0.78f, 0.90f, 0.96f, CustomWorldMat.NONE)
        }
        m.addShadowQuad(ax, az, 2.75f, 1.15f, 0.38f)
    }

    /**
     * NE ELECTROSTATIC / LIGHTNING TELEMETRY SPIRE (+14.8, -11.8) + SE HYDRODYNAMICS WATER-TURBINE BASIN (+10.4, +12.4)
     */
    private fun buildElectrostaticSpireAndHydrodynamicsBasin(m: ArsenalMeshBuilder) {
        // 1. NE Tall Tapered Victorian Lattice Iron & Copper-Coiled Electrostatic Telemetry Spire (peak ~15.4m!)
        val tx = 14.8f
        val tz = -11.8f
        val ty = m.gy(tx, tz)
        // Heavy riveted masonry & iron insulator pedestal
        m.addCylinder(MatId.STONE_LIGHT, tx, ty - 0.15f, tz, 2.45f, 2.15f, 1.35f, 8, 0.80f, 0.82f, 0.86f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addCylinder(MatId.CANVAS_COLOR, tx, ty + 1.18f, tz, 2.05f, 1.95f, 0.34f, 8, 0.25f, 0.28f, 0.34f, CustomWorldMat.SMELTER_IRON)
        // 4 tapered dark-iron corner lattice legs converging upward to 12.6m!
        val legBot = 1.65f; val legTop = 0.42f; val spireH = 11.4f
        val baseY = ty + 1.48f; val topY = baseY + spireH
        for (i in 0 until 4) {
            val a = i * (PI.toFloat() * 0.5f) + 0.785f
            val bx = tx + cos(a) * legBot; val bz = tz + sin(a) * legBot
            val ex = tx + cos(a) * legTop; val ez = tz + sin(a) * legTop
            m.addBeam(MatId.CANVAS_COLOR, bx, baseY, bz, ex, topY, ez, 0.14f, 0.08f, 6, 0.24f, 0.27f, 0.33f, CustomWorldMat.SMELTER_IRON)
        }
        // 5 Stacked Gleaming Copper Induction Torus Rings climbing the spire!
        for (lvl in 0..4) {
            val f = (lvl + 1) / 5.5f
            val ry = baseY + spireH * f
            val rad = legBot + (legTop - legBot) * f + 0.34f
            m.addCylinder(MatId.CANVAS_COLOR, tx, ry - 0.14f, tz, rad, rad, 0.28f, 14, 0.88f, 0.52f, 0.24f, CustomWorldMat.PALACE_GOLD, capTop = false)
        }
        // Central copper core conductor rod + Large Polished Golden Faraday Sphere Pinnacle!
        m.addCylinder(MatId.CANVAS_COLOR, tx, baseY, tz, 0.22f, 0.16f, spireH + 1.15f, 10, 0.90f, 0.56f, 0.26f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, tx, topY + 1.45f, tz, 0.92f, 0.92f, 0.92f, 6, 12, 0.98f, 0.84f, 0.32f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, tx, topY + 2.30f, tz, tx, topY + 3.45f, tz, 0.055f, 0.012f, 5, 0.98f, 0.84f, 0.32f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addShadowQuad(tx, tz, 2.7f, 2.7f, 0.44f)

        // 2. SE Octagonal Hydrodynamics Water-Turbine Testing Basin (+10.4, +12.4)
        val bx = 10.4f
        val bz = 12.4f
        val by = m.gy(bx, bz)
        m.addCylinder(MatId.STONE_LIGHT, bx, by - 0.10f, bz, 3.05f, 2.95f, 0.78f, 10, 0.84f, 0.86f, 0.89f, CustomWorldMat.FORTRESS_ASHLAR, capTop = false)
        // Live shimmering water surface inside the hydrodynamics tank!
        m.addWaterQuad(bx, by + 0.56f, bz, 2.25f, 2.25f)
        // Transverse iron test gantry bridge + vertical spoked brass turbine test wheel dipping into the water!
        m.addBox(MatId.CANVAS_COLOR, bx, by + 0.96f, bz, 6.20f, 0.18f, 0.56f, 0.25f, 0.28f, 0.34f, 0.7f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, bx, by + 1.05f, bz - 0.75f, bx, by + 1.05f, bz + 0.75f, 0.075f, 0.075f, 8, 0.94f, 0.79f, 0.30f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        for (sp in 0 until 8) {
            val a = sp * (2f * PI.toFloat() / 8f)
            val px = bx + cos(a) * 0.95f; val py = by + 1.05f + sin(a) * 0.95f
            m.addBeam(MatId.CANVAS_COLOR, bx, by + 1.05f, bz, px, py, bz, 0.036f, 0.036f, 5, 0.94f, 0.79f, 0.30f, CustomWorldMat.PALACE_GOLD)
            m.addBox(MatId.CANVAS_COLOR, px, py - 0.10f, bz, 0.22f, 0.20f, 0.48f, 0.86f, 0.68f, 0.26f, 0.7f, CustomWorldMat.PALACE_GOLD)
        }
        m.addShadowQuad(bx, bz, 3.25f, 3.25f, 0.40f)
    }

    /**
     * SW OPTICAL INSTRUMENT SUPPLY WAGON (-11.6, +12.2) & 4 LIVING CAMPUS TREES!
     */
    private fun buildInstrumentWagonAndLivingTrees(m: ArsenalMeshBuilder) {
        val wx = -11.6f
        val wz = 12.2f
        val deckY = m.addEuropeanCargoWagonChassis(wx, wz, blanketR = 0.14f, blanketG = 0.50f, blanketB = 0.54f)
        // Gleaming brass optical tube crate, glass carboy crate & upright scientific slate chalkboard!
        m.addBox(MatId.TIMBER_BARN, wx - 1.02f, deckY, wz - 0.20f, 1.18f, 0.66f, 0.95f, 0.60f, 0.42f, 0.25f, 0.65f)
        m.addBeam(MatId.CANVAS_COLOR, wx - 1.55f, deckY + 0.82f, wz - 0.20f, wx + 0.45f, deckY + 0.88f, wz - 0.20f, 0.14f, 0.11f, 8, 0.95f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        // Glass carboy orbs cradled in wicker crate
        for (cz in floatArrayOf(-0.22f, 0.34f)) {
            m.addSphere(MatId.CANVAS_COLOR, wx + 0.35f, deckY + 0.34f, wz + cz, 0.26f, 0.28f, 0.26f, 4, 8, 0.36f, 0.78f, 0.86f, CustomWorldMat.NONE)
        }
        // Standing astronomical slate chalkboard beside the wagon (x = -6.8, z = +12.2)
        val bx = -6.6f; val bz = 12.2f; val by = m.gy(bx, bz)
        m.addBeam(MatId.TIMBER_DARK, bx - 0.62f, by, bz - 0.22f, bx - 0.55f, by + 1.95f, bz, 0.045f, 0.040f, 5, 0.40f, 0.26f, 0.16f)
        m.addBeam(MatId.TIMBER_DARK, bx + 0.62f, by, bz - 0.22f, bx + 0.55f, by + 1.95f, bz, 0.045f, 0.040f, 5, 0.40f, 0.26f, 0.16f)
        m.addBox(MatId.TIMBER_DARK, bx, by + 0.78f, bz, 1.38f, 1.12f, 0.10f, 0.14f, 0.19f, 0.22f, 0.8f)
        m.addBox(MatId.TIMBER_BARN, bx, by + 0.74f, bz + 0.04f, 1.46f, 0.09f, 0.14f, 0.58f, 0.40f, 0.24f, 0.7f)

        // 4 Living Alpha-Cutout Trees framing the Research Institute perimeter (MatId.TREE_LEAVES + CustomWorldMat.NONE!)
        m.addLivingYewTree(-18.2f, -13.6f, height = 6.2f, seed = 7201)
        m.addLivingOakTree(-18.4f, 14.0f, scale = 0.90f, seed = 7202)
        m.addLivingOakTree(18.4f, 14.0f, scale = 0.92f, seed = 7203)
        m.addLivingYewTree(-8.4f, -14.2f, height = 5.8f, seed = 7204)
    }

    /**
     * 60fps Animated Royal Scientist / Astronomer with explicit skeletal bone IDs:
     * - Bone 0: Separated left & right dark boots & trousers (zero stretch!)
     * - Bone 1: Crisp ivory/white Victorian laboratory coat torso, tinted waistcoat, head & brass-goggled scholar beret!
     * - Bone 2 / 3: Left & right lab-coat sleeves and hands
     * - Bone 4: Rigid carried brass spyglass telescope & glowing sapphire alchemical flask!
     */
    fun buildResearchScientistUnitMesh(): ResearchScientistUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Bone 0: Dark leather boots & slate trousers (strictly left/right separated around x = 0)
        body.addBox(-0.11f, 0.00f, 0.02f, 0.13f, 0.22f, 0.22f, 0.20f, 0.16f, 0.13f, bone = 0)
        body.addBox(0.11f, 0.00f, 0.02f, 0.13f, 0.22f, 0.22f, 0.20f, 0.16f, 0.13f, bone = 0)
        body.addBox(-0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.22f, 0.25f, 0.30f, bone = 0)
        body.addBox(0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.22f, 0.25f, 0.30f, bone = 0)

        // Bone 1: Dark waistcoat front, brass utility belt, neck, head, scholar beret & gleaming BRASS GOGGLES!
        body.addBox(0.0f, 0.74f, 0.03f, 0.28f, 0.58f, 0.22f, 0.16f, 0.34f, 0.42f, bone = 1)
        body.addBox(0.0f, 0.74f, 0.0f, 0.44f, 0.08f, 0.30f, 0.34f, 0.22f, 0.14f, bone = 1)
        body.addBox(0.0f, 1.38f, 0.0f, 0.13f, 0.09f, 0.13f, 0.91f, 0.74f, 0.60f, bone = 1)
        body.addBox(0.0f, 1.46f, 0.0f, 0.22f, 0.23f, 0.22f, 0.93f, 0.75f, 0.61f, bone = 1)
        // Brass researcher goggles across forehead + dark velvet scholar beret
        body.addBox(0.0f, 1.62f, 0.10f, 0.21f, 0.065f, 0.06f, 0.94f, 0.78f, 0.28f, bone = 1)
        body.addBox(0.0f, 1.68f, -0.01f, 0.27f, 0.09f, 0.27f, 0.18f, 0.26f, 0.34f, bone = 1)

        // Bone 2 (Left forearm/hand) & Bone 3 (Right forearm/hand)
        body.addBox(0.24f, 0.92f, 0.15f, 0.10f, 0.10f, 0.26f, 0.91f, 0.74f, 0.60f, bone = 2)
        body.addBox(-0.24f, 0.90f, 0.15f, 0.10f, 0.10f, 0.26f, 0.91f, 0.74f, 0.60f, bone = 3)

        // Dynamically tinted (mostly crisp white/ivory/pale-blue) Victorian laboratory coat (bone 1) & sleeves (bone 2/3)
        coat.addBox(0.0f, 0.76f, -0.01f, 0.44f, 0.62f, 0.29f, 1.0f, 1.0f, 1.0f, bone = 1)
        coat.addBox(0.26f, 0.94f, 0.02f, 0.13f, 0.38f, 0.15f, 0.96f, 0.96f, 0.96f, bone = 2)
        coat.addBox(-0.26f, 0.94f, 0.02f, 0.13f, 0.38f, 0.15f, 0.96f, 0.96f, 0.96f, bone = 3)

        // Bone 4 (Rigid Carried Props): Gleaming Brass Spyglass Telescope + Sapphire Alchemical Flask!
        prop.addBox(0.26f, 0.92f, 0.28f, 0.07f, 0.07f, 0.44f, 0.96f, 0.80f, 0.30f, bone = 4)
        prop.addBox(0.26f, 0.92f, 0.48f, 0.09f, 0.09f, 0.06f, 0.34f, 0.78f, 0.96f, bone = 4)
        prop.addBox(-0.26f, 0.88f, 0.26f, 0.12f, 0.16f, 0.12f, 0.22f, 0.68f, 0.94f, bone = 4)
        prop.addBox(-0.26f, 1.04f, 0.26f, 0.055f, 0.10f, 0.055f, 0.86f, 0.94f, 0.98f, bone = 4)

        return ResearchScientistUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildResearchScientistActors(): List<ResearchScientistActor> = listOf(
        // 2 Astronomers inspecting the West Brass Armillary Orrery & Observatory South Portal
        ResearchScientistActor(ResearchScientistRole.ASTRONOMER, -8.8f, 2.2f, 3.85f, 0.94f, 0.95f, 0.96f, 0.3f, 0),
        ResearchScientistActor(ResearchScientistRole.ASTRONOMER, -1.6f, 4.6f, 3.10f, 0.88f, 0.93f, 0.96f, 1.4f, 0),
        // 2 Alchemists & Botanists at the East Copper Alembic Bench & Glass Conservatory
        ResearchScientistActor(ResearchScientistRole.ALCHEMIST, 12.2f, 8.2f, 3.14f, 0.95f, 0.94f, 0.90f, 2.2f, 0),
        ResearchScientistActor(ResearchScientistRole.ALCHEMIST, 7.6f, -1.4f, 1.57f, 0.86f, 0.94f, 0.90f, 3.3f, 0),
        // 2 Engineers at the SE Hydrodynamics Basin & SW Chalkboard
        ResearchScientistActor(ResearchScientistRole.ASTRONOMER, 6.8f, 12.4f, 1.57f, 0.92f, 0.94f, 0.95f, 4.1f, 0),
        ResearchScientistActor(ResearchScientistRole.ALCHEMIST, -6.4f, 13.6f, 3.14f, 0.94f, 0.92f, 0.88f, 5.2f, 0),
        // 2 Walking Scientists patrolling the unobstructed Radial Science Walkways!
        ResearchScientistActor(ResearchScientistRole.RESEARCH_STROLLER, 0f, 0f, 0f, 0.95f, 0.96f, 0.97f, 0.0f, 0),
        ResearchScientistActor(ResearchScientistRole.RESEARCH_STROLLER, 0f, 0f, 0f, 0.86f, 0.92f, 0.96f, 2.8f, 1)
    )
}
