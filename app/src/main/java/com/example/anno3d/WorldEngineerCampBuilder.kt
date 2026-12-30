package com.example.anno3d

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Photorealistic, Ultra-Detailed 19th-Century Royal Combat Engineer Training Camp
 * ("아노 공병 훈련소") placed on the dry Southeast Military-Industrial Terrace inside the
 * Aurelia Citadel Wall (`ENGINEER_CAMP_X = 188, ENGINEER_CAMP_Z = 136`).
 *
 * Distinct Fortified-Engineering Architecture (completely unique silhouette):
 *  - West Octagonal Crenellated Stone Bastion Keep (`FORTRESS_ASHLAR` + `PALACE_LIMESTONE`)
 *    crowned with a ribbed verdigris copper surveyor's cupola (`ROOF_COPPER`), brass optical
 *    theodolite finial, and royal blue-and-gold engineering pennant
 *  - Connected East Curved Barrel-Vault Sapper Assembly Shed (semi-cylindrical slate-and-iron
 *    barrel vault roof with exposed riveted steel arch ribs, open industrial bay, overhead
 *    bridge hoist beam, wooden pontoon boat hull under assembly, and drafting blueprint bench)
 *  - Live Water-Filled Military Bridging & Pontoon Trench (`addWaterRect`) with a half-built
 *    timber trestle & pontoon assault bridge and an A-frame timber pile-driver crane
 *  - Zigzag Vauban Earthwork Fortification Drill Line: wicker gabion baskets, stacked burlap
 *    sandbags, spiked oak chevaux-de-frise anti-cavalry barricades, and a breach-practice stone
 *    wall with twin scaling ladders
 *  - Heavy 4-wheeled Sapper Bridging Wagon, blasting-powder keg depot, brass tripod theodolite,
 *    corner star-bastion stone perimeter with South Triumphal Gate & East Supply Gate, and
 *    8 animated Royal Combat Engineers (Bridge Builders, Surveyors, Sapper Haulers).
 */
data class WorldEngineerCampData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

enum class EngineerCampWorkerRole {
    BRIDGE_BUILDER,
    FIELD_SURVEYOR,
    SAPPER_HAULER
}

data class EngineerCampWorkerActor(
    val role: EngineerCampWorkerRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val phaseOffset: Float,
    val loopIndex: Int,
    val coatR: Float,
    val coatG: Float,
    val coatB: Float
)

data class EngineerCampWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

object WorldEngineerCampBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()

    fun renderedTerrainY(wx: Float, wz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(wx, wz)

    fun buildEngineerCamp(): WorldEngineerCampData {
        val b = BrickFactoryMeshBuilder(WorldGeography.ENGINEER_CAMP_X, WorldGeography.ENGINEER_CAMP_Z)
        buildBastionPerimeterAndGround(b)
        buildOctagonalKeepAndBarrelVaultHall(b)
        buildPontoonTrenchAndPileDriver(b)
        buildFortificationDrillYardAndProps(b)
        val (chunks, shadows, water) = b.buildRaw()
        return WorldEngineerCampData(chunks, shadows, water)
    }

    // =========================================================================
    // 1. FORTIFIED GRAVEL YARD, STONE BASTION PERIMETER & CORNER TURRETS
    // =========================================================================
    private fun buildBastionPerimeterAndGround(b: BrickFactoryMeshBuilder) {
        // Hard-packed military engineering parade & assembly gravel yard
        b.addTerrainPatch(
            MatId.STONE_LIGHT, -20.0f, -16.0f, 20.0f, 16.0f,
            lift = 0.044f, nx = 10, nz = 8, uvScale = 0.24f,
            r = 0.86f, g = 0.84f, b = 0.80f,
            custom = CustomWorldMat.MARKET_COBBLESTONE
        )
        // Compacted sandy earthwork drill apron on South-East quadrant
        b.addTerrainPatch(
            MatId.DIRT_ROAD, -17.5f, 1.8f, 17.5f, 13.8f,
            lift = 0.052f, nx = 8, nz = 5, uvScale = 0.28f,
            r = 0.88f, g = 0.82f, b = 0.70f,
            custom = CustomWorldMat.STABLE_SAND
        )

        // Low fortified crenellated ashlar parapet walls with timber firing steps
        fun wallX(x0: Float, x1: Float, z: Float) {
            val segs = maxOf(1, ((x1 - x0) / 4.4f).toInt())
            val dx = (x1 - x0) / segs
            for (i in 0 until segs) {
                val xa = x0 + i * dx; val xb = xa + dx
                val ym = b.gy((xa + xb) * 0.5f, z)
                b.addBox(MatId.STONE_LIGHT, xa, ym - 0.14f, z - 0.42f, xb, ym + 1.85f, z + 0.42f, 0.84f, 0.82f, 0.78f, 0.42f, CustomWorldMat.FORTRESS_ASHLAR)
                b.addBox(MatId.WALL_CREAM, xa - 0.02f, ym + 1.84f, z - 0.46f, xb + 0.02f, ym + 2.02f, z + 0.46f, 0.92f, 0.90f, 0.85f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                // Crenellated merlons
                val mCount = maxOf(2, (dx / 1.4f).toInt())
                val mdx = dx / mCount
                for (m in 0 until mCount) {
                    val mx = xa + m * mdx + 0.18f
                    b.addBox(MatId.STONE_LIGHT, mx, ym + 2.02f, z - 0.36f, mx + mdx * 0.58f, ym + 2.48f, z + 0.36f, 0.86f, 0.84f, 0.80f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                }
            }
        }

        fun wallZ(x: Float, z0: Float, z1: Float) {
            val segs = maxOf(1, ((z1 - z0) / 4.4f).toInt())
            val dz = (z1 - z0) / segs
            for (i in 0 until segs) {
                val za = z0 + i * dz; val zb = za + dz
                val ym = b.gy(x, (za + zb) * 0.5f)
                b.addBox(MatId.STONE_LIGHT, x - 0.42f, ym - 0.14f, za, x + 0.42f, ym + 1.85f, zb, 0.84f, 0.82f, 0.78f, 0.42f, CustomWorldMat.FORTRESS_ASHLAR)
                b.addBox(MatId.WALL_CREAM, x - 0.46f, ym + 1.84f, za - 0.02f, x + 0.46f, ym + 2.02f, zb + 0.02f, 0.92f, 0.90f, 0.85f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                val mCount = maxOf(2, (dz / 1.4f).toInt())
                val mdz = dz / mCount
                for (m in 0 until mCount) {
                    val mz = za + m * mdz + 0.18f
                    b.addBox(MatId.STONE_LIGHT, x - 0.36f, ym + 2.02f, mz, x + 0.36f, ym + 2.48f, mz + mdz * 0.58f, 0.86f, 0.84f, 0.80f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                }
            }
        }

        // North & West continuous fortified stone curtains
        wallX(-20.4f, 20.4f, -16.4f)
        wallZ(-20.4f, -16.4f, 16.4f)
        // South wall with wide Triumphal Gatehouse opening (`x = -3.0..3.0`)
        wallX(-20.4f, -3.0f, 16.4f)
        wallX(3.0f, 20.4f, 16.4f)
        // East wall with Supply Gate opening (`z = -2.8..2.8`)
        wallZ(20.4f, -16.4f, -2.8f)
        wallZ(20.4f, 2.8f, 16.4f)

        // 4 Octagonal Star-Bastion Corner Turrets with copper roofs!
        for (cx in floatArrayOf(-20.4f, 20.4f)) {
            for (cz in floatArrayOf(-16.4f, 16.4f)) {
                val cy = b.gy(cx, cz)
                b.addCylinder(MatId.STONE_LIGHT, cx, cy - 0.16f, cz, 1.48f, 1.28f, 3.35f, 8, 0.84f, 0.82f, 0.78f, CustomWorldMat.FORTRESS_ASHLAR)
                b.addCylinder(MatId.WALL_CREAM, cx, cy + 3.18f, cz, 1.38f, 1.38f, 0.28f, 8, 0.94f, 0.91f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)
                b.addCylinder(MatId.ROOF_COPPER, cx, cy + 3.44f, cz, 1.42f, 0.06f, 1.55f, 8, 0.42f, 0.74f, 0.64f)
            }
        }

        // South Royal Engineer Gatehouse Arch (`lx = 0, lz = 16.4`)
        val sy = b.gy(0f, 16.4f)
        for (gx in floatArrayOf(-3.15f, 3.15f)) {
            b.addBox(MatId.STONE_LIGHT, gx - 0.75f, sy - 0.16f, 15.65f, gx + 0.75f, sy + 4.35f, 17.15f, 0.86f, 0.84f, 0.80f, 0.42f, CustomWorldMat.FORTRESS_ASHLAR)
            b.addBox(MatId.WALL_CREAM, gx - 0.84f, sy + 4.32f, 15.56f, gx + 0.84f, sy + 4.62f, 17.24f, 0.95f, 0.92f, 0.86f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            b.addCylinder(MatId.ROOF_COPPER, gx, sy + 4.62f, 16.4f, 0.74f, 0.05f, 0.92f, 8, 0.42f, 0.74f, 0.64f)
        }
        b.addBox(MatId.STONE_LIGHT, -3.1f, sy + 3.65f, 15.92f, 3.1f, sy + 4.38f, 16.88f, 0.88f, 0.85f, 0.80f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        b.addBox(MatId.WALL_CREAM, -1.65f, sy + 3.82f, 16.82f, 1.65f, sy + 4.30f, 17.02f, 0.98f, 0.84f, 0.36f, 0.7f, CustomWorldMat.PALACE_GOLD)

        // East Supply Gate Arch (`lx = 20.4, lz = 0`)
        val ey = b.gy(20.4f, 0f)
        for (gz in floatArrayOf(-2.95f, 2.95f)) {
            b.addBox(MatId.STONE_LIGHT, 19.75f, ey - 0.16f, gz - 0.62f, 21.05f, ey + 3.85f, gz + 0.62f, 0.86f, 0.84f, 0.80f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            b.addBox(MatId.WALL_CREAM, 19.68f, ey + 3.84f, gz - 0.70f, 21.12f, ey + 4.10f, gz + 0.70f, 0.95f, 0.92f, 0.86f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        }
        b.addBox(MatId.ROOF_SLATE, 20.22f, ey + 3.55f, -2.95f, 20.58f, ey + 4.02f, 2.95f, 0.24f, 0.26f, 0.30f, 0.6f, CustomWorldMat.SMELTER_IRON)
    }

    // =========================================================================
    // 2. OCTAGONAL BASTION DRAFTING KEEP + CURVED BARREL-VAULT SAPPER SHED
    // =========================================================================
    private fun buildOctagonalKeepAndBarrelVaultHall(b: BrickFactoryMeshBuilder) {
        // --- A. WEST OCTAGONAL CRENELLATED BASTION KEEP (`lx = -11.4, lz = -8.6`) ---
        val kx = -11.4f; val kz = -8.6f
        val ky0 = b.gy(kx, kz) - 0.12f
        b.addShadowBlob(kx, kz, 6.4f, 6.4f, 0.48f, 14)

        // Massive battered octagonal fortress plinth & lower armored stone drum
        b.addCylinder(MatId.STONE_LIGHT, kx, ky0, kz, 5.25f, 4.75f, 1.45f, 8, 0.82f, 0.80f, 0.76f, CustomWorldMat.FORTRESS_ASHLAR)
        b.addCylinder(MatId.STONE_LIGHT, kx, ky0 + 1.42f, kz, 4.65f, 4.45f, 4.65f, 8, 0.88f, 0.86f, 0.82f, CustomWorldMat.PALACE_LIMESTONE)
        // 8 projecting stone corner buttress ribs around the octagonal tower!
        for (i in 0 until 8) {
            val a = TWO_PI * i / 8f
            val bx = kx + cos(a) * 4.55f
            val bz = kz + sin(a) * 4.55f
            b.addBox(MatId.STONE_LIGHT, bx - 0.38f, ky0 + 0.10f, bz - 0.38f, bx + 0.38f, ky0 + 6.10f, bz + 0.38f, 0.80f, 0.78f, 0.74f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        }
        // Corbeled machicolated gallery cornice & 8 crenellated battlement blocks
        b.addCylinder(MatId.WALL_CREAM, kx, ky0 + 6.02f, kz, 4.55f, 4.98f, 0.56f, 8, 0.94f, 0.91f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)
        b.addCylinder(MatId.STONE_LIGHT, kx, ky0 + 6.56f, kz, 4.92f, 4.92f, 0.92f, 8, 0.86f, 0.84f, 0.80f, CustomWorldMat.FORTRESS_ASHLAR)
        for (i in 0 until 16) {
            val a = TWO_PI * i / 16f
            val mx = kx + cos(a) * 4.68f
            val mz = kz + sin(a) * 4.68f
            b.addBox(MatId.STONE_LIGHT, mx - 0.36f, ky0 + 7.46f, mz - 0.36f, mx + 0.36f, ky0 + 8.05f, mz + 0.36f, 0.88f, 0.86f, 0.82f, 0.6f, CustomWorldMat.FORTRESS_ASHLAR)
        }

        // Glazed Upper Surveyor's Rotunda & Ribbed Verdigris Copper Cupola Dome!
        b.addCylinder(MatId.WALL_CREAM, kx, ky0 + 7.35f, kz, 3.15f, 3.05f, 1.55f, 8, 0.94f, 0.92f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
        // Dark glazed panoramic drafting windows encircling the rotunda
        b.addCylinder(MatId.ROOF_SLATE, kx, ky0 + 7.72f, kz, 3.14f, 3.14f, 0.82f, 8, 0.22f, 0.30f, 0.40f, CustomWorldMat.SMELTER_IRON, capTop = false)
        // Multi-tier bulbous copper surveyor's dome + brass optical transit spire + Royal Engineer pennant!
        b.addCylinder(MatId.ROOF_COPPER, kx, ky0 + 8.88f, kz, 3.25f, 2.55f, 0.95f, 12, 0.42f, 0.76f, 0.66f, capTop = false)
        b.addCylinder(MatId.ROOF_COPPER, kx, ky0 + 9.80f, kz, 2.55f, 1.25f, 0.95f, 12, 0.40f, 0.74f, 0.64f, capTop = false)
        b.addCylinder(MatId.ROOF_COPPER, kx, ky0 + 10.72f, kz, 1.25f, 0.14f, 0.72f, 12, 0.46f, 0.78f, 0.68f)
        // Brass surveyor's transit finial & royal cobalt-and-gold engineering pennant
        b.addCylinder(MatId.WALL_CREAM, kx, ky0 + 11.40f, kz, 0.08f, 0.05f, 2.25f, 8, 0.98f, 0.84f, 0.38f, CustomWorldMat.PALACE_GOLD)
        b.addSphere(MatId.WALL_CREAM, kx, ky0 + 11.88f, kz, 0.32f, 0.32f, 0.32f, 4, 8, 1.0f, 0.86f, 0.36f, CustomWorldMat.PALACE_GOLD)
        b.addQuad(
            MatId.WALL_CREAM,
            kx + 0.06f, ky0 + 12.60f, kz,
            kx + 2.15f, ky0 + 12.88f, kz + 0.15f,
            kx + 2.15f, ky0 + 13.45f, kz + 0.15f,
            kx + 0.06f, ky0 + 13.55f, kz,
            0f, 0f, 1f, 1f, 0.18f, 0.38f, 0.76f, doubleSided = true
        )
        // Heavy arched stone doorway on South face of the octagonal keep
        b.addBox(MatId.TIMBER_DARK, kx - 1.05f, ky0 + 0.40f, kz + 4.25f, kx + 1.05f, ky0 + 3.15f, kz + 4.82f, 0.56f, 0.42f, 0.30f, 0.6f)
        b.addBox(MatId.WALL_CREAM, kx - 1.32f, ky0 + 3.10f, kz + 4.20f, kx + 1.32f, ky0 + 3.45f, kz + 4.95f, 0.96f, 0.93f, 0.88f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)

        // --- B. CONNECTED CURVED BARREL-VAULT SAPPER ASSEMBLY HALL (`x = -5.8..13.4, z = -13.0..-4.6`) ---
        val hx0 = -5.8f; val hx1 = 13.4f
        val hz0 = -13.0f; val hz1 = -4.6f
        val hcz = (hz0 + hz1) * 0.5f // -8.8f
        val hHalfZ = (hz1 - hz0) * 0.5f // 4.2f
        val hy0 = b.gy(3.8f, hcz) - 0.10f
        b.addShadowBlob(3.8f, hcz, 10.6f, 5.2f, 0.46f, 12)

        val wallH = 3.85f
        // Stone plinth + North & East brick/ashlar walls (South face is wide open industrial assembly bays!)
        b.addBox(MatId.STONE_LIGHT, hx0, hy0 - 0.12f, hz0 - 0.12f, hx1 + 0.12f, hy0 + 0.48f, hz1 + 0.12f, 0.82f, 0.80f, 0.76f, 0.42f, CustomWorldMat.FORTRESS_ASHLAR)
        b.addBox(MatId.WALL_BRICK, hx0, hy0 + 0.46f, hz0, hx1, hy0 + wallH, hz0 + 0.46f, 0.82f, 0.62f, 0.52f, 0.42f, CustomWorldMat.SMELTER_BRICK)
        b.addBox(MatId.WALL_BRICK, hx1 - 0.46f, hy0 + 0.46f, hz0, hx1, hy0 + wallH, hz1, 0.82f, 0.62f, 0.52f, 0.42f, CustomWorldMat.SMELTER_BRICK)
        // Open South-facing riveted steel-and-brick structural piers (5 spacious assembly bays!)
        for (i in 0..4) {
            val px = hx0 + i * ((hx1 - hx0) / 4f)
            b.addBox(MatId.STONE_LIGHT, px - 0.34f, hy0 + 0.46f, hz1 - 0.46f, px + 0.34f, hy0 + wallH, hz1 + 0.08f, 0.86f, 0.84f, 0.80f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            b.addBox(MatId.ROOF_SLATE, px - 0.12f, hy0 + 0.46f, hz1 - 0.02f, px + 0.12f, hy0 + wallH + 0.12f, hz1 + 0.18f, 0.24f, 0.26f, 0.30f, 0.6f, CustomWorldMat.SMELTER_IRON)
        }
        // Overhead industrial I-beam hoist rail running along the open assembly hall
        b.addBox(MatId.ROOF_SLATE, hx0, hy0 + wallH - 0.32f, hz1 - 0.42f, hx1, hy0 + wallH + 0.08f, hz1 + 0.08f, 0.26f, 0.28f, 0.32f, 0.6f, CustomWorldMat.SMELTER_IRON)
        b.addBox(MatId.WALL_CREAM, 1.5f, hy0 + wallH - 0.58f, hcz - 0.18f, 5.5f, hy0 + wallH - 0.30f, hcz + 0.18f, 0.94f, 0.72f, 0.22f, 0.7f, CustomWorldMat.PALACE_GOLD)

        // SIGNATURE CURVED SEMI-CYLINDRICAL BARREL VAULT ROOF WITH EXPOSED STEEL ARCH RIBS!
        val vaultSegs = 12
        val vaultRad = hHalfZ + 0.38f
        val vaultRy = 3.15f
        for (i in 0 until vaultSegs) {
            val a0 = PI.toFloat() * i / vaultSegs
            val a1 = PI.toFloat() * (i + 1) / vaultSegs
            val zA = hcz - cos(a0) * vaultRad; val yA = hy0 + wallH + sin(a0) * vaultRy
            val zB = hcz - cos(a1) * vaultRad; val yB = hy0 + wallH + sin(a1) * vaultRy
            val shade = 0.84f + 0.16f * sin((a0 + a1) * 0.5f)
            b.addQuad(
                MatId.ROOF_SLATE,
                hx0 - 0.35f, yA, zA, hx1 + 0.35f, yA, zA,
                hx1 + 0.35f, yB, zB, hx0 - 0.35f, yB, zB,
                0f, i * 0.45f, (hx1 - hx0) * 0.35f, (i + 1) * 0.45f,
                shade * 0.90f, shade * 0.93f, shade * 0.98f,
                CustomWorldMat.PALACE_MANSARD, doubleSided = true
            )
            // Exposed riveted iron arch ribs at each bay pier + East semicircular skylight gable
            for (rIdx in 0..4) {
                val rx = hx0 + rIdx * ((hx1 - hx0) / 4f)
                b.addBeam(MatId.ROOF_SLATE, rx, yA + 0.08f, zA, rx, yB + 0.08f, zB, 0.11f, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
            }
            // Semicircular East glazed industrial gable window
            b.addTri(MatId.ROOF_SLATE, hx1 - 0.12f, hy0 + wallH, hcz, hx1 - 0.12f, yB, zB, hx1 - 0.12f, yA, zA, 0.5f, 0f, 1f, 1f, 0f, 1f, 0.28f, 0.36f, 0.44f, CustomWorldMat.SMELTER_IRON, doubleSided = true)
        }
        // Glazed ridge lantern skylight along top of barrel vault
        b.addBox(MatId.ROOF_SLATE, hx0 + 2.2f, hy0 + wallH + vaultRy - 0.10f, hcz - 0.72f, hx1 - 2.2f, hy0 + wallH + vaultRy + 0.62f, hcz + 0.72f, 0.32f, 0.40f, 0.48f, 0.6f, CustomWorldMat.SMELTER_IRON)
        b.addPitchedRoof(MatId.ROOF_COPPER, hx0 + 2.0f, hx1 - 2.0f, hcz - 0.78f, hcz + 0.78f, hy0 + wallH + vaultRy + 0.58f, hy0 + wallH + vaultRy + 1.12f, ridgeAlongX = true, overhang = 0.22f, r = 0.46f, g = 0.78f, b = 0.68f, custom = CustomWorldMat.NONE, includeGables = false)

        // Inside the Open Assembly Bay: Wooden Pontoon Boat Hull on Trestles + Architect's Drafting Blueprint Table!
        val bpY = hy0 + 0.48f
        // Wooden military pontoon boat hull being framed (`x = 2.5..8.8, z = -8.6`)
        for (tx in floatArrayOf(3.4f, 5.6f, 7.8f)) {
            b.addBox(MatId.TIMBER_DARK, tx - 0.12f, bpY, -9.8f, tx + 0.12f, bpY + 0.68f, -7.4f, 0.74f, 0.60f, 0.46f, 0.6f)
        }
        b.addBox(MatId.TIMBER_BARN, 2.6f, bpY + 0.68f, -9.55f, 8.6f, bpY + 1.48f, -7.65f, 0.88f, 0.74f, 0.56f, 0.55f)
        b.addBox(MatId.TIMBER_DARK, 2.8f, bpY + 1.28f, -9.40f, 8.4f, bpY + 1.54f, -7.80f, 0.52f, 0.40f, 0.30f, 0.6f)
        // Engineering Drafting Blueprint Table (`x = -3.8..-0.6, z = -7.6`) with bright blue blueprint parchment!
        b.addBox(MatId.TIMBER_DARK, -3.8f, bpY + 0.86f, -8.35f, -0.6f, bpY + 0.98f, -6.85f, 0.78f, 0.66f, 0.52f, 0.7f)
        for (lx in floatArrayOf(-3.65f, -0.75f)) {
            for (lz in floatArrayOf(-8.22f, -6.98f)) {
                b.addBox(MatId.TIMBER_DARK, lx - 0.06f, bpY, lz - 0.06f, lx + 0.06f, bpY + 0.88f, lz + 0.06f, 0.70f, 0.58f, 0.46f, 0.7f)
            }
        }
        b.addBox(MatId.WALL_CREAM, -3.45f, bpY + 0.98f, -8.12f, -0.95f, bpY + 1.03f, -7.08f, 0.24f, 0.52f, 0.88f, 0.8f)
    }

    // =========================================================================
    // 3. WATER-FILLED PONTOON BRIDGING TRENCH & A-FRAME PILE-DRIVER CRANE
    // =========================================================================
    private fun buildPontoonTrenchAndPileDriver(b: BrickFactoryMeshBuilder) {
        // Stone-lined Military Assault-Bridging Canal (`x = -16.6..-4.4, z = 4.0..10.6`)
        val cx0 = -16.6f; val cx1 = -4.4f
        val cz0 = 4.0f; val cz1 = 10.6f
        val cy0 = b.gy(-10.5f, 7.3f)
        b.addShadowBlob(-10.5f, 7.3f, 6.8f, 3.8f, 0.36f, 12)

        // Stone canal coping rims
        b.addBox(MatId.STONE_LIGHT, cx0, cy0 - 0.08f, cz0, cx1, cy0 + 0.46f, cz0 + 0.42f, 0.84f, 0.82f, 0.78f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        b.addBox(MatId.STONE_LIGHT, cx0, cy0 - 0.08f, cz1 - 0.42f, cx1, cy0 + 0.46f, cz1, 0.84f, 0.82f, 0.78f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        b.addBox(MatId.STONE_LIGHT, cx0, cy0 - 0.08f, cz0, cx0 + 0.42f, cy0 + 0.46f, cz1, 0.84f, 0.82f, 0.78f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        b.addBox(MatId.STONE_LIGHT, cx1 - 0.42f, cy0 - 0.08f, cz0, cx1, cy0 + 0.46f, cz1, 0.84f, 0.82f, 0.78f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        // Dark canal bed + real animated shimmering water plane!
        b.addBox(MatId.DIRT_ROAD, cx0 + 0.38f, cy0 + 0.02f, cz0 + 0.38f, cx1 - 0.38f, cy0 + 0.12f, cz1 - 0.38f, 0.32f, 0.36f, 0.38f, 0.5f, CustomWorldMat.PIG_MUD_GROUND)
        b.addWaterRect(cx0 + 0.40f, cz0 + 0.40f, cx1 - 0.40f, cz1 - 0.40f, cy0 + 0.34f, flowDir = 0.25f)

        // Half-Built Timber Pontoon & Trestle Assault Bridge spanning across the water!
        for (px in floatArrayOf(-12.6f, -9.8f, -7.2f)) {
            // Floating wooden pontoon hulls moored in the canal
            b.addBox(MatId.TIMBER_DARK, px - 0.65f, cy0 + 0.26f, cz0 + 1.25f, px + 0.65f, cy0 + 0.74f, cz1 - 1.25f, 0.72f, 0.58f, 0.44f, 0.6f)
        }
        // Heavy twin bridge stringer beams & oak deck planks laid 70% across the bridge!
        for (bz in floatArrayOf(6.1f, 8.5f)) {
            b.addBox(MatId.TIMBER_DARK, cx0 - 0.3f, cy0 + 0.72f, bz - 0.14f, -6.4f, cy0 + 0.94f, bz + 0.14f, 0.76f, 0.64f, 0.50f, 0.55f)
        }
        for (pIdx in 0 until 15) {
            val plX = cx0 + 0.15f + pIdx * 0.60f
            b.addBox(MatId.TIMBER_BARN, plX, cy0 + 0.94f, 5.75f, plX + 0.48f, cy0 + 1.06f, 8.85f, 0.90f, 0.78f, 0.62f, 0.7f)
        }

        // Tall Wooden A-Frame Timber Pile-Driver Crane standing beside the bridge head (`lx = -6.2, lz = 3.2`)
        val dx = -6.2f; val dz = 3.2f; val dy0 = b.gy(dx, dz)
        b.addBeam(MatId.TIMBER_DARK, dx - 1.35f, dy0, dz - 0.9f, dx, dy0 + 5.6f, dz + 1.55f, 0.12f, 0.74f, 0.60f, 0.46f)
        b.addBeam(MatId.TIMBER_DARK, dx + 1.35f, dy0, dz - 0.9f, dx, dy0 + 5.6f, dz + 1.55f, 0.12f, 0.74f, 0.60f, 0.46f)
        b.addBeam(MatId.TIMBER_DARK, dx, dy0, dz - 1.85f, dx, dy0 + 5.6f, dz + 1.55f, 0.10f, 0.70f, 0.56f, 0.42f)
        // Iron pulley block + hanging iron pile-driver ram suspended over the bridge!
        b.addBeam(MatId.TIMBER_BARN, dx, dy0 + 5.55f, dz + 1.55f, dx, dy0 + 2.35f, dz + 1.55f, 0.032f, 0.82f, 0.72f, 0.54f)
        b.addBox(MatId.ROOF_SLATE, dx - 0.34f, dy0 + 1.95f, dz + 1.22f, dx + 0.34f, dy0 + 2.68f, dz + 1.88f, 0.26f, 0.28f, 0.32f, 0.7f, CustomWorldMat.SMELTER_IRON)
    }

    // =========================================================================
    // 4. VAUBAN GABION EARTHWORKS, CHEVAUX-DE-FRISE, BREACH WALL & WAGON
    // =========================================================================
    private fun buildFortificationDrillYardAndProps(b: BrickFactoryMeshBuilder) {
        // --- A. ZIGZAG VAUBAN GABION & SANDBAG FORTIFICATION TRENCH (`x = 4.6..16.2, z = 4.2..9.6`) ---
        val fy0 = b.gy(10.5f, 6.8f)
        // Woven wicker gabion cylinders packed with earth forming an angled redoubt parapet!
        for (i in 0 until 8) {
            val gx = 5.4f + i * 1.38f
            val gz = if (i < 4) 5.2f + i * 0.45f else 6.8f - (i - 4) * 0.45f
            val gy = b.gy(gx, gz)
            b.addCylinder(MatId.TIMBER_BARN, gx, gy, gz, 0.52f, 0.52f, 1.28f, 10, 0.82f, 0.70f, 0.48f)
            b.addCylinder(MatId.DIRT_ROAD, gx, gy + 1.22f, gz, 0.48f, 0.42f, 0.16f, 8, 0.54f, 0.42f, 0.32f, CustomWorldMat.PIG_MUD_GROUND)
            // Stacked burlap sandbags reinforcing the gabion base
            b.addSphere(MatId.WALL_CREAM, gx, gy + 0.24f, gz + 0.66f, 0.54f, 0.22f, 0.26f, 4, 7, 0.86f, 0.80f, 0.64f, CustomWorldMat.STABLE_SAND)
            b.addSphere(MatId.WALL_CREAM, gx + 0.20f, gy + 0.56f, gz + 0.62f, 0.48f, 0.20f, 0.24f, 4, 7, 0.82f, 0.76f, 0.60f, CustomWorldMat.STABLE_SAND)
        }

        // 2 Spiked Oak Chevaux-de-Frise Anti-Cavalry Barricades in front of the redoubt!
        for (cx in floatArrayOf(7.4f, 13.4f)) {
            val cz = 9.4f; val cy = b.gy(cx, cz)
            b.addBeam(MatId.TIMBER_DARK, cx - 2.0f, cy + 0.78f, cz, cx + 2.0f, cy + 0.78f, cz, 0.14f, 0.72f, 0.58f, 0.44f)
            for (k in 0 until 6) {
                val sx = cx - 1.65f + k * 0.66f
                b.addBeam(MatId.TIMBER_BARN, sx, cy + 0.02f, cz - 0.85f, sx, cy + 1.56f, cz + 0.85f, 0.055f, 0.86f, 0.74f, 0.56f)
                b.addBeam(MatId.TIMBER_BARN, sx, cy + 0.02f, cz + 0.85f, sx, cy + 1.56f, cz - 0.85f, 0.055f, 0.86f, 0.74f, 0.56f)
            }
        }

        // --- B. PRACTICE STONE BREACH WALL WITH SCALING LADDERS (`lx = 16.4, lz = -7.8`) ---
        val wx = 16.4f; val wz = -7.8f; val wy = b.gy(wx, wz)
        b.addBox(MatId.STONE_LIGHT, wx - 0.65f, wy - 0.10f, wz - 3.6f, wx + 0.65f, wy + 3.45f, wz + 3.6f, 0.82f, 0.80f, 0.76f, 0.42f, CustomWorldMat.FORTRESS_ASHLAR)
        // Two wooden assault scaling ladders leaning against the breach wall
        for (lz in floatArrayOf(wz - 1.4f, wz + 1.4f)) {
            for (side in floatArrayOf(-0.34f, 0.34f)) {
                b.addBeam(MatId.TIMBER_BARN, wx - 2.15f, wy, lz + side, wx - 0.68f, wy + 3.55f, lz + side, 0.042f, 0.84f, 0.70f, 0.52f)
            }
            for (r in 1..7) {
                val f = r / 8f
                b.addBeam(MatId.TIMBER_BARN, wx - 2.15f + f * 1.47f, wy + f * 3.55f, lz - 0.34f, wx - 2.15f + f * 1.47f, wy + f * 3.55f, lz + 0.34f, 0.028f, 0.88f, 0.76f, 0.58f)
            }
        }

        // --- C. SURVEYOR'S BRASS TRIPOD THEODOLITE (`lx = 1.4, lz = 1.2`) & SAPPER POWDER KEGS ---
        val tx = 1.4f; val tz = 1.2f; val ty = b.gy(tx, tz)
        for (i in 0 until 3) {
            val a = TWO_PI * i / 3f
            b.addBeam(MatId.TIMBER_DARK, tx + cos(a) * 0.55f, ty, tz + sin(a) * 0.55f, tx, ty + 1.45f, tz, 0.032f, 0.76f, 0.62f, 0.46f)
        }
        b.addCylinder(MatId.WALL_CREAM, tx, ty + 1.42f, tz, 0.14f, 0.12f, 0.24f, 8, 1.0f, 0.84f, 0.34f, CustomWorldMat.PALACE_GOLD)
        b.addBeam(MatId.WALL_CREAM, tx - 0.32f, ty + 1.62f, tz, tx + 0.36f, ty + 1.66f, tz, 0.065f, 1.0f, 0.84f, 0.34f, CustomWorldMat.PALACE_GOLD)

        // Blasting-powder kegs & bridge-timber lumber stack beside the assembly hall (`lx = 15.8, lz = 0.8`)
        for (k in 0 until 4) {
            val kx = 14.8f + (k % 2) * 0.86f
            val kz = -1.6f + (k / 2) * 0.86f
            val ky = b.gy(kx, kz)
            b.addCylinder(MatId.TIMBER_DARK, kx, ky, kz, 0.34f, 0.34f, 0.92f, 10, 0.62f, 0.30f, 0.22f)
            b.addCylinder(MatId.ROOF_SLATE, kx, ky + 0.18f, kz, 0.355f, 0.355f, 0.08f, 10, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capTop = false)
            b.addCylinder(MatId.ROOF_SLATE, kx, ky + 0.72f, kz, 0.355f, 0.355f, 0.08f, 10, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }

        // Heavy 4-Wheeled Sapper Supply Cart loaded with bridge planks & gabions near the South Gate!
        b.addHeavyBrickCart(1.2f, 12.6f)
    }

    // =========================================================================
    // 5. ANIMATED COMBAT ENGINEER UNIT MESH & 8 ACTORS
    // =========================================================================
    private class WorkerPartBuf {
        var verts = FloatArray(8192)
        var size = 0
        private fun lin(c: Float): Float = (c.coerceIn(0f, 1f)).let { it * it }
        private fun ensure(addFloats: Int) {
            if (size + addFloats > verts.size) {
                var next = verts.size * 2
                while (next < size + addFloats) next *= 2
                verts = verts.copyOf(next)
            }
        }
        fun tri(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, bone: Int, r: Float, g: Float, b: Float) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len < 1e-6f) return
            nx /= len; ny /= len; nz /= len
            val lr = lin(r); val lg = lin(g); val lb = lin(b); val bf = bone.toFloat()
            ensure(33)
            var o = size
            verts[o] = x0; verts[o + 1] = y0; verts[o + 2] = z0; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = bf; verts[o + 7] = 0f; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb; o += 11
            verts[o] = x1; verts[o + 1] = y1; verts[o + 2] = z1; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = bf; verts[o + 7] = 0f; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb; o += 11
            verts[o] = x2; verts[o + 1] = y2; verts[o + 2] = z2; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = bf; verts[o + 7] = 0f; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb
            size = o + 11
        }
        fun quad(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float, bone: Int, r: Float, g: Float, b: Float) {
            tri(x0, y0, z0, x1, y1, z1, x2, y2, z2, bone, r, g, b)
            tri(x0, y0, z0, x2, y2, z2, x3, y3, z3, bone, r, g, b)
        }
        fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, bone: Int, r: Float, g: Float, b: Float) {
            quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, bone, r, g, b)
            quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, bone, r * 0.72f, g * 0.72f, b * 0.72f)
            quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, bone, r * 0.96f, g * 0.96f, b * 0.96f)
            quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, bone, r * 0.88f, g * 0.88f, b * 0.88f)
            quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, bone, r * 0.92f, g * 0.92f, b * 0.92f)
            quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, bone, r * 0.86f, g * 0.86f, b * 0.86f)
        }
        fun loft(rings: Array<FloatArray>, segs: Int, bone: Int, r: Float, g: Float, b: Float) {
            for (k in 0 until rings.size - 1) {
                val r0 = rings[k]; val r1 = rings[k + 1]
                for (i in 0 until segs) {
                    val a0 = TWO_PI * i / segs; val a1 = TWO_PI * (i + 1) / segs
                    val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                    val sh = 0.88f + 0.12f * (c0 * 0.5f + 0.5f)
                    quad(
                        r0[0] + c0 * r0[3], r0[1], r0[2] + s0 * r0[4],
                        r0[0] + c1 * r0[3], r0[1], r0[2] + s1 * r0[4],
                        r1[0] + c1 * r1[3], r1[1], r1[2] + s1 * r1[4],
                        r1[0] + c0 * r1[3], r1[1], r1[2] + s0 * r1[4],
                        bone, r * sh, g * sh, b * sh
                    )
                }
            }
        }
        fun sphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, stacks: Int, slices: Int, bone: Int, r: Float, g: Float, b: Float) {
            for (st in 0 until stacks) {
                val p0 = -PI.toFloat() * 0.5f + PI.toFloat() * st / stacks
                val p1 = -PI.toFloat() * 0.5f + PI.toFloat() * (st + 1) / stacks
                val cp0 = cos(p0); val sp0 = sin(p0); val cp1 = cos(p1); val sp1 = sin(p1)
                val sh = 0.86f + 0.14f * (sp0 * 0.5f + 0.5f)
                for (sl in 0 until slices) {
                    val t0 = TWO_PI * sl / slices; val t1 = TWO_PI * (sl + 1) / slices
                    val ct0 = cos(t0); val st0 = sin(t0); val ct1 = cos(t1); val st1 = sin(t1)
                    quad(
                        cx + rx * cp0 * ct0, cy + ry * sp0, cz + rz * cp0 * st0,
                        cx + rx * cp0 * ct1, cy + ry * sp0, cz + rz * cp0 * st1,
                        cx + rx * cp1 * ct1, cy + ry * sp1, cz + rz * cp1 * st1,
                        cx + rx * cp1 * ct0, cy + ry * sp1, cz + rz * cp1 * st0,
                        bone, r * sh, g * sh, b * sh
                    )
                }
            }
        }
        fun toArray(): FloatArray = verts.copyOf(size)
    }

    fun buildEngineerWorkerUnitMesh(): EngineerCampWorkerUnitMesh {
        val body = WorkerPartBuf()
        val coat = WorkerPartBuf()
        val prop = WorkerPartBuf()

        val skinR = 0.88f; val skinG = 0.70f; val skinB = 0.56f
        val bootR = 0.22f; val bootG = 0.17f; val bootB = 0.14f
        val trouserR = 0.24f; val trouserG = 0.27f; val trouserB = 0.34f
        val helmR = 0.34f; val helmG = 0.37f; val helmB = 0.42f // Steel sapper helmet with brass crest!

        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.106f
            body.sphere(lx, 0.048f, 0.045f, 0.060f, 0.048f, 0.116f, 4, 7, 0, bootR, bootG, bootB)
            body.loft(arrayOf(floatArrayOf(lx, 0.05f, 0f, 0.058f, 0.062f), floatArrayOf(lx, 0.36f, -0.004f, 0.068f, 0.072f)), 8, 0, bootR * 1.06f, bootG * 1.06f, bootB * 1.06f)
            body.loft(arrayOf(floatArrayOf(lx, 0.35f, -0.004f, 0.074f, 0.078f), floatArrayOf(lx, 0.58f, 0.006f, 0.080f, 0.084f), floatArrayOf(lx * 0.85f, 0.90f, 0f, 0.096f, 0.098f)), 9, 0, trouserR, trouserG, trouserB)
        }
        // Royal Engineer uniform tunic (coat) + leather cross-belt + steel sapper helmet + brass badge
        coat.loft(arrayOf(floatArrayOf(0f, 0.74f, 0f, 0.200f, 0.142f), floatArrayOf(0f, 1.04f, 0.005f, 0.188f, 0.136f), floatArrayOf(0f, 1.26f, 0.012f, 0.222f, 0.150f), floatArrayOf(0f, 1.42f, 0.008f, 0.234f, 0.140f), floatArrayOf(0f, 1.47f, 0.002f, 0.146f, 0.110f)), 12, 1, 0.94f, 0.94f, 0.94f)
        body.loft(arrayOf(floatArrayOf(0f, 0.84f, 0f, 0.208f, 0.156f), floatArrayOf(0f, 0.93f, 0f, 0.208f, 0.156f)), 10, 1, 0.24f, 0.16f, 0.11f)
        prop.box(-0.055f, 0.84f, 0.145f, 0.055f, 0.93f, 0.178f, 1, 0.94f, 0.78f, 0.30f)
        body.loft(arrayOf(floatArrayOf(0f, 1.45f, 0.006f, 0.058f, 0.060f), floatArrayOf(0f, 1.53f, 0.008f, 0.055f, 0.057f)), 8, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.93f)
        body.sphere(0f, 1.62f, 0.010f, 0.098f, 0.114f, 0.106f, 6, 10, 1, skinR, skinG, skinB)
        // Domed steel sapper morion/kepi helmet + brass front crest
        body.loft(arrayOf(floatArrayOf(0f, 1.67f, 0.006f, 0.132f, 0.138f), floatArrayOf(0f, 1.76f, 0.002f, 0.108f, 0.114f), floatArrayOf(0f, 1.83f, 0f, 0.020f, 0.020f)), 10, 1, helmR, helmG, helmB)
        prop.box(-0.028f, 1.70f, 0.105f, 0.028f, 1.78f, 0.135f, 1, 0.96f, 0.80f, 0.30f)

        for (idx in 0 until 2) {
            val isLeft = (idx == 0); val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.230f else -0.230f
            coat.sphere(ax, 1.37f, 0.004f, 0.070f, 0.070f, 0.070f, 4, 7, bone, 0.94f, 0.94f, 0.94f)
            coat.loft(arrayOf(floatArrayOf(ax, 1.36f, 0.004f, 0.062f, 0.064f), floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.056f, 0.058f)), 8, bone, 0.92f, 0.92f, 0.92f)
            body.loft(arrayOf(floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.050f, 0.052f), floatArrayOf(ax * 1.09f, 0.96f, 0.042f, 0.046f, 0.048f)), 7, bone, skinR, skinG, skinB)
            body.sphere(ax * 1.10f, 0.90f, 0.054f, 0.042f, 0.058f, 0.048f, 4, 6, bone, 0.28f, 0.20f, 0.14f)
        }
        // Forged Sapper Pickaxe held in Right Hand (Bone 3)
        body.box(-0.274f, 0.86f, -0.18f, -0.234f, 0.91f, 0.72f, 3, 0.62f, 0.44f, 0.26f)
        prop.box(-0.46f, 0.84f, 0.62f, -0.05f, 0.94f, 0.74f, 3, 0.46f, 0.50f, 0.56f)

        return EngineerCampWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildEngineerWorkerActors(): List<EngineerCampWorkerActor> {
        fun yawTo(x0: Float, z0: Float, x1: Float, z1: Float) = atan2(x1 - x0, z1 - z0)
        return listOf(
            // 3 Bridge Builders assembling the pontoon assault bridge & pile-driver
            EngineerCampWorkerActor(EngineerCampWorkerRole.BRIDGE_BUILDER, -8.2f, 2.6f, yawTo(-8.2f, 2.6f, -8.2f, 6.8f), 0.3f, 0, 0.20f, 0.36f, 0.64f),
            EngineerCampWorkerActor(EngineerCampWorkerRole.BRIDGE_BUILDER, -4.0f, 7.2f, yawTo(-4.0f, 7.2f, -8.5f, 7.2f), 1.8f, 0, 0.24f, 0.40f, 0.68f),
            EngineerCampWorkerActor(EngineerCampWorkerRole.BRIDGE_BUILDER, 5.4f, -3.2f, yawTo(5.4f, -3.2f, 5.4f, -8.6f), 3.4f, 0, 0.52f, 0.38f, 0.26f),
            // 2 Field Surveyors & Blueprint Officers at the brass theodolite & drafting bench
            EngineerCampWorkerActor(EngineerCampWorkerRole.FIELD_SURVEYOR, 1.4f, 2.3f, yawTo(1.4f, 2.3f, 1.4f, 1.2f), 0.9f, 0, 0.18f, 0.30f, 0.56f),
            EngineerCampWorkerActor(EngineerCampWorkerRole.FIELD_SURVEYOR, -2.2f, -5.8f, yawTo(-2.2f, -5.8f, -2.2f, -7.6f), 2.6f, 0, 0.72f, 0.24f, 0.22f),
            // 3 Sapper Haulers patrolling Loop 0 (Assembly Hall <-> Bastion) & Loop 1 (Fortification Yard)
            EngineerCampWorkerActor(EngineerCampWorkerRole.SAPPER_HAULER, -4.0f, -1.6f, 0.5f, 0.0f, 0, 0.26f, 0.44f, 0.66f),
            EngineerCampWorkerActor(EngineerCampWorkerRole.SAPPER_HAULER, 9.6f, -1.6f, 1.4f, 2.1f, 0, 0.46f, 0.40f, 0.34f),
            EngineerCampWorkerActor(EngineerCampWorkerRole.SAPPER_HAULER, 4.2f, 11.4f, 0.8f, 1.2f, 1, 0.22f, 0.38f, 0.62f)
        )
    }
}
