package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// Per-vertex interleaved layout: px, py, pz, nx, ny, nz, u, v, linear_cr, linear_cg, linear_cb (11 floats/vertex)
class FloatList(initialCapacity: Int = 16384) {
    var data = FloatArray(initialCapacity)
    var size = 0

    private fun ensure(add: Int) {
        if (size + add > data.size) {
            var next = if (data.size >= 262144) data.size + (data.size ushr 1) else data.size * 2
            while (next < size + add) next += max(16384, next ushr 1)
            data = data.copyOf(next)
        }
    }

    fun pushVertex(
        px: Float, py: Float, pz: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
        cr: Float, cg: Float, cb: Float
    ) {
        ensure(11)
        val i = size
        data[i] = px; data[i + 1] = py; data[i + 2] = pz
        data[i + 3] = nx; data[i + 4] = ny; data[i + 5] = nz
        data[i + 6] = u; data[i + 7] = v
        data[i + 8] = cr; data[i + 9] = cg; data[i + 10] = cb
        size = i + 11
    }

    fun toTrimmedArray(): FloatArray = if (data.size == size) data else data.copyOf(size)

    fun release() {
        data = FloatArray(0)
        size = 0
    }
}

data class SmokeOrigin(val x: Float, val y: Float, val z: Float)

data class SheepActor(
    val homeX: Float,
    val homeZ: Float,
    val pastureX: Float,
    val pastureZ: Float,
    val pastureHalfW: Float,
    val pastureHalfD: Float,
    val radius: Float,
    val speed: Float,
    val phase: Float
)

data class VillagerActor(
    val x1: Float, val z1: Float,
    val x2: Float, val z2: Float,
    val roadWidth: Float,
    var t: Float,
    var dir: Float,
    val speed: Float,
    val bobPhase: Float,
    val r: Float, val g: Float, val b: Float
)

data class VillageMeshData(
    val staticBatches: Map<MatId, FloatArray>,
    val smokeOrigins: List<SmokeOrigin>,
    val sheepActors: List<SheepActor>,
    val villagerActors: List<VillagerActor>,
    val smokeUnitMesh: FloatArray,
    val sheepUnitMesh: FloatArray,
    val villagerTunicUnitMesh: FloatArray,
    val villagerHeadUnitMesh: FloatArray,
    val carriageMeshes: CarriageUnitMeshes
)

/**
 * Precision 3D Anno 1800 European Village Diorama Mesh Builder.
 * Builds all 18 city blocks (144 detailed half-timbered townhouses & farmer cottages),
 * 5 landmarks (Market Hall & 10-stall Plaza, Festival Pavilion Park, Grain Farm & Silo,
 * Grand Green-Copper Warehouse, Potato Distillery), 6 sheep pastures with barns & wells,
 * golden wheat & plowed potato fields, spoked farm wagons, multi-lobe forests, and
 * sculpted organic unit meshes for grazing sheep, strolling villagers, and chimney smoke.
 */
class AnnoVillageBuilder {
    private val buckets = LinkedHashMap<MatId, FloatList>()
    private val smokeOrigins = ArrayList<SmokeOrigin>()
    private val sheepActors = ArrayList<SheepActor>()
    private val villagerActors = ArrayList<VillagerActor>()

    // Local group transform (position + Y rotation)
    private var gx = 0f
    private var gz = 0f
    private var gCos = 1f
    private var gSin = 0f

    private fun setGroup(x: Float, z: Float, rotY: Float = 0f) {
        gx = x; gz = z
        gCos = cos(rotY); gSin = sin(rotY)
    }

    private fun resetGroup() = setGroup(0f, 0f, 0f)

    private fun wx(lx: Float, lz: Float) = gx + lx * gCos + lz * gSin
    private fun wz(lx: Float, lz: Float) = gz - lx * gSin + lz * gCos
    private fun wnx(nx: Float, nz: Float) = nx * gCos + nz * gSin
    private fun wnz(nx: Float, nz: Float) = -nx * gSin + nz * gCos

    private fun bucket(mat: MatId): FloatList = buckets.getOrPut(mat) { FloatList(32768) }
    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    fun buildVillage(): VillageMeshData {
        buildGroundPlane()
        buildVillageDirtRoads()
        buildCityBlocks()
        buildMarketHallAndPlaza(AnnoLayout.marketPlaza.x, AnnoLayout.marketPlaza.z)
        buildFestivalPark(AnnoLayout.festivalPark.x, AnnoLayout.festivalPark.z)
        buildGrainFarmAndSilo(AnnoLayout.grainFarmX, AnnoLayout.grainFarmZ)
        buildGrandWarehouse(AnnoLayout.warehouseX, AnnoLayout.warehouseZ)
        buildDistilleryShed(AnnoLayout.distilleryX, AnnoLayout.distilleryZ)
        AnnoLayout.pastures.forEachIndexed { idx, p ->
            buildSheepBarnAndWell(p.x, p.z, idx + 1)
        }
        buildPastureFencesAndSheep()
        buildWheatField()
        buildPotatoField()
        buildCartsAndVillagers()
        buildForestsAndShrubs()

        val staticOut = LinkedHashMap<MatId, FloatArray>()
        val iter = buckets.entries.iterator()
        while (iter.hasNext()) {
            val (k, v) = iter.next()
            if (v.size > 0) staticOut[k] = v.toTrimmedArray()
            v.release()
            iter.remove()
        }
        return VillageMeshData(
            staticBatches = staticOut,
            smokeOrigins = smokeOrigins,
            sheepActors = sheepActors,
            villagerActors = villagerActors,
            smokeUnitMesh = buildSmokePuffUnitMesh(),
            sheepUnitMesh = buildSheepUnitMesh(),
            villagerTunicUnitMesh = buildVillagerTunicUnitMesh(),
            villagerHeadUnitMesh = buildVillagerHeadUnitMesh(),
            carriageMeshes = CarriageMeshBuilder.buildAll()
        )
    }

    private fun pushTri(
        mat: MatId,
        ax: Float, ay: Float, az: Float, au: Float, av: Float,
        bx: Float, by: Float, bz: Float, bu: Float, bv: Float,
        cx: Float, cy: Float, cz: Float, cu: Float, cv: Float,
        lr: Float = 1f, lg: Float = 1f, lb: Float = 1f,
        sa: Float = 1f, sb: Float = 1f, sc: Float = 1f,
        target: FloatList = bucket(mat)
    ) {
        val wax = wx(ax, az); val waz = wz(ax, az)
        val wbx = wx(bx, bz); val wbz = wz(bx, bz)
        val wcx = wx(cx, cz); val wcz = wz(cx, cz)
        val ux = wbx - wax; val uy = by - ay; val uz = wbz - waz
        val vx = wcx - wax; val vy = cy - ay; val vz = wcz - waz
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { ny = 1f }
        target.pushVertex(wax, ay, waz, nx, ny, nz, au, av, lr * sa, lg * sa, lb * sa)
        target.pushVertex(wbx, by, wbz, nx, ny, nz, bu, bv, lr * sb, lg * sb, lb * sb)
        target.pushVertex(wcx, cy, wcz, nx, ny, nz, cu, cv, lr * sc, lg * sc, lb * sc)
    }

    // Architectural box with per-vertex vertical AO (darker at base/under eaves, crisp at top)
    private fun addBox(
        mat: MatId,
        cx: Float, cy: Float, cz: Float,
        w: Float, h: Float, d: Float,
        lr: Float = 1f, lg: Float = 1f, lb: Float = 1f,
        uScale: Float = 1f, vScale: Float = 1f,
        botAO: Float = 0.80f, topAO: Float = 1.00f,
        target: FloatList = bucket(mat)
    ) {
        val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
        val y0 = cy - h * 0.5f; val y1 = cy + h * 0.5f
        val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f

        // +Z front
        pushTri(mat, x0, y0, z1, 0f, vScale, x1, y0, z1, uScale, vScale, x1, y1, z1, uScale, 0f, lr, lg, lb, botAO, botAO, topAO, target)
        pushTri(mat, x0, y0, z1, 0f, vScale, x1, y1, z1, uScale, 0f, x0, y1, z1, 0f, 0f, lr, lg, lb, botAO, topAO, topAO, target)
        // -Z back
        pushTri(mat, x1, y0, z0, 0f, vScale, x0, y0, z0, uScale, vScale, x0, y1, z0, uScale, 0f, lr, lg, lb, botAO, botAO, topAO, target)
        pushTri(mat, x1, y0, z0, 0f, vScale, x0, y1, z0, uScale, 0f, x1, y1, z0, 0f, 0f, lr, lg, lb, botAO, topAO, topAO, target)
        // +X right
        pushTri(mat, x1, y0, z1, 0f, vScale, x1, y0, z0, uScale, vScale, x1, y1, z0, uScale, 0f, lr, lg, lb, botAO, botAO, topAO, target)
        pushTri(mat, x1, y0, z1, 0f, vScale, x1, y1, z0, uScale, 0f, x1, y1, z1, 0f, 0f, lr, lg, lb, botAO, topAO, topAO, target)
        // -X left
        pushTri(mat, x0, y0, z0, 0f, vScale, x0, y0, z1, uScale, vScale, x0, y1, z1, uScale, 0f, lr, lg, lb, botAO, botAO, topAO, target)
        pushTri(mat, x0, y0, z0, 0f, vScale, x0, y1, z1, uScale, 0f, x0, y1, z0, 0f, 0f, lr, lg, lb, botAO, topAO, topAO, target)
        // +Y top
        pushTri(mat, x0, y1, z1, 0f, vScale, x1, y1, z1, uScale, vScale, x1, y1, z0, uScale, 0f, lr, lg, lb, topAO, topAO, topAO, target)
        pushTri(mat, x0, y1, z1, 0f, vScale, x1, y1, z0, uScale, 0f, x0, y1, z0, 0f, 0f, lr, lg, lb, topAO, topAO, topAO, target)
    }

    // Sloped pitched roof canopy (sloping down along +Z if slopeDirZ > 0, -Z if < 0, or +X if slopeAlongX)
    private fun addSlopedCanopy(
        mat: MatId,
        cx: Float, yHigh: Float, yLow: Float, cz: Float,
        w: Float, d: Float,
        slopeAxis: Int, // 0 = +Z down, 1 = -Z down, 2 = +X down, 3 = -X down
        thick: Float = 0.08f,
        lr: Float = 1f, lg: Float = 1f, lb: Float = 1f
    ) {
        val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
        val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
        val y00: Float; val y10: Float; val y11: Float; val y01: Float
        when (slopeAxis) {
            0 -> { y00 = yHigh; y10 = yHigh; y11 = yLow; y01 = yLow }  // slopes toward +Z
            1 -> { y00 = yLow; y10 = yLow; y11 = yHigh; y01 = yHigh }  // slopes toward -Z
            2 -> { y00 = yHigh; y10 = yLow; y11 = yLow; y01 = yHigh }  // slopes toward +X
            else -> { y00 = yLow; y10 = yHigh; y11 = yHigh; y01 = yLow } // slopes toward -X
        }
        val uS = max(1f, w * 0.55f)
        val vS = max(1f, d * 0.55f)

        // Top sloped surface (slight brightness lift at high edge, shaded at drip edge)
        val s00 = if (y00 > yLow + 0.01f) 1.02f else 0.86f
        val s10 = if (y10 > yLow + 0.01f) 1.02f else 0.86f
        val s11 = if (y11 > yLow + 0.01f) 1.02f else 0.86f
        val s01 = if (y01 > yLow + 0.01f) 1.02f else 0.86f
        pushTri(mat, x0, y01, z1, 0f, vS, x1, y11, z1, uS, vS, x1, y10, z0, uS, 0f, lr, lg, lb, s01, s11, s10)
        pushTri(mat, x0, y01, z1, 0f, vS, x1, y10, z0, uS, 0f, x0, y00, z0, 0f, 0f, lr, lg, lb, s01, s10, s00)

        // Solid fascia edge strips around all 4 sides so canopy has architectural thickness
        val t = thick
        val fS = 0.72f
        // Front (+Z)
        pushTri(MatId.TIMBER_DARK, x0, y01 - t, z1, 0f, 1f, x1, y11 - t, z1, 1f, 1f, x1, y11, z1, 1f, 0f, 1f, 1f, 1f, fS, fS, 0.85f)
        pushTri(MatId.TIMBER_DARK, x0, y01 - t, z1, 0f, 1f, x1, y11, z1, 1f, 0f, x0, y01, z1, 0f, 0f, 1f, 1f, 1f, fS, 0.85f, 0.85f)
        // Back (-Z)
        pushTri(MatId.TIMBER_DARK, x1, y10 - t, z0, 0f, 1f, x0, y00 - t, z0, 1f, 1f, x0, y00, z0, 1f, 0f, 1f, 1f, 1f, fS, fS, 0.85f)
        pushTri(MatId.TIMBER_DARK, x1, y10 - t, z0, 0f, 1f, x0, y00, z0, 1f, 0f, x1, y10, z0, 0f, 0f, 1f, 1f, 1f, fS, 0.85f, 0.85f)
        // Right (+X)
        pushTri(MatId.TIMBER_DARK, x1, y11 - t, z1, 0f, 1f, x1, y10 - t, z0, 1f, 1f, x1, y10, z0, 1f, 0f, 1f, 1f, 1f, fS, fS, 0.85f)
        pushTri(MatId.TIMBER_DARK, x1, y11 - t, z1, 0f, 1f, x1, y10, z0, 1f, 0f, x1, y11, z1, 0f, 0f, 1f, 1f, 1f, fS, 0.85f, 0.85f)
        // Left (-X)
        pushTri(MatId.TIMBER_DARK, x0, y00 - t, z0, 0f, 1f, x0, y01 - t, z1, 1f, 1f, x0, y01, z1, 1f, 0f, 1f, 1f, 1f, fS, fS, 0.85f)
        pushTri(MatId.TIMBER_DARK, x0, y00 - t, z0, 0f, 1f, x0, y01, z1, 1f, 0f, x0, y00, z0, 0f, 0f, 1f, 1f, 1f, fS, 0.85f, 0.85f)
    }

    // Architectural pitched gable roof with solid thick eaves, dark-timber bargeboards,
    // gable end wall triangles with under-eave AO, and sturdy ridge beam
    private fun addGableRoof(
        wallMat: MatId, roofMat: MatId,
        cx: Float, yBase: Float, cz: Float,
        w: Float, d: Float, roofH: Float,
        overhang: Float = 0.30f,
        alongZ: Boolean = true,
        stoneParapet: Boolean = false
    ) {
        val eaveThick = 0.11f
        val eaveAO = 0.84f
        val ridgeAO = 1.04f
        val trimMat = if (stoneParapet) MatId.STONE_LIGHT else MatId.TIMBER_DARK
        val bargeThick = if (stoneParapet) 0.16f else eaveThick
        val parapetLift = if (stoneParapet) 0.08f else 0f

        if (alongZ) {
            val hw = w * 0.5f
            val hd = d * 0.5f
            val xL = cx - hw - overhang; val xR = cx + hw + overhang
            val z0 = cz - hd - overhang; val z1 = cz + hd + overhang
            val yEave = yBase - overhang * (roofH / max(0.2f, hw)) * 0.50f
            val yTop = yBase + roofH
            val uTiles = max(1f, (d + overhang * 2f) * 0.54f)
            val vTiles = max(1f, hypot(hw + overhang, roofH) * 0.66f)

            // Left roof slope (-X facing)
            pushTri(roofMat, xL, yEave, z0, 0f, vTiles, xL, yEave, z1, uTiles, vTiles, cx, yTop, z1, uTiles, 0f, 1f, 1f, 1f, eaveAO, eaveAO, ridgeAO)
            pushTri(roofMat, xL, yEave, z0, 0f, vTiles, cx, yTop, z1, uTiles, 0f, cx, yTop, z0, 0f, 0f, 1f, 1f, 1f, eaveAO, ridgeAO, ridgeAO)
            // Right roof slope (+X facing)
            pushTri(roofMat, xR, yEave, z1, 0f, vTiles, xR, yEave, z0, uTiles, vTiles, cx, yTop, z0, uTiles, 0f, 1f, 1f, 1f, eaveAO, eaveAO, ridgeAO)
            pushTri(roofMat, xR, yEave, z1, 0f, vTiles, cx, yTop, z0, uTiles, 0f, cx, yTop, z1, 0f, 0f, 1f, 1f, 1f, eaveAO, ridgeAO, ridgeAO)

            // Solid eave fascia boards along left & right edges
            pushTri(MatId.TIMBER_DARK, xL, yEave - eaveThick, z0, 0f, 1f, xL, yEave - eaveThick, z1, 1f, 1f, xL, yEave, z1, 1f, 0f, 1f, 1f, 1f, 0.72f, 0.72f, 0.88f)
            pushTri(MatId.TIMBER_DARK, xL, yEave - eaveThick, z0, 0f, 1f, xL, yEave, z1, 1f, 0f, xL, yEave, z0, 0f, 0f, 1f, 1f, 1f, 0.72f, 0.88f, 0.88f)
            pushTri(MatId.TIMBER_DARK, xR, yEave - eaveThick, z1, 0f, 1f, xR, yEave - eaveThick, z0, 1f, 1f, xR, yEave, z0, 1f, 0f, 1f, 1f, 1f, 0.72f, 0.72f, 0.88f)
            pushTri(MatId.TIMBER_DARK, xR, yEave - eaveThick, z1, 0f, 1f, xR, yEave, z0, 1f, 0f, xR, yEave, z1, 0f, 0f, 1f, 1f, 1f, 0.72f, 0.88f, 0.88f)

            // Gable bargeboard / pale-stone parapet verge coping at front (+Z) & back (-Z) edges
            val yEaveTop = yEave + parapetLift
            val yPeakTop = yTop + parapetLift
            pushTri(trimMat, xL, yEave - bargeThick, z1, 0f, 1f, cx, yTop - bargeThick, z1, 1f, 1f, cx, yPeakTop, z1, 1f, 0f, 1f, 1f, 1f, 0.82f, 0.90f, 1.00f)
            pushTri(trimMat, xL, yEave - bargeThick, z1, 0f, 1f, cx, yPeakTop, z1, 1f, 0f, xL, yEaveTop, z1, 0f, 0f, 1f, 1f, 1f, 0.82f, 1.00f, 0.94f)
            pushTri(trimMat, cx, yTop - bargeThick, z1, 0f, 1f, xR, yEave - bargeThick, z1, 1f, 1f, xR, yEaveTop, z1, 1f, 0f, 1f, 1f, 1f, 0.90f, 0.82f, 0.94f)
            pushTri(trimMat, cx, yTop - bargeThick, z1, 0f, 1f, xR, yEaveTop, z1, 1f, 0f, cx, yPeakTop, z1, 0f, 0f, 1f, 1f, 1f, 0.90f, 0.94f, 1.00f)

            pushTri(trimMat, xR, yEave - bargeThick, z0, 0f, 1f, cx, yTop - bargeThick, z0, 1f, 1f, cx, yPeakTop, z0, 1f, 0f, 1f, 1f, 1f, 0.82f, 0.90f, 1.00f)
            pushTri(trimMat, xR, yEave - bargeThick, z0, 0f, 1f, cx, yPeakTop, z0, 1f, 0f, xR, yEaveTop, z0, 0f, 0f, 1f, 1f, 1f, 0.82f, 1.00f, 0.94f)
            pushTri(trimMat, cx, yTop - bargeThick, z0, 0f, 1f, xL, yEave - bargeThick, z0, 1f, 1f, xL, yEaveTop, z0, 1f, 0f, 1f, 1f, 1f, 0.90f, 0.82f, 0.94f)
            pushTri(trimMat, cx, yTop - bargeThick, z0, 0f, 1f, xL, yEaveTop, z0, 1f, 0f, cx, yPeakTop, z0, 0f, 0f, 1f, 1f, 1f, 0.90f, 0.94f, 1.00f)

            // Raised stone parapet thickness cap on top of front & back gable verges (Anno 1800 Worker signature!)
            if (stoneParapet) {
                val capD = 0.14f
                for (zCap in floatArrayOf(z1, z0)) {
                    val zIn = if (zCap > cz) zCap - capD else zCap + capD
                    val zA = min(zCap, zIn); val zB = max(zCap, zIn)
                    pushTri(MatId.STONE_LIGHT, xL, yEaveTop, zB, 0f, 1f, cx, yPeakTop, zB, 1f, 1f, cx, yPeakTop, zA, 1f, 0f, 1f, 1f, 1f, 0.96f, 1.04f, 1.04f)
                    pushTri(MatId.STONE_LIGHT, xL, yEaveTop, zB, 0f, 1f, cx, yPeakTop, zA, 1f, 0f, xL, yEaveTop, zA, 0f, 0f, 1f, 1f, 1f, 0.96f, 1.04f, 0.96f)
                    pushTri(MatId.STONE_LIGHT, cx, yPeakTop, zB, 0f, 1f, xR, yEaveTop, zB, 1f, 1f, xR, yEaveTop, zA, 1f, 0f, 1f, 1f, 1f, 1.04f, 0.96f, 0.96f)
                    pushTri(MatId.STONE_LIGHT, cx, yPeakTop, zB, 0f, 1f, xR, yEaveTop, zA, 1f, 0f, cx, yPeakTop, zA, 0f, 0f, 1f, 1f, 1f, 1.04f, 0.96f, 1.04f)
                }
            }

            // Front (+Z) & back (-Z) gable wall triangles (subtle under-eave AO near apex)
            pushTri(wallMat, cx - hw, yBase, cz + hd, 0f, 0.44f, cx + hw, yBase, cz + hd, 1f, 0.44f, cx, yTop - 0.04f, cz + hd, 0.5f, 0f, 1f, 1f, 1f, 0.94f, 0.94f, 0.84f)
            pushTri(wallMat, cx + hw, yBase, cz - hd, 0f, 0.44f, cx - hw, yBase, cz - hd, 1f, 0.44f, cx, yTop - 0.04f, cz - hd, 0.5f, 0f, 1f, 1f, 1f, 0.94f, 0.94f, 0.84f)

            // Ridge cap beam along apex
            addBox(if (stoneParapet) MatId.STONE_LIGHT else MatId.TIMBER_DARK, cx, yTop + 0.03f, cz, 0.16f, 0.14f, d + overhang * 2.10f, botAO = 0.86f, topAO = 1.04f)
        } else {
            val hw = w * 0.5f
            val hd = d * 0.5f
            val x0 = cx - hw - overhang; val x1 = cx + hw + overhang
            val zF = cz + hd + overhang; val zB = cz - hd - overhang
            val yEave = yBase - overhang * (roofH / max(0.2f, hd)) * 0.50f
            val yTop = yBase + roofH
            val uTiles = max(1f, (w + overhang * 2f) * 0.54f)
            val vTiles = max(1f, hypot(hd + overhang, roofH) * 0.66f)

            // Front (+Z facing) slope
            pushTri(roofMat, x0, yEave, zF, 0f, vTiles, x1, yEave, zF, uTiles, vTiles, x1, yTop, cz, uTiles, 0f, 1f, 1f, 1f, eaveAO, eaveAO, ridgeAO)
            pushTri(roofMat, x0, yEave, zF, 0f, vTiles, x1, yTop, cz, uTiles, 0f, x0, yTop, cz, 0f, 0f, 1f, 1f, 1f, eaveAO, ridgeAO, ridgeAO)
            // Back (-Z facing) slope
            pushTri(roofMat, x1, yEave, zB, 0f, vTiles, x0, yEave, zB, uTiles, vTiles, x0, yTop, cz, uTiles, 0f, 1f, 1f, 1f, eaveAO, eaveAO, ridgeAO)
            pushTri(roofMat, x1, yEave, zB, 0f, vTiles, x0, yTop, cz, uTiles, 0f, x1, yTop, cz, 0f, 0f, 1f, 1f, 1f, eaveAO, ridgeAO, ridgeAO)

            // Solid eave fascia boards along front & back edges
            pushTri(MatId.TIMBER_DARK, x0, yEave - eaveThick, zF, 0f, 1f, x1, yEave - eaveThick, zF, 1f, 1f, x1, yEave, zF, 1f, 0f, 1f, 1f, 1f, 0.72f, 0.72f, 0.88f)
            pushTri(MatId.TIMBER_DARK, x0, yEave - eaveThick, zF, 0f, 1f, x1, yEave, zF, 1f, 0f, x0, yEave, zF, 0f, 0f, 1f, 1f, 1f, 0.72f, 0.88f, 0.88f)
            pushTri(MatId.TIMBER_DARK, x1, yEave - eaveThick, zB, 0f, 1f, x0, yEave - eaveThick, zB, 1f, 1f, x0, yEave, zB, 1f, 0f, 1f, 1f, 1f, 0.72f, 0.72f, 0.88f)
            pushTri(MatId.TIMBER_DARK, x1, yEave - eaveThick, zB, 0f, 1f, x0, yEave, zB, 1f, 0f, x1, yEave, zB, 0f, 0f, 1f, 1f, 1f, 0.72f, 0.88f, 0.88f)

            // Gable bargeboard / pale-stone parapet verge coping at left (-X) & right (+X) edges
            val yEaveTop = yEave + parapetLift
            val yPeakTop = yTop + parapetLift
            pushTri(trimMat, x0, yEave - bargeThick, zB, 0f, 1f, x0, yTop - bargeThick, cz, 1f, 1f, x0, yPeakTop, cz, 1f, 0f, 1f, 1f, 1f, 0.82f, 0.90f, 1.00f)
            pushTri(trimMat, x0, yEave - bargeThick, zB, 0f, 1f, x0, yPeakTop, cz, 1f, 0f, x0, yEaveTop, zB, 0f, 0f, 1f, 1f, 1f, 0.82f, 1.00f, 0.94f)
            pushTri(trimMat, x0, yTop - bargeThick, cz, 0f, 1f, x0, yEave - bargeThick, zF, 1f, 1f, x0, yEaveTop, zF, 1f, 0f, 1f, 1f, 1f, 0.90f, 0.82f, 0.94f)
            pushTri(trimMat, x0, yTop - bargeThick, cz, 0f, 1f, x0, yEaveTop, zF, 1f, 0f, x0, yPeakTop, cz, 0f, 0f, 1f, 1f, 1f, 0.90f, 0.94f, 1.00f)

            pushTri(trimMat, x1, yEave - bargeThick, zF, 0f, 1f, x1, yTop - bargeThick, cz, 1f, 1f, x1, yPeakTop, cz, 1f, 0f, 1f, 1f, 1f, 0.82f, 0.90f, 1.00f)
            pushTri(trimMat, x1, yEave - bargeThick, zF, 0f, 1f, x1, yPeakTop, cz, 1f, 0f, x1, yEaveTop, zF, 0f, 0f, 1f, 1f, 1f, 0.82f, 1.00f, 0.94f)
            pushTri(trimMat, x1, yTop - bargeThick, cz, 0f, 1f, x1, yEave - bargeThick, zB, 1f, 1f, x1, yEaveTop, zB, 1f, 0f, 1f, 1f, 1f, 0.90f, 0.82f, 0.94f)
            pushTri(trimMat, x1, yTop - bargeThick, cz, 0f, 1f, x1, yEaveTop, zB, 1f, 0f, x1, yPeakTop, cz, 0f, 0f, 1f, 1f, 1f, 0.90f, 0.94f, 1.00f)

            if (stoneParapet) {
                val capW = 0.14f
                for (xCap in floatArrayOf(x0, x1)) {
                    val xIn = if (xCap > cx) xCap - capW else xCap + capW
                    val xA = min(xCap, xIn); val xB = max(xCap, xIn)
                    pushTri(MatId.STONE_LIGHT, xA, yEaveTop, zF, 0f, 1f, xB, yEaveTop, zF, 1f, 1f, xB, yPeakTop, cz, 1f, 0f, 1f, 1f, 1f, 0.96f, 0.96f, 1.04f)
                    pushTri(MatId.STONE_LIGHT, xA, yEaveTop, zF, 0f, 1f, xB, yPeakTop, cz, 1f, 0f, xA, yPeakTop, cz, 0f, 0f, 1f, 1f, 1f, 0.96f, 1.04f, 1.04f)
                    pushTri(MatId.STONE_LIGHT, xB, yEaveTop, zB, 0f, 1f, xA, yEaveTop, zB, 1f, 1f, xA, yPeakTop, cz, 1f, 0f, 1f, 1f, 1f, 0.96f, 0.96f, 1.04f)
                    pushTri(MatId.STONE_LIGHT, xB, yEaveTop, zB, 0f, 1f, xA, yPeakTop, cz, 1f, 0f, xB, yPeakTop, cz, 0f, 0f, 1f, 1f, 1f, 0.96f, 1.04f, 1.04f)
                }
            }

            // Left (-X) & right (+X) gable wall triangles
            pushTri(wallMat, cx - hw, yBase, cz - hd, 0f, 0.44f, cx - hw, yBase, cz + hd, 1f, 0.44f, cx - hw, yTop - 0.04f, cz, 0.5f, 0f, 1f, 1f, 1f, 0.94f, 0.94f, 0.84f)
            pushTri(wallMat, cx + hw, yBase, cz + hd, 0f, 0.44f, cx + hw, yBase, cz - hd, 1f, 0.44f, cx + hw, yTop - 0.04f, cz, 0.5f, 0f, 1f, 1f, 1f, 0.94f, 0.94f, 0.84f)

            // Ridge cap beam along X apex
            addBox(if (stoneParapet) MatId.STONE_LIGHT else MatId.TIMBER_DARK, cx, yTop + 0.03f, cz, w + overhang * 2.10f, 0.14f, 0.16f, botAO = 0.86f, topAO = 1.04f)
        }
    }

    // Smooth vertical cylinder with vertical contact AO and optional top cap
    private fun addCylinder(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        rBot: Float, rTop: Float, h: Float,
        segs: Int = 10,
        lr: Float = 1f, lg: Float = 1f, lb: Float = 1f,
        capTop: Boolean = true,
        botAO: Float = 0.78f, topAO: Float = 1.02f,
        target: FloatList = bucket(mat)
    ) {
        val y1 = y0 + h
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * TWO_PI
            val a1 = ((i + 1).toFloat() / segs) * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val u0 = i.toFloat() / segs; val u1 = (i + 1).toFloat() / segs

            val x00 = wx(cx + c0 * rBot, cz + s0 * rBot); val z00 = wz(cx + c0 * rBot, cz + s0 * rBot)
            val x10 = wx(cx + c1 * rBot, cz + s1 * rBot); val z10 = wz(cx + c1 * rBot, cz + s1 * rBot)
            val x01 = wx(cx + c0 * rTop, cz + s0 * rTop); val z01 = wz(cx + c0 * rTop, cz + s0 * rTop)
            val x11 = wx(cx + c1 * rTop, cz + s1 * rTop); val z11 = wz(cx + c1 * rTop, cz + s1 * rTop)

            val nx0 = wnx(c0, s0); val nz0 = wnz(c0, s0)
            val nx1 = wnx(c1, s1); val nz1 = wnz(c1, s1)

            // Outward CCW
            target.pushVertex(x00, y0, z00, nx0, 0.05f, nz0, u0, 1f, lr * botAO, lg * botAO, lb * botAO)
            target.pushVertex(x11, y1, z11, nx1, 0.05f, nz1, u1, 0f, lr * topAO, lg * topAO, lb * topAO)
            target.pushVertex(x10, y0, z10, nx1, 0.05f, nz1, u1, 1f, lr * botAO, lg * botAO, lb * botAO)

            target.pushVertex(x00, y0, z00, nx0, 0.05f, nz0, u0, 1f, lr * botAO, lg * botAO, lb * botAO)
            target.pushVertex(x01, y1, z01, nx0, 0.05f, nz0, u0, 0f, lr * topAO, lg * topAO, lb * topAO)
            target.pushVertex(x11, y1, z11, nx1, 0.05f, nz1, u1, 0f, lr * topAO, lg * topAO, lb * topAO)

            if (capTop && rTop > 0.01f) {
                val wcx = wx(cx, cz); val wcz = wz(cx, cz)
                target.pushVertex(wcx, y1, wcz, 0f, 1f, 0f, 0.5f, 0.5f, lr * topAO, lg * topAO, lb * topAO)
                target.pushVertex(x11, y1, z11, 0f, 1f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, lr * topAO, lg * topAO, lb * topAO)
                target.pushVertex(x01, y1, z01, 0f, 1f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, lr * topAO, lg * topAO, lb * topAO)
            }
        }
    }

    // Horizontal cylindrical spoked wooden cart wheel (axis along local X)
    private fun addCartWheel(cx: Float, cy: Float, cz: Float, radius: Float, width: Float, segs: Int = 10) {
        val x0 = cx - width * 0.5f
        val x1 = cx + width * 0.5f
        val mat = MatId.TIMBER_DARK
        val b = bucket(mat)
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * TWO_PI
            val a1 = ((i + 1).toFloat() / segs) * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val py0 = cy + s0 * radius; val pz0 = cz + c0 * radius
            val py1 = cy + s1 * radius; val pz1 = cz + c1 * radius
            val shade0 = 0.72f + 0.28f * (s0 * 0.5f + 0.5f)
            val shade1 = 0.72f + 0.28f * (s1 * 0.5f + 0.5f)
            // Outer rim tread
            pushTri(mat, x0, py0, pz0, 0f, 0f, x1, py0, pz0, 1f, 0f, x1, py1, pz1, 1f, 1f, 1f, 1f, 1f, shade0, shade0, shade1, b)
            pushTri(mat, x0, py0, pz0, 0f, 0f, x1, py1, pz1, 1f, 1f, x0, py1, pz1, 0f, 1f, 1f, 1f, 1f, shade0, shade1, shade1, b)
            // Side discs (+X and -X)
            pushTri(mat, x1, cy, cz, 0.5f, 0.5f, x1, py1, pz1, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, x1, py0, pz0, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, 1f, 1f, 1f, 0.90f, shade1, shade0, b)
            pushTri(mat, x0, cy, cz, 0.5f, 0.5f, x0, py0, pz0, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, x0, py1, pz1, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, 1f, 1f, 1f, 0.90f, shade0, shade1, b)
        }
    }

    // Pointed spire / conical roof with grounded base AO & sunlit peak
    private fun addCone(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        radius: Float, h: Float,
        segs: Int = 8,
        angleOffset: Float = 0f,
        lr: Float = 1f, lg: Float = 1f, lb: Float = 1f,
        botAO: Float = 0.82f, topAO: Float = 1.05f
    ) {
        val yTop = y0 + h
        for (i in 0 until segs) {
            val a0 = angleOffset + (i.toFloat() / segs) * TWO_PI
            val a1 = angleOffset + ((i + 1).toFloat() / segs) * TWO_PI
            pushTri(
                mat,
                cx + cos(a0) * radius, y0, cz + sin(a0) * radius, 0f, 1f,
                cx, yTop, cz, 0.5f, 0f,
                cx + cos(a1) * radius, y0, cz + sin(a1) * radius, 1f, 1f,
                lr, lg, lb,
                botAO, topAO, botAO
            )
        }
    }

    // Smooth Phong-shaded organic ellipsoid lobe (high-res SPHERE_RINGS=4, SPHERE_SEGS=8)
    private fun addSmoothLobe(
        mat: MatId,
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        cr: Float = 1f, cg: Float = 1f, cb: Float = 1f,
        aoStrength: Float = 0.36f,
        target: FloatList = bucket(mat)
    ) {
        val lr = lin(cr); val lg = lin(cg); val lb = lin(cb)
        val invRx = 1f / max(0.01f, rx)
        val invRy = 1f / max(0.01f, ry)
        val invRz = 1f / max(0.01f, rz)
        val minShade = 1f - aoStrength

        fun pushVert(idx: Int) {
            val ux = SPHERE_UNIT[idx]; val uy = SPHERE_UNIT[idx + 1]; val uz = SPHERE_UNIT[idx + 2]
            val u = SPHERE_UNIT[idx + 3]; val v = SPHERE_UNIT[idx + 4]
            var lnx = ux * invRx; var lny = uy * invRy; var lnz = uz * invRz
            val invLen = 1f / max(1e-5f, sqrt(lnx * lnx + lny * lny + lnz * lnz))
            lnx *= invLen; lny *= invLen; lnz *= invLen
            val nwx = wnx(lnx, lnz); val nwz = wnz(lnx, lnz)
            val shade = (minShade + aoStrength * (lny * 0.5f + 0.5f)).coerceIn(0.52f, 1.10f)
            target.pushVertex(
                wx(cx + ux * rx, cz + uz * rz), cy + uy * ry, wz(cx + ux * rx, cz + uz * rz),
                nwx, lny, nwz,
                u, v,
                lr * shade, lg * shade, lb * shade
            )
        }

        val stride = SPHERE_SEGS + 1
        for (r in 0 until SPHERE_RINGS) {
            val rowA = r * stride
            val rowB = (r + 1) * stride
            for (s in 0 until SPHERE_SEGS) {
                val ia = (rowA + s) * 5
                val ib = (rowB + s) * 5
                val ic = (rowB + s + 1) * 5
                val id = (rowA + s + 1) * 5
                if (r < SPHERE_RINGS - 1) { pushVert(ia); pushVert(ic); pushVert(ib) }
                if (r > 0) { pushVert(ia); pushVert(id); pushVert(ic) }
            }
        }
    }

    private fun buildGroundPlane() {
        resetGroup()
        val hw = AnnoLayout.WORLD_W * 0.5f
        val hd = AnnoLayout.WORLD_D * 0.5f
        val b = bucket(MatId.GROUND)
        b.pushVertex(-hw, 0f, -hd, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f)
        b.pushVertex(-hw, 0f, hd, 0f, 1f, 0f, 0f, 1f, 1f, 1f, 1f)
        b.pushVertex(hw, 0f, hd, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f)
        b.pushVertex(-hw, 0f, -hd, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f)
        b.pushVertex(hw, 0f, hd, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f)
        b.pushVertex(hw, 0f, -hd, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 1f)
    }

    /**
     * Builds ultra-high-resolution (1024px across road width!) photo-grade crushed-gravel, twin
     * pale compacted tracks & lush green center-grass median meshes across all 14 central village
     * roads, split cleanly at every '+' and 'T' intersection with rounded gravel junction aprons
     * (zero crossing overlap, zero bleed onto the cobblestone market plaza, strictly under buildings).
     */
    private fun buildVillageDirtRoads() {
        resetGroup()
        val roads = AnnoLayout.roads
        val vertRoads = roads.filter { abs(it.x2 - it.x1) < abs(it.z2 - it.z1) }
        val horizRoads = roads.filter { abs(it.x2 - it.x1) >= abs(it.z2 - it.z1) }

        // 1. Rounded crushed-gravel junction aprons at every vertical x horizontal intersection (y = 0.012)
        val juncBucket = bucket(MatId.DIRT_JUNCTION)
        data class Junc(val x: Float, val z: Float, val w: Float)
        val junctions = ArrayList<Junc>()
        for (vr in vertRoads) {
            val vx = vr.x1
            val vz0 = min(vr.z1, vr.z2) - 0.5f
            val vz1 = max(vr.z1, vr.z2) + 0.5f
            for (hr in horizRoads) {
                val hz = hr.z1
                val hx0 = min(hr.x1, hr.x2) - 0.5f
                val hx1 = max(hr.x1, hr.x2) + 0.5f
                if (vx in hx0..hx1 && hz in vz0..vz1) {
                    val jw = max(vr.w, hr.w)
                    junctions.add(Junc(vx, hz, jw))
                }
            }
        }

        val yJunc = 0.028f
        for (j in junctions) {
            val r = j.w * 0.84f
            val x0 = j.x - r; val x1 = j.x + r
            val z0 = j.z - r; val z1 = j.z + r
            juncBucket.pushVertex(x0, yJunc, z0, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f)
            juncBucket.pushVertex(x0, yJunc, z1, 0f, 1f, 0f, 0f, 1f, 1f, 1f, 1f)
            juncBucket.pushVertex(x1, yJunc, z1, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f)
            juncBucket.pushVertex(x0, yJunc, z0, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f)
            juncBucket.pushVertex(x1, yJunc, z1, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f)
            juncBucket.pushVertex(x1, yJunc, z0, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 1f)
        }

        // 2. Straight high-res muddy dirt & green-median road strips split cleanly between junctions (y = 0.036)
        val roadBucket = bucket(MatId.DIRT_ROAD)
        val yRoad = 0.036f
        fun emitStraightStrip(
            x1: Float, z1: Float,
            x2: Float, z2: Float,
            w: Float,
            fadeStartLen: Float,
            fadeEndLen: Float
        ) {
            val dx = x2 - x1; val dz = z2 - z1
            val len = hypot(dx, dz)
            if (len < 0.5f) return
            val dirX = dx / len; val dirZ = dz / len
            val perpX = -dirZ; val perpZ = dirX
            // Tightly fits 2.8-unit village street corridors without touching cobblestone plaza or house plinths
            val totalW = w * 1.18f
            val halfW = totalW * 0.5f
            val uRepeat = max(0.5f, len / (totalW * 1.18f))

            // Subdivide longitudinally (<=3.5u per quad) plus exact fade breakpoints for rock-solid depth rasterization
            val sStart = fadeStartLen.coerceIn(0f, len * 0.45f)
            val sEnd = (len - fadeEndLen.coerceIn(0f, len * 0.45f)).coerceAtLeast(sStart)
            val segs = max(2, (len / 3.5f).toInt() + 1)
            val rawDists = ArrayList<Float>(segs + 4)
            for (i in 0..segs) rawDists.add(len * (i.toFloat() / segs))
            if (sStart > 0.05f && sStart < len - 0.05f) rawDists.add(sStart)
            if (sEnd > sStart + 0.05f && sEnd < len - 0.05f) rawDists.add(sEnd)
            rawDists.sort()

            val dists = ArrayList<Float>(rawDists.size)
            for (d in rawDists) {
                if (dists.isEmpty() || d - dists.last() > 0.02f) dists.add(d)
            }
            if (dists.last() < len - 0.005f) dists.add(len)

            fun evalFade(d: Float): Float {
                var f = 1f
                if (sStart > 0.05f) f = min(f, (d / sStart).coerceIn(0f, 1f))
                val tail = len - sEnd
                if (tail > 0.05f) f = min(f, ((len - d) / tail).coerceIn(0f, 1f))
                return f
            }

            for (k in 0 until dists.size - 1) {
                val dA = dists[k]
                val dB = dists[k + 1]
                if (dB - dA < 0.01f) continue
                val fA = evalFade(dA)
                val fB = evalFade(dB)
                val uA = (dA / len) * uRepeat
                val uB = (dB / len) * uRepeat

                val ax0 = x1 + dirX * dA - perpX * halfW; val az0 = z1 + dirZ * dA - perpZ * halfW
                val ax1 = x1 + dirX * dA + perpX * halfW; val az1 = z1 + dirZ * dA + perpZ * halfW
                val bx0 = x1 + dirX * dB - perpX * halfW; val bz0 = z1 + dirZ * dB - perpZ * halfW
                val bx1 = x1 + dirX * dB + perpX * halfW; val bz1 = z1 + dirZ * dB + perpZ * halfW

                roadBucket.pushVertex(ax0, yRoad, az0, 0f, 1f, 0f, uA, 0f, fA, 1f, 1f)
                roadBucket.pushVertex(ax1, yRoad, az1, 0f, 1f, 0f, uA, 1f, fA, 1f, 1f)
                roadBucket.pushVertex(bx1, yRoad, bz1, 0f, 1f, 0f, uB, 1f, fB, 1f, 1f)
                roadBucket.pushVertex(ax0, yRoad, az0, 0f, 1f, 0f, uA, 0f, fA, 1f, 1f)
                roadBucket.pushVertex(bx1, yRoad, bz1, 0f, 1f, 0f, uB, 1f, fB, 1f, 1f)
                roadBucket.pushVertex(bx0, yRoad, bz0, 0f, 1f, 0f, uB, 0f, fB, 1f, 1f)
            }
        }

        fun hasJunctionAt(x: Float, z: Float): Boolean {
            for (j in junctions) {
                if (abs(j.x - x) < 0.6f && abs(j.z - z) < 0.6f) return true
            }
            return false
        }

        // Split vertical roads at intersecting horizontal roads (zero trim gap so strips cross-fade cleanly inside junction cores!)
        for (vr in vertRoads) {
            val vx = vr.x1
            val zMin = min(vr.z1, vr.z2)
            val zMax = max(vr.z1, vr.z2)
            val cuts = ArrayList<Float>()
            cuts.add(zMin)
            for (hr in horizRoads) {
                val hx0 = min(hr.x1, hr.x2) - 0.5f
                val hx1 = max(hr.x1, hr.x2) + 0.5f
                if (vx in hx0..hx1 && hr.z1 > zMin + 0.5f && hr.z1 < zMax - 0.5f) {
                    cuts.add(hr.z1)
                }
            }
            cuts.add(zMax)
            cuts.sort()
            for (i in 0 until cuts.size - 1) {
                val isFirst = i == 0
                val isLast = i == cuts.size - 2
                val c0 = cuts[i]
                val c1 = cuts[i + 1]
                if (c1 - c0 > 0.5f) {
                    val isNorthGateway = isFirst && abs(vx - 6.0f) < 0.5f && abs(c0 + 44.0f) < 0.5f
                    val isSouthGateway = isLast && abs(vx - 21.0f) < 0.5f && abs(c1 - 55.0f) < 0.5f
                    val fadeStart = when {
                        isNorthGateway -> 0f
                        !isFirst || hasJunctionAt(vx, c0) -> vr.w * 0.42f
                        else -> vr.w * 0.55f
                    }
                    val fadeEnd = when {
                        isSouthGateway -> 0f
                        !isLast || hasJunctionAt(vx, c1) -> vr.w * 0.42f
                        else -> vr.w * 0.55f
                    }
                    emitStraightStrip(vx, c0, vx, c1, vr.w, fadeStartLen = fadeStart, fadeEndLen = fadeEnd)
                }
            }
        }

        // Split horizontal roads at intersecting vertical roads
        for (hr in horizRoads) {
            val hz = hr.z1
            val xMin = min(hr.x1, hr.x2)
            val xMax = max(hr.x1, hr.x2)
            val cuts = ArrayList<Float>()
            cuts.add(xMin)
            for (vr in vertRoads) {
                val vz0 = min(vr.z1, vr.z2) - 0.5f
                val vz1 = max(vr.z1, vr.z2) + 0.5f
                if (hz in vz0..vz1 && vr.x1 > xMin + 0.5f && vr.x1 < xMax - 0.5f) {
                    cuts.add(vr.x1)
                }
            }
            cuts.add(xMax)
            cuts.sort()
            for (i in 0 until cuts.size - 1) {
                val isFirst = i == 0
                val isLast = i == cuts.size - 2
                val c0 = cuts[i]
                val c1 = cuts[i + 1]
                if (c1 - c0 > 0.5f) {
                    val isWestGateway = isFirst && abs(hz - 11.0f) < 0.5f && abs(c0 + 58.0f) < 0.5f
                    val isEastGateway = isLast && abs(hz - 11.0f) < 0.5f && abs(c1 - 53.0f) < 0.5f
                    val fadeStart = when {
                        isWestGateway -> 0f
                        !isFirst || hasJunctionAt(c0, hz) -> hr.w * 0.42f
                        else -> hr.w * 0.55f
                    }
                    val fadeEnd = when {
                        isEastGateway -> 0f
                        !isLast || hasJunctionAt(c1, hz) -> hr.w * 0.42f
                        else -> hr.w * 0.55f
                    }
                    emitStraightStrip(c0, hz, c1, hz, hr.w, fadeStartLen = fadeStart, fadeEndLen = fadeEnd)
                }
            }
        }
    }

    // Stepped 19th-century European brick chimney with stone crown + dual clay chimney pots
    private fun addChimney(cx: Float, yBase: Float, cz: Float, h: Float, addSmoke: Boolean) {
        addBox(MatId.CHIMNEY_BRICK, cx, yBase + h * 0.5f, cz, 0.40f, h, 0.40f, uScale = 0.6f, vScale = max(1f, h * 0.85f), botAO = 0.72f, topAO = 0.98f)
        addBox(MatId.STONE_LIGHT, cx, yBase + h + 0.05f, cz, 0.52f, 0.13f, 0.52f, botAO = 0.84f, topAO = 1.02f)
        addCylinder(MatId.CHIMNEY_BRICK, cx - 0.09f, yBase + h + 0.10f, cz, 0.085f, 0.07f, 0.24f, segs = 7)
        addCylinder(MatId.CHIMNEY_BRICK, cx + 0.09f, yBase + h + 0.10f, cz, 0.085f, 0.07f, 0.20f, segs = 7)
        if (addSmoke && smokeOrigins.size < 30) {
            smokeOrigins.add(SmokeOrigin(wx(cx, cz), yBase + h + 0.44f, wz(cx, cz)))
        }
    }

    private fun addCourtyardTree(cx: Float, cz: Float, scale: Float, seed: Int) {
        addPhotorealOakTree(
            cx = cx,
            cz = cz,
            scale = scale * 0.48f,
            seed = seed,
            sr = 0.96f + sin(seed * 2.1f) * 0.06f,
            sg = 1.00f + cos(seed * 1.7f) * 0.04f,
            sb = 0.90f,
            isCourtyard = true
        )
    }

    // Root-flared, organically tapered European tree trunk using photorealistic fissured bark (MatId.TREE_BARK)
    private fun addBarkTrunk(
        cx: Float, y0: Float, cz: Float,
        rBot: Float, rTop: Float, h: Float,
        flareAmt: Float, seed: Float, segs: Int = 10
    ) {
        val out = bucket(MatId.TREE_BARK)
        val stacks = 4
        val invH = 1f / max(0.01f, h)
        for (st in 0 until stacks) {
            val t0 = st.toFloat() / stacks
            val t1 = (st + 1).toFloat() / stacks
            val ly0 = y0 + h * t0
            val ly1 = y0 + h * t1
            val v0 = (1f - t0) * max(1.2f, h * 0.85f)
            val v1 = (1f - t1) * max(1.2f, h * 0.85f)
            val ao0 = 0.56f + 0.44f * t0
            val ao1 = 0.56f + 0.44f * t1
            val bendX0 = sin(t0 * 2.4f + seed) * rBot * 0.16f
            val bendZ0 = cos(t0 * 2.1f + seed * 1.3f) * rBot * 0.14f
            val bendX1 = sin(t1 * 2.4f + seed) * rBot * 0.16f
            val bendZ1 = cos(t1 * 2.1f + seed * 1.3f) * rBot * 0.14f
            val flare0 = (1f - t0).let { it * it * it } * flareAmt
            val flare1 = (1f - t1).let { it * it * it } * flareAmt

            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val u0 = (i.toFloat() / segs) * 2.0f
                val u1 = ((i + 1).toFloat() / segs) * 2.0f

                // 4 organic root buttresses gripping into the ground at base
                val root0 = 0.55f + 0.45f * cos(a0 * 4f + seed)
                val root1 = 0.55f + 0.45f * cos(a1 * 4f + seed)
                val rad00 = (rBot + (rTop - rBot) * t0) * (1f + flare0 * root0)
                val rad01 = (rBot + (rTop - rBot) * t0) * (1f + flare0 * root1)
                val rad10 = (rBot + (rTop - rBot) * t1) * (1f + flare1 * root0)
                val rad11 = (rBot + (rTop - rBot) * t1) * (1f + flare1 * root1)

                val p00x = cx + bendX0 + c0 * rad00; val p00z = cz + bendZ0 + s0 * rad00
                val p01x = cx + bendX0 + c1 * rad01; val p01z = cz + bendZ0 + s1 * rad01
                val p10x = cx + bendX1 + c0 * rad10; val p10z = cz + bendZ1 + s0 * rad10
                val p11x = cx + bendX1 + c1 * rad11; val p11z = cz + bendZ1 + s1 * rad11

                val n0x = wnx(c0, s0); val n0z = wnz(c0, s0)
                val n1x = wnx(c1, s1); val n1z = wnz(c1, s1)
                val tiltN = (rBot - rTop) * invH * 0.35f

                out.pushVertex(wx(p00x, p00z), ly0, wz(p00x, p00z), n0x, tiltN, n0z, u0, v0, ao0, ao0, ao0)
                out.pushVertex(wx(p01x, p01z), ly0, wz(p01x, p01z), n1x, tiltN, n1z, u1, v0, ao0, ao0, ao0)
                out.pushVertex(wx(p11x, p11z), ly1, wz(p11x, p11z), n1x, tiltN, n1z, u1, v1, ao1, ao1, ao1)

                out.pushVertex(wx(p00x, p00z), ly0, wz(p00x, p00z), n0x, tiltN, n0z, u0, v0, ao0, ao0, ao0)
                out.pushVertex(wx(p11x, p11z), ly1, wz(p11x, p11z), n1x, tiltN, n1z, u1, v1, ao1, ao1, ao1)
                out.pushVertex(wx(p10x, p10z), ly1, wz(p10x, p10z), n0x, tiltN, n0z, u0, v1, ao1, ao1, ao1)
            }
        }
    }

    // Real tapered 3D bark limb forking outward from trunk into canopy (MatId.TREE_BARK)
    private fun addBarkBranch(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        r0: Float, r1: Float, segs: Int = 6
    ) {
        val out = bucket(MatId.TREE_BARK)
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
        val ax = dx / len; val ay = dy / len; val az = dz / len
        // Build orthonormal basis (tx, ty, tz) and (bx, by, bz) perpendicular to branch axis
        var ux = 0f; var uy = 1f; var uz = 0f
        if (abs(ay) > 0.90f) { ux = 1f; uy = 0f }
        var tx = uy * az - uz * ay
        var ty = uz * ax - ux * az
        var tz = ux * ay - uy * ax
        val tLen = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-5f)
        tx /= tLen; ty /= tLen; tz /= tLen
        val bx = ay * tz - az * ty
        val by = az * tx - ax * tz
        val bz = ax * ty - ay * tx

        val vLen = max(0.8f, len * 0.9f)
        val ao0 = 0.72f; val ao1 = 0.86f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * TWO_PI
            val a1 = ((i + 1).toFloat() / segs) * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val n0lx = tx * c0 + bx * s0; val n0ly = ty * c0 + by * s0; val n0lz = tz * c0 + bz * s0
            val n1lx = tx * c1 + bx * s1; val n1ly = ty * c1 + by * s1; val n1lz = tz * c1 + bz * s1
            val u0 = i.toFloat() / segs; val u1 = (i + 1).toFloat() / segs

            val p00x = x0 + n0lx * r0; val p00y = y0 + n0ly * r0; val p00z = z0 + n0lz * r0
            val p01x = x0 + n1lx * r0; val p01y = y0 + n1ly * r0; val p01z = z0 + n1lz * r0
            val p10x = x1 + n0lx * r1; val p10y = y1 + n0ly * r1; val p10z = z1 + n0lz * r1
            val p11x = x1 + n1lx * r1; val p11y = y1 + n1ly * r1; val p11z = z1 + n1lz * r1

            val wn0x = wnx(n0lx, n0lz); val wn0z = wnz(n0lx, n0lz)
            val wn1x = wnx(n1lx, n1lz); val wn1z = wnz(n1lx, n1lz)

            out.pushVertex(wx(p00x, p00z), p00y, wz(p00x, p00z), wn0x, n0ly, wn0z, u0, vLen, ao0, ao0, ao0)
            out.pushVertex(wx(p01x, p01z), p01y, wz(p01x, p01z), wn1x, n1ly, wn1z, u1, vLen, ao0, ao0, ao0)
            out.pushVertex(wx(p11x, p11z), p11y, wz(p11x, p11z), wn1x, n1ly, wn1z, u1, 0f, ao1, ao1, ao1)

            out.pushVertex(wx(p00x, p00z), p00y, wz(p00x, p00z), wn0x, n0ly, wn0z, u0, vLen, ao0, ao0, ao0)
            out.pushVertex(wx(p11x, p11z), p11y, wz(p11x, p11z), wn1x, n1ly, wn1z, u1, 0f, ao1, ao1, ao1)
            out.pushVertex(wx(p10x, p10z), p10y, wz(p10x, p10z), wn0x, n0ly, wn0z, u0, 0f, ao1, ao1, ao1)
        }
    }

    // Gently cupped V-folded 3D botanical leaf bough spray (MatId.TREE_LEAVES) with AAA transferred spherical canopy normals!
    private fun addLeafBoughCard(
        bx: Float, by: Float, bz: Float,
        dirX: Float, dirY: Float, dirZ: Float,
        boughLen: Float, boughWid: Float,
        rollRad: Float,
        crownCx: Float, crownCy: Float, crownCz: Float,
        isConifer: Boolean, tileIdx: Int,
        lr: Float, lg: Float, lb: Float,
        innerAo: Float, tipAo: Float,
        cupDepth: Float = 0.19f
    ) {
        val out = bucket(MatId.TREE_LEAVES)
        val dLen = sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ).coerceAtLeast(1e-5f)
        val fx = dirX / dLen; val fy = dirY / dLen; val fz = dirZ / dLen

        // Lateral right vector perpendicular to growth axis, then rolled around growth axis
        var rx = -fz; var ry = 0f; var rz = fx
        val rLen = sqrt(rx * rx + rz * rz)
        if (rLen < 1e-4f) { rx = 1f; ry = 0f; rz = 0f } else { rx /= rLen; rz /= rLen }
        val ux0 = fy * rz - fz * ry
        val uy0 = fz * rx - fx * rz
        val uz0 = fx * ry - fy * rx
        val cr = cos(rollRad); val sr = sin(rollRad)
        val sx = rx * cr + ux0 * sr; val sy = ry * cr + uy0 * sr; val sz = rz * cr + uz0 * sr
        val ux = -rx * sr + ux0 * cr; val uy = -ry * sr + uy0 * cr; val uz = -rz * sr + uz0 * cr

        val hw = boughWid * 0.5f
        val cup = boughWid * cupDepth
        val droop = if (isConifer) -boughLen * 0.14f else -boughLen * 0.05f

        // 6 vertices forming a 2-panel gently arched & V-cupped 3D bough (zero flat-cardboard look from any angle!)
        val p0x = bx; val p0y = by; val p0z = bz
        val p1x = bx + fx * boughLen; val p1y = by + fy * boughLen + droop; val p1z = bz + fz * boughLen
        val pLx0 = p0x - sx * hw - ux * cup * 0.45f; val pLy0 = p0y - sy * hw - uy * cup * 0.45f; val pLz0 = p0z - sz * hw - uz * cup * 0.45f
        val pRx0 = p0x + sx * hw - ux * cup * 0.45f; val pRy0 = p0y + sy * hw - uy * cup * 0.45f; val pRz0 = p0z + sz * hw - uz * cup * 0.45f
        val pLx1 = p1x - sx * hw - ux * cup;         val pLy1 = p1y - sy * hw - uy * cup;         val pLz1 = p1z - sz * hw - uz * cup
        val pRx1 = p1x + sx * hw - ux * cup;         val pRy1 = p1y + sy * hw - uy * cup;         val pRz1 = p1z + sz * hw - uz * cup

        val col = ((tileIdx % 3) + 3) % 3
        val u0 = col / 3f + 0.008f
        val u1 = (col + 1) / 3f - 0.008f
        val uMid = (u0 + u1) * 0.5f
        val vTip = if (isConifer) 0.508f else 0.008f
        val vBase = if (isConifer) 0.992f else 0.492f

        fun pushBoughVert(lx: Float, ly: Float, lz: Float, u: Float, v: Float, ao: Float) {
            // AAA Transferred Spherical Canopy Normal: radiates smoothly outward from tree crown center!
            var nx = lx - crownCx
            var ny = (ly - crownCy) * 1.15f + 0.34f
            var nz = lz - crownCz
            val nl = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
            nx /= nl; ny /= nl; nz /= nl
            out.pushVertex(
                wx(lx, lz), ly, wz(lx, lz),
                wnx(nx, nz), ny, wnz(nx, nz),
                u, v,
                lr * ao, lg * ao, lb * ao
            )
        }

        // Left cupped bough half (2 triangles)
        pushBoughVert(pLx0, pLy0, pLz0, u0, vBase, innerAo * 0.94f)
        pushBoughVert(p0x,  p0y,  p0z,  uMid, vBase, innerAo)
        pushBoughVert(p1x,  p1y,  p1z,  uMid, vTip, tipAo)

        pushBoughVert(pLx0, pLy0, pLz0, u0, vBase, innerAo * 0.94f)
        pushBoughVert(p1x,  p1y,  p1z,  uMid, vTip, tipAo)
        pushBoughVert(pLx1, pLy1, pLz1, u0, vTip, tipAo * 0.96f)

        // Right cupped bough half (2 triangles)
        pushBoughVert(p0x,  p0y,  p0z,  uMid, vBase, innerAo)
        pushBoughVert(pRx0, pRy0, pRz0, u1, vBase, innerAo * 0.94f)
        pushBoughVert(pRx1, pRy1, pRz1, u1, vTip, tipAo * 0.96f)

        pushBoughVert(p0x,  p0y,  p0z,  uMid, vBase, innerAo)
        pushBoughVert(pRx1, pRy1, pRz1, u1, vTip, tipAo * 0.96f)
        pushBoughVert(p1x,  p1y,  p1z,  uMid, vTip, tipAo)
    }

    // Photorealistic European Oak Tree: Root-Flared Bark Trunk + Forking Limbs + Shaded Foliage Core + 3D Oak Bough Cards
    private fun addPhotorealOakTree(
        cx: Float, cz: Float, scale: Float, seed: Int,
        sr: Float, sg: Float, sb: Float, isCourtyard: Boolean = false
    ) {
        val fSeed = seed * 1.73f
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)

        // 1. Sculpted root-flared fissured bark trunk (MatId.TREE_BARK)
        addBarkTrunk(
            cx = cx, y0 = -0.06f * scale, cz = cz,
            rBot = 0.36f * scale, rTop = 0.17f * scale, h = 2.48f * scale,
            flareAmt = 0.36f, seed = fSeed, segs = if (isCourtyard) 8 else 10
        )

        // 2. Visible primary limbs forking up into the canopy lobes (MatId.TREE_BARK)
        val limbCount = if (isCourtyard) 3 else 4
        for (li in 0 until limbCount) {
            val ang = (li.toFloat() / limbCount) * TWO_PI + sin(fSeed + li * 2.1f) * 0.42f
            val yStart = (1.52f + (li % 2) * 0.24f) * scale
            val reach = (0.86f + (li % 2) * 0.18f) * scale
            val yEnd = (2.36f + (li % 2) * 0.26f) * scale
            addBarkBranch(
                cx, yStart, cz,
                cx + cos(ang) * reach, yEnd, cz + sin(ang) * reach,
                0.15f * scale, 0.065f * scale, segs = 5
            )
        }

        // 3. Compact shaded inner foliage core (MatId.FOLIAGE) - blocks light & casts rich natural rounded shadow
        val crS = sr * 0.80f; val cgS = sg * 0.84f; val cbS = sb * 0.78f
        addSmoothLobe(MatId.FOLIAGE, cx, 2.86f * scale, cz, 1.12f * scale, 0.86f * scale, 1.12f * scale, crS, cgS, cbS, aoStrength = 0.42f)
        addSmoothLobe(MatId.FOLIAGE, cx - 0.68f * scale, 2.42f * scale, cz + 0.40f * scale, 0.80f * scale, 0.66f * scale, 0.78f * scale, crS * 0.90f, cgS * 0.92f, cbS * 0.90f, aoStrength = 0.44f)
        addSmoothLobe(MatId.FOLIAGE, cx + 0.70f * scale, 2.46f * scale, cz - 0.36f * scale, 0.82f * scale, 0.68f * scale, 0.80f * scale, crS * 0.98f, cgS * 0.98f, cbS * 0.96f, aoStrength = 0.42f)
        if (!isCourtyard) {
            addSmoothLobe(MatId.FOLIAGE, cx + 0.36f * scale, 2.54f * scale, cz + 0.66f * scale, 0.76f * scale, 0.64f * scale, 0.76f * scale, crS * 0.93f, cgS * 0.94f, cbS * 0.92f, aoStrength = 0.42f)
            addSmoothLobe(MatId.FOLIAGE, cx - 0.42f * scale, 2.50f * scale, cz - 0.62f * scale, 0.78f * scale, 0.65f * scale, 0.76f * scale, crS * 0.88f, cgS * 0.90f, cbS * 0.88f, aoStrength = 0.44f)
            addSmoothLobe(MatId.FOLIAGE, cx + 0.08f * scale, 3.36f * scale, cz - 0.08f * scale, 0.76f * scale, 0.64f * scale, 0.76f * scale, crS * 1.04f, cgS * 1.04f, cbS * 1.00f, aoStrength = 0.38f)
        }

        // 4. Layered 3D alpha-cutout European Oak bough sprays bursting organically outward from the crown!
        val crownCy = 2.74f * scale
        val lowerN = if (isCourtyard) 5 else 8
        val midN   = if (isCourtyard) 5 else 9
        val topN   = if (isCourtyard) 3 else 7

        // Tier 1: Lower spreading oak boughs (rich overhanging silhouette over trunk & limbs)
        for (i in 0 until lowerN) {
            val ang = (i.toFloat() / lowerN) * TWO_PI + sin(fSeed + i * 1.9f) * 0.28f
            val rIn = 0.42f * scale
            val bx = cx + cos(ang) * rIn
            val bz = cz + sin(ang) * rIn
            val by = (2.06f + sin(fSeed + i * 2.7f) * 0.18f) * scale
            val pitch = 0.14f + sin(fSeed + i * 3.1f) * 0.14f
            val roll = sin(fSeed + i * 4.3f) * 0.52f
            addLeafBoughCard(
                bx, by, bz,
                cos(ang), pitch, sin(ang),
                boughLen = (1.38f + (i % 3) * 0.14f) * scale,
                boughWid = (1.18f + (i % 2) * 0.16f) * scale,
                rollRad = roll,
                crownCx = cx, crownCy = crownCy, crownCz = cz,
                isConifer = false, tileIdx = seed + i,
                lr = lr, lg = lg, lb = lb,
                innerAo = 0.56f, tipAo = 0.96f
            )
        }
        // Tier 2: Dense mid-crown leafy boughs (jagged organic mid silhouette)
        for (i in 0 until midN) {
            val ang = ((i + 0.5f) / midN) * TWO_PI + cos(fSeed + i * 2.3f) * 0.26f
            val rIn = 0.38f * scale
            val bx = cx + cos(ang) * rIn
            val bz = cz + sin(ang) * rIn
            val by = (2.68f + cos(fSeed + i * 2.1f) * 0.22f) * scale
            val pitch = 0.38f + sin(fSeed + i * 1.7f) * 0.16f
            val roll = cos(fSeed + i * 3.5f) * 0.58f
            addLeafBoughCard(
                bx, by, bz,
                cos(ang), pitch, sin(ang),
                boughLen = (1.36f + ((i + 1) % 3) * 0.13f) * scale,
                boughWid = (1.16f + (i % 2) * 0.15f) * scale,
                rollRad = roll,
                crownCx = cx, crownCy = crownCy, crownCz = cz,
                isConifer = false, tileIdx = seed + i + 1,
                lr = lr, lg = lg, lb = lb,
                innerAo = 0.66f, tipAo = 1.08f
            )
        }
        // Tier 3: Sunlit upper crown & apical bough tufts
        for (i in 0 until topN) {
            val ang = (i.toFloat() / topN) * TWO_PI + sin(fSeed * 1.3f + i * 2.6f) * 0.35f
            val rIn = 0.22f * scale
            val bx = cx + cos(ang) * rIn
            val bz = cz + sin(ang) * rIn
            val by = (3.24f + (i % 2) * 0.18f) * scale
            val pitch = 0.78f + (i % 3) * 0.14f
            val roll = sin(fSeed + i * 2.9f) * 0.65f
            addLeafBoughCard(
                bx, by, bz,
                cos(ang) * 0.72f, pitch, sin(ang) * 0.72f,
                boughLen = (1.14f + (i % 2) * 0.14f) * scale,
                boughWid = (1.02f + (i % 2) * 0.12f) * scale,
                rollRad = roll,
                crownCx = cx, crownCy = crownCy, crownCz = cz,
                isConifer = false, tileIdx = seed + i + 2,
                lr = lr, lg = lg, lb = lb,
                innerAo = 0.76f, tipAo = 1.15f
            )
        }
    }

    // Photorealistic Norway Spruce / Pine Conifer: Root-Flared Bark Trunk + Shaded Core + 22 Tiered Needle Bough Sprays
    private fun addPhotorealConiferTree(
        cx: Float, cz: Float, scale: Float, seed: Int,
        sr: Float, sg: Float, sb: Float
    ) {
        val fSeed = seed * 1.41f
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)

        // 1. Straight root-flared fissured bark trunk ascending into the spire
        addBarkTrunk(
            cx = cx, y0 = -0.06f * scale, cz = cz,
            rBot = 0.30f * scale, rTop = 0.08f * scale, h = 4.05f * scale,
            flareAmt = 0.28f, seed = fSeed, segs = 8
        )

        // 2. Slender shaded inner evergreen heart (MatId.FOLIAGE) for solid shadows & dense depth
        val crS = sr * 0.68f; val cgS = sg * 0.76f; val cbS = sb * 0.72f
        addSmoothLobe(MatId.FOLIAGE, cx, 1.56f * scale, cz, 0.92f * scale, 0.52f * scale, 0.92f * scale, crS * 0.86f, cgS * 0.88f, cbS * 0.88f, aoStrength = 0.44f)
        addSmoothLobe(MatId.FOLIAGE, cx, 2.38f * scale, cz, 0.76f * scale, 0.50f * scale, 0.76f * scale, crS * 0.92f, cgS * 0.94f, cbS * 0.92f, aoStrength = 0.42f)
        addSmoothLobe(MatId.FOLIAGE, cx, 3.16f * scale, cz, 0.58f * scale, 0.48f * scale, 0.58f * scale, crS * 0.98f, cgS * 1.00f, cbS * 0.98f, aoStrength = 0.38f)
        addSmoothLobe(MatId.FOLIAGE, cx, 3.88f * scale, cz, 0.38f * scale, 0.44f * scale, 0.38f * scale, crS * 1.04f, cgS * 1.06f, cbS * 1.02f, aoStrength = 0.34f)

        // 3. 5 Descending Whorls of Drooping 3D Conifer Needle Bough Fronds (MatId.TREE_LEAVES row 1)
        val crownCy = 2.65f * scale
        val whorls = arrayOf(
            // y, count, boughLen, boughWid, pitch, innerAo, tipAo
            floatArrayOf(1.55f, 6f, 1.62f, 1.16f, -0.30f, 0.54f, 0.92f),
            floatArrayOf(2.26f, 5f, 1.42f, 1.04f, -0.24f, 0.60f, 0.98f),
            floatArrayOf(2.96f, 5f, 1.18f, 0.90f, -0.16f, 0.66f, 1.04f),
            floatArrayOf(3.62f, 4f, 0.92f, 0.74f, -0.06f, 0.74f, 1.10f),
            floatArrayOf(4.18f, 3f, 0.68f, 0.58f,  0.22f, 0.82f, 1.16f)
        )
        for (wi in whorls.indices) {
            val w = whorls[wi]
            val cnt = w[1].toInt()
            val twist = wi * 0.58f + fSeed * 0.3f
            for (bi in 0 until cnt) {
                val ang = twist + (bi.toFloat() / cnt) * TWO_PI + sin(fSeed + wi * 3.1f + bi * 1.7f) * 0.18f
                val by = (w[0] + sin(fSeed + bi * 2.3f + wi) * 0.10f) * scale
                val rIn = 0.12f * scale
                addLeafBoughCard(
                    bx = cx + cos(ang) * rIn, by = by, bz = cz + sin(ang) * rIn,
                    dirX = cos(ang), dirY = w[4], dirZ = sin(ang),
                    boughLen = w[2] * scale,
                    boughWid = w[3] * scale,
                    rollRad = sin(fSeed + wi * 2.1f + bi * 3.4f) * 0.22f,
                    crownCx = cx, crownCy = crownCy, crownCz = cz,
                    isConifer = true, tileIdx = seed + wi + bi,
                    lr = lr, lg = lg, lb = lb,
                    innerAo = w[5], tipAo = w[6],
                    cupDepth = 0.14f
                )
            }
        }
        // Crossed apical spruce spire leader sprays
        for (ai in 0 until 2) {
            val ang = fSeed + ai * (PI.toFloat() * 0.5f)
            addLeafBoughCard(
                bx = cx, by = 4.22f * scale, bz = cz,
                dirX = cos(ang) * 0.14f, dirY = 0.98f, dirZ = sin(ang) * 0.14f,
                boughLen = 0.76f * scale, boughWid = 0.52f * scale,
                rollRad = ang,
                crownCx = cx, crownCy = crownCy, crownCz = cz,
                isConifer = true, tileIdx = seed + ai,
                lr = lr, lg = lg, lb = lb,
                innerAo = 0.84f, tipAo = 1.18f,
                cupDepth = 0.10f
            )
        }
    }

    // Photorealistic Woodland Shrub / Meadow Bush: Shaded Foliage Heart + 6 Radiating 3D Oak Leaf Sprays
    private fun addPhotorealShrub(x: Float, z: Float, sc: Float, seed: Int, sr: Float, sg: Float, sb: Float) {
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
        addSmoothLobe(MatId.FOLIAGE, x, 0.26f * sc, z, sc * 0.86f, sc * 0.52f, sc * 0.82f, sr * 0.78f, sg * 0.82f, sb * 0.76f, aoStrength = 0.42f)
        val fSeed = seed * 2.17f
        for (bi in 0 until 6) {
            val ang = (bi.toFloat() / 6f) * TWO_PI + sin(fSeed + bi * 1.9f) * 0.26f
            addLeafBoughCard(
                bx = x + cos(ang) * 0.10f * sc,
                by = (0.14f + (bi % 2) * 0.08f) * sc,
                bz = z + sin(ang) * 0.10f * sc,
                dirX = cos(ang), dirY = 0.44f + (bi % 2) * 0.20f, dirZ = sin(ang),
                boughLen = (1.16f + (bi % 2) * 0.16f) * sc,
                boughWid = (0.98f + (bi % 3) * 0.10f) * sc,
                rollRad = sin(fSeed + bi * 3.1f) * 0.48f,
                crownCx = x, crownCy = 0.34f * sc, crownCz = z,
                isConifer = false, tileIdx = seed + bi,
                lr = lr, lg = lg, lb = lb,
                innerAo = 0.58f, tipAo = 1.04f
            )
        }
    }

    private fun addBackyardFence(w: Float, yardD: Float, zStart: Float) {
        val hw = w * 0.48f
        for (sx in floatArrayOf(-1f, 1f)) {
            val x = sx * hw
            addBox(MatId.TIMBER_BARN, x, 0.18f, zStart - yardD * 0.5f, 0.05f, 0.06f, yardD)
            addBox(MatId.TIMBER_BARN, x, 0.36f, zStart - yardD * 0.5f, 0.05f, 0.06f, yardD)
            for (i in 0..2) addBox(MatId.TIMBER_DARK, x, 0.25f, zStart - (yardD * i) * 0.5f, 0.08f, 0.50f, 0.08f)
        }
        addBox(MatId.TIMBER_BARN, 0f, 0.18f, zStart - yardD, w * 0.96f, 0.06f, 0.05f)
        addBox(MatId.TIMBER_BARN, 0f, 0.36f, zStart - yardD, w * 0.96f, 0.06f, 0.05f)
        addBox(MatId.TIMBER_DARK, 0f, 0.25f, zStart - yardD, 0.08f, 0.50f, 0.08f)
    }

    // 1. ALL 18 RESIDENTIAL CITY BLOCKS (80 Anno 1800 Urban Worker Townhouses + 64 Warm-Roofed Farmer Cottages)
    private fun buildCityBlocks() {
        val rng = FastRng(180001)
        // Reference screenshot palette: predominantly dark charcoal-slate roofs + weathered brown roofs on urban worker blocks,
        // and warm ochre-tan / brown shingled roofs on eastern farmer cottage blocks!
        val urbanRoofs = arrayOf(MatId.ROOF_SLATE, MatId.ROOF_SLATE, MatId.ROOF_SLATE, MatId.ROOF_BROWN, MatId.ROOF_BROWN)
        val urbanWalls = arrayOf(MatId.WALL_BRICK, MatId.WALL_CREAM, MatId.WALL_BRICK, MatId.WALL_CREAM, MatId.WALL_WARM)
        val farmerRoofs = arrayOf(MatId.ROOF_TERRACOTTA, MatId.ROOF_BROWN, MatId.ROOF_TERRACOTTA, MatId.ROOF_BROWN, MatId.ROOF_THATCH)
        val farmerWalls = arrayOf(MatId.WALL_WARM, MatId.WALL_CREAM, MatId.WALL_WARM, MatId.TIMBER_BARN)

        var houseSeed = 1
        for (blk in AnnoLayout.cityBlocks) {
            val cols = 4; val rows = 2
            val cellW = blk.w / cols; val cellD = blk.d / rows
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val hx = blk.x - blk.w * 0.5f + (c + 0.5f) * cellW + (rng.nextFloat() - 0.5f) * 0.20f
                    val hz = blk.z - blk.d * 0.5f + (r + 0.5f) * cellD + (rng.nextFloat() - 0.5f) * 0.16f
                    var rotY = if (r == 0) PI.toFloat() else 0f
                    if (rng.nextFloat() < 0.26f) {
                        rotY += (if (rng.nextFloat() > 0.5f) 1f else -1f) * (PI.toFloat() * 0.5f)
                    }

                    if (blk.style == "urban") {
                        val w = 2.34f + rng.nextFloat() * 0.34f
                        val d = 2.00f + rng.nextFloat() * 0.28f
                        val stories = if (rng.nextFloat() > 0.45f) 3 else 2
                        val wallMat = urbanWalls[rng.nextInt(urbanWalls.size)]
                        val roofMat = urbanRoofs[rng.nextInt(urbanRoofs.size)]
                        buildEuropeanTownhouse(hx, hz, rotY, w, d, stories, wallMat, roofMat, houseSeed++)
                    } else {
                        val w = 2.24f + rng.nextFloat() * 0.34f
                        val d = 1.86f + rng.nextFloat() * 0.24f
                        val wallMat = farmerWalls[rng.nextInt(farmerWalls.size)]
                        val roofMat = farmerRoofs[rng.nextInt(farmerRoofs.size)]
                        buildFarmerCottage(hx, hz, rotY, w, d, wallMat, roofMat, houseSeed++)
                    }
                }
            }
        }
        resetGroup()
    }

    // Photorealistic Anno 1800 Worker Residence (3 architectural variants: Gable-Front Stone-Parapet Townhouse,
    // Cross-Gable Eave-Front Brick Residence, and L-Wing Courtyard Townhouse — matching the reference screenshot!)
    private fun buildEuropeanTownhouse(
        x: Float, z: Float, rotY: Float,
        w: Float, d: Float, stories: Int,
        wallMat: MatId, roofMat: MatId, seed: Int
    ) {
        setGroup(x, z, rotY)
        val variant = seed % 3
        val wallH = if (stories == 3) 2.95f else 2.22f
        val roofH = if (stories == 3) 1.72f else 1.54f
        val hasStoneParapet = wallMat != MatId.WALL_WARM || variant != 2

        // 1. Cut-stone ashlar foundation plinth + stepped front stone entry stoop
        addBox(MatId.STONE_LIGHT, 0f, 0.18f, 0f, w + 0.16f, 0.36f, d + 0.16f, uScale = 1.5f, vScale = 0.4f, botAO = 0.72f, topAO = 0.98f)
        addBox(MatId.STONE_LIGHT, 0f, 0.10f, d * 0.5f + 0.22f, 0.80f, 0.20f, 0.32f, botAO = 0.74f, topAO = 0.98f)

        // 2. Main weathered brick / stone-plaster house volume
        val vRep = if (stories == 3) 1.35f else 1.0f
        addBox(wallMat, 0f, 0.34f + wallH * 0.5f, 0f, w, wallH, d, uScale = 1.0f, vScale = vRep, botAO = 0.78f, topAO = 0.98f)

        // Stone corner pilasters / belt course (or dark oak framing for warm-plaster houses)
        val trimMat = if (wallMat == MatId.WALL_WARM) MatId.TIMBER_DARK else MatId.STONE_LIGHT
        addBox(trimMat, 0f, 0.34f + wallH * 0.50f, 0f, w + 0.12f, 0.10f, d + 0.12f, botAO = 0.78f, topAO = 0.98f)
        addBox(MatId.STONE_LIGHT, 0f, 0.34f + wallH - 0.04f, 0f, w + 0.16f, 0.10f, d + 0.16f, botAO = 0.76f, topAO = 0.96f)

        // 3. Steep Anno 1800 pitched slate/brown gable roof with crisp stone parapet coping + dormer / cross-gable
        if (variant == 1) {
            // Variant 1: Eave-front steep gable roof (ridge parallel to street) + projecting central front cross-gable wing!
            addGableRoof(wallMat, roofMat, 0f, 0.34f + wallH, 0f, w, d, roofH, overhang = 0.24f, alongZ = false, stoneParapet = hasStoneParapet)
            val wingW = w * 0.46f
            val wingD = d * 0.56f
            val wingZ = d * 0.26f
            addBox(wallMat, 0f, 0.34f + wallH * 0.5f, wingZ, wingW, wallH + 0.10f, wingD, uScale = 0.6f, vScale = vRep)
            addGableRoof(wallMat, roofMat, 0f, 0.34f + wallH + 0.08f, wingZ, wingW, wingD, roofH * 0.78f, overhang = 0.16f, alongZ = true, stoneParapet = hasStoneParapet)
        } else {
            // Variant 0 & 2: Steep gable-front roof facing street (signature middle-block Anno 1800 silhouette!)
            addGableRoof(wallMat, roofMat, 0f, 0.34f + wallH, 0f, w, d, roofH, overhang = 0.24f, alongZ = true, stoneParapet = hasStoneParapet)
            // Protruding gabled roof attic dormer on the side slope
            val dormSide = if (seed % 2 == 0) 1f else -1f
            val dormX = dormSide * (w * 0.27f)
            val dormY = 0.34f + wallH + roofH * 0.42f
            val dormZ = ((seed % 3) - 1) * 0.22f
            addBox(wallMat, dormX, dormY, dormZ, 0.62f, 0.58f, 0.62f, uScale = 0.5f, vScale = 0.5f, botAO = 0.82f, topAO = 0.98f)
            addGableRoof(wallMat, roofMat, dormX, dormY + 0.29f, dormZ, 0.68f, 0.66f, 0.36f, overhang = 0.09f, alongZ = false, stoneParapet = false)
        }

        // 4. Attached lower rear/side kitchen or workshop extension wing (gives rich Anno 1800 multi-volume footprint!)
        val wingSide = if (seed % 2 == 0) -1f else 1f
        if (variant == 2) {
            // Side lower L-wing with its own pitched gable roof
            val extW = 0.82f; val extD = d * 0.66f; val extH = wallH * 0.64f
            val extX = wingSide * (w * 0.5f + extW * 0.42f)
            addBox(MatId.STONE_LIGHT, extX, 0.14f, -0.18f, extW + 0.10f, 0.28f, extD + 0.10f)
            addBox(wallMat, extX, 0.28f + extH * 0.5f, -0.18f, extW, extH, extD, uScale = 0.6f, vScale = 0.7f)
            addGableRoof(wallMat, roofMat, extX, 0.28f + extH, -0.18f, extW, extD, 0.62f, overhang = 0.14f, alongZ = false)
        } else {
            // Rear lower lean-to kitchen annex with sloped roof extending into the backyard
            val annexW = w * 0.54f; val annexD = 0.68f; val annexH = 1.38f
            val annexX = wingSide * (w * 0.20f)
            val annexZ = -d * 0.5f - annexD * 0.46f
            addBox(MatId.STONE_LIGHT, annexX, 0.12f, annexZ, annexW + 0.08f, 0.24f, annexD + 0.08f)
            addBox(wallMat, annexX, 0.24f + annexH * 0.5f, annexZ, annexW, annexH, annexD, uScale = 0.6f, vScale = 0.65f)
            addSlopedCanopy(roofMat, annexX, 0.24f + annexH + 0.30f, 0.24f + annexH - 0.04f, annexZ - 0.04f, annexW + 0.18f, annexD + 0.22f, slopeAxis = 1, thick = 0.07f)
        }

        // 5. Crisp 3D stone window lintels/sills + recessed dark timber door + entrance canopy
        val levels = if (stories == 3) floatArrayOf(1.16f, 2.06f, 2.86f) else floatArrayOf(1.24f, 2.08f)
        for (wy in levels) {
            for (wx in floatArrayOf(-w * 0.27f, w * 0.27f)) {
                addBox(MatId.STONE_LIGHT, wx, wy - 0.20f, d * 0.5f + 0.05f, 0.46f, 0.07f, 0.12f)
                addBox(MatId.STONE_LIGHT, wx, wy + 0.24f, d * 0.5f + 0.04f, 0.48f, 0.08f, 0.11f)
            }
        }
        addBox(MatId.TIMBER_DARK, 0f, 0.80f, d * 0.5f + 0.03f, 0.52f, 0.94f, 0.10f)
        addSlopedCanopy(roofMat, 0f, 1.48f, 1.28f, d * 0.5f + 0.28f, 0.94f, 0.62f, slopeAxis = 0, thick = 0.07f)
        for (sx in floatArrayOf(-0.36f, 0.36f)) {
            addBox(MatId.TIMBER_DARK, sx, 0.78f, d * 0.5f + 0.48f, 0.07f, 1.04f, 0.07f)
        }

        // 6. Tall stepped brick chimney with twin clay pots + locked backyard fence, tree & crates
        val chX = (if (seed % 2 == 0) -1f else 1f) * (w * 0.24f)
        addChimney(chX, 0.34f + wallH - 0.10f, -d * 0.18f, roofH + 0.82f, addSmoke = seed % 5 == 0)
        addBackyardFence(w, 0.95f, -d * 0.5f)
        if (seed % 3 != 0) {
            addCourtyardTree(-wingSide * (w * 0.28f), -d * 0.5f - 0.55f, 0.64f + (seed % 4) * 0.07f, seed)
        }
        addBox(MatId.TIMBER_BARN, -wingSide * (w * 0.22f), 0.17f, -d * 0.5f - 0.36f, 0.40f, 0.34f, 0.36f)
    }

    // Photorealistic Anno 1800 Farmer Cottage (warm ochre-tan / weathered brown shingled roof + half-timbered plaster + side shed)
    private fun buildFarmerCottage(
        x: Float, z: Float, rotY: Float,
        w: Float, d: Float,
        wallMat: MatId, roofMat: MatId, seed: Int
    ) {
        setGroup(x, z, rotY)
        val wallH = 1.62f
        val roofH = 1.32f

        addBox(MatId.STONE_LIGHT, 0f, 0.14f, 0f, w + 0.14f, 0.28f, d + 0.14f, uScale = 1.4f, vScale = 0.35f, botAO = 0.72f, topAO = 0.98f)
        addBox(wallMat, 0f, 0.26f + wallH * 0.5f, 0f, w, wallH, d, uScale = 1.0f, vScale = 0.85f, botAO = 0.78f, topAO = 0.96f)
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                addBox(MatId.TIMBER_DARK, sx * (w * 0.49f), 0.26f + wallH * 0.5f, sz * (d * 0.49f), 0.12f, wallH, 0.12f)
            }
        }
        addGableRoof(MatId.WALL_CREAM, roofMat, 0f, 0.26f + wallH, 0f, w, d, roofH, overhang = 0.32f, alongZ = true, stoneParapet = false)

        // Small cozy roof dormer on every second farmer cottage
        if (seed % 2 == 0) {
            val dormSide = if (seed % 4 == 0) -1f else 1f
            val dormX = dormSide * (w * 0.24f)
            val dormY = 0.26f + wallH + roofH * 0.38f
            addBox(MatId.WALL_CREAM, dormX, dormY, 0.08f, 0.54f, 0.48f, 0.54f, uScale = 0.5f, vScale = 0.5f)
            addGableRoof(MatId.WALL_CREAM, roofMat, dormX, dormY + 0.24f, 0.08f, 0.58f, 0.58f, 0.30f, overhang = 0.08f, alongZ = false)
        }

        // Attached side wooden lean-to shed with sloped roof
        addBox(MatId.TIMBER_BARN, w * 0.5f + 0.36f, 0.51f, -0.1f, 0.76f, 1.02f, d * 0.65f, botAO = 0.76f, topAO = 0.94f)
        addSlopedCanopy(roofMat, w * 0.5f + 0.42f, 1.24f, 0.96f, -0.1f, 0.96f, d * 0.76f, slopeAxis = 2, thick = 0.08f)

        // Front porch door & pitched canopy + brick chimney + locked backyard fence & tree
        addBox(MatId.TIMBER_DARK, -0.2f, 0.68f, d * 0.5f + 0.03f, 0.46f, 0.86f, 0.08f)
        addSlopedCanopy(roofMat, -0.2f, 1.32f, 1.14f, d * 0.5f + 0.26f, 0.88f, 0.56f, slopeAxis = 0, thick = 0.06f)
        addChimney(-w * 0.22f, 0.26f + wallH - 0.10f, -0.18f, roofH + 0.72f, addSmoke = seed % 6 == 0)
        addBackyardFence(w + 0.4f, 0.95f, -d * 0.5f)
        if (seed % 2 == 0) addCourtyardTree(0.35f, -d * 0.5f - 0.55f, 0.62f, seed)
    }

    // 2. CENTRAL ANNO 1800 MARKET HALL (Cruciform T-Roof Slate Hall + Arched Timber Entry + 10 Striped Stalls!)
    private fun buildMarketHallAndPlaza(cx: Float, cz: Float) {
        setGroup(cx, cz, 0f)
        val hallW = 7.6f; val hallD = 3.6f; val hallH = 2.65f
        addBox(MatId.STONE_LIGHT, 0f, 0.21f, -2.1f, hallW + 0.40f, 0.42f, hallD + 0.40f, uScale = 3.0f, vScale = 0.4f, botAO = 0.72f, topAO = 0.98f)
        addBox(MatId.WALL_CREAM, 0f, 0.40f + hallH * 0.5f, -2.1f, hallW, hallH, hallD, uScale = 2.5f, vScale = 1.0f, botAO = 0.80f, topAO = 0.98f)
        addBox(MatId.TIMBER_DARK, 0f, 0.40f + hallH * 0.52f, -2.1f, hallW + 0.14f, 0.12f, hallD + 0.14f)
        addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, 0f, 0.40f + hallH, -2.1f, hallW, hallD, 1.92f, overhang = 0.44f, alongZ = false, stoneParapet = true)

        // Signature Anno 1800 Central Front Cross-Gable Entrance Pavilion (T-shaped slate roof seen in reference!)
        val crossW = 2.75f; val crossD = 4.65f
        addBox(MatId.WALL_CREAM, 0f, 0.40f + hallH * 0.5f, -1.80f, crossW, hallH + 0.18f, crossD, uScale = 1.2f, vScale = 1.0f)
        addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, 0f, 0.40f + hallH + 0.16f, -1.80f, crossW, crossD, 2.08f, overhang = 0.34f, alongZ = true, stoneParapet = true)
        // Grand recessed timber market hall arch doorway on front face
        addBox(MatId.TIMBER_DARK, 0f, 1.38f, -1.80f + crossD * 0.5f + 0.04f, 1.56f, 1.96f, 0.14f)
        addBox(MatId.STONE_LIGHT, 0f, 2.42f, -1.80f + crossD * 0.5f + 0.06f, 1.74f, 0.16f, 0.18f)

        // Central clock / bell cupola turret spire on roof intersection
        val cupY = 0.40f + hallH + 2.20f
        addBox(MatId.TIMBER_DARK, 0f, cupY, -2.05f, 1.18f, 0.96f, 1.18f, botAO = 0.82f, topAO = 1.00f)
        addBox(MatId.STONE_LIGHT, 0f, cupY + 0.06f, -2.05f + 0.61f, 0.56f, 0.56f, 0.06f)
        addCone(MatId.ROOF_SLATE, 0f, cupY + 0.44f, -2.05f, 0.88f, 1.38f, segs = 4, angleOffset = (PI * 0.25).toFloat())
        addCylinder(MatId.ROOF_COPPER, 0f, cupY + 1.76f, -2.05f, 0.05f, 0.02f, 0.56f, segs = 6)

        // Sloped covered side verandas & dark oak posts
        addSlopedCanopy(MatId.ROOF_SLATE, 0f, 2.02f, 1.56f, -2.1f + (hallD * 0.5f + 0.62f), hallW + 0.20f, 1.38f, slopeAxis = 0, thick = 0.09f)
        addSlopedCanopy(MatId.ROOF_SLATE, 0f, 2.02f, 1.56f, -2.1f - (hallD * 0.5f + 0.62f), hallW + 0.20f, 1.38f, slopeAxis = 1, thick = 0.09f)
        for (sz in floatArrayOf(-1f, 1f)) {
            for (i in -3..3) {
                if (sz > 0f && i == 0) continue
                addBox(MatId.TIMBER_DARK, i * 1.15f, 0.78f, -2.1f + sz * (hallD * 0.5f + 1.12f), 0.12f, 1.56f, 0.12f)
            }
        }
        addChimney(2.4f, 0.40f + hallH, -2.6f, 2.55f, addSmoke = true)

        // 10 colorful striped market stalls with sloped canvas awnings + crates & barrels
        val stallColors = arrayOf(
            floatArrayOf(0.66f, 0.22f, 0.18f), // Crimson
            floatArrayOf(0.90f, 0.86f, 0.77f), // Cream
            floatArrayOf(0.18f, 0.50f, 0.56f), // Turquoise-Slate
            floatArrayOf(0.84f, 0.66f, 0.22f)  // Warm Ochre
        )
        val stalls = arrayOf(
            floatArrayOf(-4.6f, 1.2f, 0.08f), floatArrayOf(-2.5f, 1.35f, -0.05f),
            floatArrayOf(-0.4f, 1.25f, 0.04f), floatArrayOf(1.8f, 1.40f, -0.06f), floatArrayOf(4.1f, 1.20f, 0.10f),
            floatArrayOf(-4.4f, 3.6f, 0.14f), floatArrayOf(-2.1f, 3.70f, -0.08f),
            floatArrayOf(0.2f, 3.55f, 0.03f), floatArrayOf(2.4f, 3.65f, -0.10f), floatArrayOf(4.4f, 3.45f, -0.15f)
        )
        val creamR = lin(0.90f); val creamG = lin(0.86f); val creamB = lin(0.77f)
        stalls.forEachIndexed { idx, st ->
            setGroup(cx + st[0], cz + st[1], st[2])
            val col = stallColors[idx % stallColors.size]
            val lr = lin(col[0]); val lg = lin(col[1]); val lb = lin(col[2])
            addBox(MatId.TIMBER_BARN, 0f, 0.31f, 0f, 1.55f, 0.62f, 0.86f, botAO = 0.74f, topAO = 0.98f)
            for (px in floatArrayOf(-0.72f, 0.72f)) {
                addBox(MatId.TIMBER_DARK, px, 0.84f, -0.38f, 0.07f, 1.66f, 0.07f)
                addBox(MatId.TIMBER_DARK, px, 0.72f, 0.38f, 0.07f, 1.44f, 0.07f)
            }
            addSlopedCanopy(MatId.CANVAS_COLOR, -0.43f, 1.72f, 1.44f, 0f, 0.86f, 1.18f, slopeAxis = 0, thick = 0.05f, lr = lr, lg = lg, lb = lb)
            addSlopedCanopy(MatId.CANVAS_COLOR, 0.43f, 1.72f, 1.44f, 0f, 0.86f, 1.18f, slopeAxis = 0, thick = 0.05f, lr = creamR, lg = creamG, lb = creamB)
            addCylinder(MatId.TIMBER_DARK, 0.95f, 0f, 0.18f, 0.20f, 0.18f, 0.42f, segs = 8)
            addBox(MatId.TIMBER_BARN, -0.96f, 0.15f, -0.10f, 0.36f, 0.30f, 0.36f)
        }

        setGroup(cx, cz, 0f)
        val corners = arrayOf(floatArrayOf(-5.5f, -3.5f), floatArrayOf(5.5f, -3.4f), floatArrayOf(-5.4f, 4.4f), floatArrayOf(5.4f, 4.3f))
        corners.forEachIndexed { i, pos -> addCourtyardTree(pos[0], pos[1], 1.18f, 20 + i) }
        resetGroup()
    }

    // 3. FESTIVAL / PARK PAVILION SQUARE (Matching top-right pub/park square with green gazebo & yellow/white parasols!)
    private fun buildFestivalPark(cx: Float, cz: Float) {
        setGroup(cx, cz, 0f)
        addBox(MatId.STONE_LIGHT, 0f, 0.06f, 0f, 10.6f, 0.12f, 8.6f, uScale = 4.0f, vScale = 3.2f, botAO = 0.82f, topAO = 1.00f)
        addCylinder(MatId.STONE_LIGHT, 0f, 0.08f, -0.8f, 2.45f, 2.30f, 0.24f, segs = 12)
        addCylinder(MatId.STONE_LIGHT, 0f, 0.30f, -0.8f, 2.18f, 2.08f, 0.24f, segs = 12)
        for (i in 0 until 8) {
            val ang = (i / 8f) * TWO_PI
            addBox(MatId.TIMBER_DARK, cos(ang) * 1.82f, 1.48f, -0.8f + sin(ang) * 1.82f, 0.14f, 2.08f, 0.14f)
        }
        // Octagonal cornice band + green-copper pavilion cupola + finial
        addCylinder(MatId.TIMBER_DARK, 0f, 2.36f, -0.8f, 2.02f, 2.02f, 0.18f, segs = 8, capTop = false)
        addCone(MatId.ROOF_COPPER, 0f, 2.42f, -0.8f, 2.72f, 1.78f, segs = 8)
        addCylinder(MatId.ROOF_COPPER, 0f, 4.14f, -0.8f, 0.07f, 0.02f, 0.58f, segs = 6)

        val paraColors = arrayOf(
            floatArrayOf(0.92f, 0.90f, 0.84f), floatArrayOf(0.90f, 0.72f, 0.22f),
            floatArrayOf(0.24f, 0.44f, 0.34f), floatArrayOf(0.68f, 0.24f, 0.20f)
        )
        val parasols = arrayOf(
            floatArrayOf(-3.3f, 1.5f), floatArrayOf(-1.3f, 2.4f), floatArrayOf(1.4f, 2.3f),
            floatArrayOf(3.4f, 1.4f), floatArrayOf(-3.4f, -1.8f), floatArrayOf(3.5f, -1.7f), floatArrayOf(0f, 2.9f)
        )
        parasols.forEachIndexed { idx, p ->
            val col = paraColors[idx % paraColors.size]
            addCylinder(MatId.TIMBER_DARK, p[0], 0.08f, p[1], 0.05f, 0.05f, 1.66f, segs = 6)
            addCone(MatId.CANVAS_COLOR, p[0], 1.58f, p[1], 0.98f, 0.44f, segs = 10, lr = lin(col[0]), lg = lin(col[1]), lb = lin(col[2]))
            addCylinder(MatId.TIMBER_BARN, p[0], 0.08f, p[1], 0.46f, 0.46f, 0.54f, segs = 8)
        }

        val trees = arrayOf(
            floatArrayOf(-4.6f, -3.4f, 1.45f), floatArrayOf(-2.2f, -3.6f, 1.25f),
            floatArrayOf(2.4f, -3.5f, 1.38f), floatArrayOf(4.6f, -3.2f, 1.50f),
            floatArrayOf(-4.7f, 3.3f, 1.30f), floatArrayOf(4.7f, 3.2f, 1.35f)
        )
        trees.forEachIndexed { i, t -> addCourtyardTree(t[0], t[1], t[2], 50 + i) }
        resetGroup()
    }

    // 4. SHEEP BARN + CIRCULAR STONE WATERING WELL (Inside each of the 6 pastures — exact shape, ultra-precision graphics!)
    private fun buildSheepBarnAndWell(cx: Float, cz: Float, seed: Int) {
        setGroup(cx, cz, if (seed % 2 == 0) 0.04f else -0.05f)
        val bw = 3.1f; val bd = 4.4f; val bh = 2.05f
        val darkOakR = lin(0.60f); val darkOakG = lin(0.56f); val darkOakB = lin(0.52f)
        addBox(MatId.STONE_LIGHT, 0f, 0.14f, 0f, bw + 0.24f, 0.28f, bd + 0.24f, uScale = 2.0f, vScale = 0.45f, botAO = 0.66f, topAO = 0.98f)
        addBox(MatId.PASTURE_TIMBER, 0f, 0.26f + bh * 0.5f, 0f, bw, bh, bd, uScale = 2.2f, vScale = 1.35f, botAO = 0.72f, topAO = 0.98f)
        addGableRoof(MatId.WALL_WARM, MatId.ROOF_SLATE, 0f, 0.26f + bh, 0f, bw, bd, 1.68f, overhang = 0.40f, alongZ = true)

        // Framed weathered-oak barn doors + timber hay-loft hoist beam + crisp golden hay trough
        addBox(MatId.PASTURE_TIMBER, 0f, 0.96f, bd * 0.5f + 0.04f, 1.30f, 1.40f, 0.12f, darkOakR, darkOakG, darkOakB, uScale = 1.2f, vScale = 1.4f, botAO = 0.70f, topAO = 0.96f)
        addBox(MatId.PASTURE_TIMBER, 0f, 0.26f + bh + 0.95f, bd * 0.5f + 0.36f, 0.15f, 0.15f, 0.88f, darkOakR, darkOakG, darkOakB, uScale = 1.0f, vScale = 0.4f)
        addBox(MatId.PASTURE_TIMBER, bw * 0.5f + 0.56f, 0.21f, 0.3f, 0.66f, 0.42f, 1.98f, darkOakR, darkOakG, darkOakB, uScale = 1.8f, vScale = 0.6f, botAO = 0.64f, topAO = 0.96f)
        addBox(MatId.WHEAT_GOLD, bw * 0.5f + 0.56f, 0.45f, 0.3f, 0.56f, 0.34f, 1.82f, uScale = 2.4f, vScale = 1.1f, botAO = 0.78f, topAO = 1.04f)
        // Delicate wispy golden hay strands peaking subtly (0.09m) on top of the hay trough
        val hayT = bucket(MatId.WHEAT_BLADES)
        val hayX = bw * 0.5f + 0.56f
        val hayY = 0.58f
        val hr = lin(0.98f); val hg = lin(0.94f); val hb = lin(0.84f)
        for (diag in floatArrayOf(-0.18f, 0.18f)) {
            val ax = hayX - diag; val az = 0.3f - 0.82f
            val bx = hayX + diag; val bz = 0.3f + 0.82f
            val hnx = wnx(0.6f, 0f); val hnz = wnz(0.6f, 0f)
            hayT.pushVertex(wx(ax, az), hayY, wz(ax, az), hnx, 0.82f, hnz, 0f, 1f, hr, hg, hb)
            hayT.pushVertex(wx(bx, bz), hayY, wz(bx, bz), hnx, 0.82f, hnz, 1.4f, 1f, hr, hg, hb)
            hayT.pushVertex(wx(bx, bz), hayY + 0.11f, wz(bx, bz), hnx, 0.82f, hnz, 1.4f, 0.28f, hr, hg, hb)
            hayT.pushVertex(wx(ax, az), hayY, wz(ax, az), hnx, 0.82f, hnz, 0f, 1f, hr, hg, hb)
            hayT.pushVertex(wx(bx, bz), hayY + 0.11f, wz(bx, bz), hnx, 0.82f, hnz, 1.4f, 0.28f, hr, hg, hb)
            hayT.pushVertex(wx(ax, az), hayY + 0.11f, wz(ax, az), hnx, 0.82f, hnz, 0f, 0.28f, hr, hg, hb)
        }

        // Smooth circular stone well (22 segs) with recessed dark water surface, weathered timber posts & slate cap
        val wellSide = if (seed % 2 == 0) -1f else 1f
        val wellX = wellSide * 3.55f; val wellZ = -0.65f
        addCylinder(MatId.STONE_LIGHT, wellX, 0f, wellZ, 1.24f, 1.14f, 0.86f, segs = 22, botAO = 0.64f, topAO = 1.00f)
        // Recessed deep cool well-water surface tucked just inside the top stone rim
        val waterSegs = 16
        val wr = lin(0.14f); val wg = lin(0.24f); val wb = lin(0.28f)
        for (i in 0 until waterSegs) {
            val a0 = (i.toFloat() / waterSegs) * TWO_PI
            val a1 = ((i + 1).toFloat() / waterSegs) * TWO_PI
            pushTri(
                MatId.ROOF_SLATE,
                wellX, 0.865f, wellZ, 0.5f, 0.5f,
                wellX + cos(a0) * 0.88f, 0.865f, wellZ + sin(a0) * 0.88f, 0.5f + cos(a0) * 0.4f, 0.5f + sin(a0) * 0.4f,
                wellX + cos(a1) * 0.88f, 0.865f, wellZ + sin(a1) * 0.88f, 0.5f + cos(a1) * 0.4f, 0.5f + sin(a1) * 0.4f,
                wr, wg, wb, 0.85f, 0.68f, 0.68f
            )
        }
        addBox(MatId.PASTURE_TIMBER, wellX - 0.88f, 1.12f, wellZ, 0.12f, 0.64f, 0.12f, darkOakR, darkOakG, darkOakB, uScale = 0.5f, vScale = 0.9f)
        addBox(MatId.PASTURE_TIMBER, wellX + 0.88f, 1.12f, wellZ, 0.12f, 0.64f, 0.12f, darkOakR, darkOakG, darkOakB, uScale = 0.5f, vScale = 0.9f)
        addCone(MatId.ROOF_SLATE, wellX, 1.36f, wellZ, 1.36f, 0.78f, segs = 22)
        addCourtyardTree(-wellSide * 3.1f, -1.8f, 1.18f, 80 + seed)
        resetGroup()
    }

    // 5. GRAIN FARMHOUSE + BARN + ROUND STONE GRAIN SILO (Matches bottom-left wheat farm in reference!)
    private fun buildGrainFarmAndSilo(cx: Float, cz: Float) {
        setGroup(cx, cz, 0f)
        addBox(MatId.STONE_LIGHT, 0f, 0.16f, 0f, 4.44f, 0.32f, 6.64f, uScale = 2.4f, vScale = 0.4f, botAO = 0.72f, topAO = 0.98f)
        addBox(MatId.WALL_WARM, 0f, 1.34f, 0f, 4.2f, 2.38f, 6.4f, uScale = 2.0f, vScale = 1.0f, botAO = 0.80f, topAO = 0.96f)
        addGableRoof(MatId.WALL_WARM, MatId.ROOF_BROWN, 0f, 2.50f, 0f, 4.2f, 6.4f, 1.98f, overhang = 0.44f, alongZ = true)

        // Round pale-stone grain silo with iron bands + dark slate conical roof + finial
        addCylinder(MatId.STONE_LIGHT, 3.25f, 0f, -1.2f, 1.50f, 1.40f, 4.38f, segs = 16)
        addCylinder(MatId.TIMBER_DARK, 3.25f, 1.45f, -1.2f, 1.50f, 1.50f, 0.12f, segs = 16, capTop = false)
        addCylinder(MatId.TIMBER_DARK, 3.25f, 2.95f, -1.2f, 1.47f, 1.47f, 0.12f, segs = 16, capTop = false)
        addCone(MatId.ROOF_SLATE, 3.25f, 4.32f, -1.2f, 1.72f, 1.50f, segs = 16)
        addCylinder(MatId.TIMBER_DARK, 3.25f, 5.76f, -1.2f, 0.05f, 0.02f, 0.40f, segs = 6)
        addChimney(-1.1f, 2.50f, -1.5f, 2.45f, addSmoke = true)

        // Adjacent wooden grain barn
        addBox(MatId.TIMBER_BARN, 0.3f, 0.83f, -5.2f, 3.2f, 1.66f, 2.8f, uScale = 1.5f, vScale = 0.9f, botAO = 0.76f, topAO = 0.96f)
        addGableRoof(MatId.TIMBER_BARN, MatId.ROOF_TERRACOTTA, 0.3f, 1.66f, -5.2f, 3.2f, 2.8f, 1.28f, overhang = 0.32f, alongZ = true)
        for (i in 0 until 6) {
            addSmoothLobe(MatId.WHEAT_GOLD, 2.4f + (i % 3) * 0.58f, 0.28f + (i / 3) * 0.42f, 2.2f + (i % 2) * 0.45f, 0.42f, 0.29f, 0.34f)
        }
        resetGroup()
    }

    // 6. GRAND GREEN-COPPER-ROOFED WAREHOUSE / MILL (Matches iconic verdigris copper warehouse in reference!)
    private fun buildGrandWarehouse(cx: Float, cz: Float) {
        setGroup(cx, cz, 0.08f)
        val w = 7.4f; val d = 10.6f; val h = 3.45f
        addBox(MatId.STONE_LIGHT, 0f, 0.26f, 0f, w + 0.54f, 0.52f, d + 0.54f, uScale = 3.5f, vScale = 0.45f, botAO = 0.72f, topAO = 0.98f)
        addBox(MatId.WALL_CREAM, 0f, 0.50f + h * 0.5f, 0f, w, h, d, uScale = 3.2f, vScale = 1.4f, botAO = 0.79f, topAO = 0.96f)
        addBox(MatId.TIMBER_DARK, 0f, 0.50f + h * 0.50f, 0f, w + 0.16f, 0.14f, d + 0.16f)
        addGableRoof(MatId.WALL_CREAM, MatId.ROOF_COPPER, 0f, 0.50f + h, 0f, w, d, 2.52f, overhang = 0.50f, alongZ = true, stoneParapet = true)

        // 6 copper-capped roof dormers
        for (sx in floatArrayOf(-1f, 1f)) {
            for (dz in floatArrayOf(-3.1f, 0f, 3.1f)) {
                addBox(MatId.WALL_CREAM, sx * (w * 0.29f), 0.50f + h + 1.05f, dz, 0.98f, 0.90f, 1.18f, uScale = 0.6f, vScale = 0.6f)
                addCone(MatId.ROOF_COPPER, sx * (w * 0.29f), 0.50f + h + 1.46f, dz, 0.90f, 0.68f, segs = 4, angleOffset = (PI * 0.25).toFloat())
            }
        }
        // Sloped green-copper loading bay canopy + timber support posts + cargo crates
        addSlopedCanopy(MatId.ROOF_COPPER, w * 0.5f + 0.92f, 2.52f, 1.92f, 0f, 1.98f, 7.8f, slopeAxis = 2, thick = 0.10f)
        for (dz in floatArrayOf(-3.4f, -1.1f, 1.1f, 3.4f)) {
            addBox(MatId.TIMBER_DARK, w * 0.5f + 1.72f, 0.98f, dz, 0.14f, 1.92f, 0.14f)
        }
        addChimney(-2.2f, 0.50f + h, -3.2f, 4.45f, addSmoke = true)
        for (i in 0 until 8) {
            addBox(MatId.TIMBER_BARN, w * 0.5f + 1.1f + (i % 2) * 0.85f, 0.33f, -3.2f + (i / 2) * 1.45f, 0.72f, 0.65f, 0.72f)
        }
        resetGroup()
    }

    // 7. POTATO FARM DISTILLERY SHED
    private fun buildDistilleryShed(cx: Float, cz: Float) {
        setGroup(cx, cz, 0f)
        addBox(MatId.STONE_LIGHT, 0f, 0.14f, 0f, 5.44f, 0.28f, 4.04f, uScale = 2.0f, vScale = 0.35f)
        addBox(MatId.WALL_BRICK, 0f, 1.32f, 0f, 5.2f, 2.22f, 3.8f, uScale = 2.0f, vScale = 1.0f, botAO = 0.78f, topAO = 0.96f)
        addGableRoof(MatId.WALL_BRICK, MatId.ROOF_TERRACOTTA, 0f, 2.40f, 0f, 5.2f, 3.8f, 1.58f, overhang = 0.36f, alongZ = true)
        // Copper alembic vat with domed top + condenser pipe
        addCylinder(MatId.ROOF_COPPER, 3.45f, 0f, 0.2f, 1.08f, 0.98f, 1.82f, segs = 14)
        addSmoothLobe(MatId.ROOF_COPPER, 3.45f, 1.82f, 0.2f, 0.96f, 0.44f, 0.96f, 1f, 1f, 1f, aoStrength = 0.22f)
        addBox(MatId.ROOF_COPPER, 2.95f, 1.55f, 0.2f, 0.95f, 0.14f, 0.14f)
        addChimney(-1.7f, 2.40f, -0.8f, 4.25f, addSmoke = true)
        resetGroup()
    }

    // Subdivided high-res 1024px tiled pasture meadow turf bed (~3,276px effective detail per pasture!)
    // Smoothly transitions between lush clover grazing turf, trodden barnyard earth, hay-trough warmth & fence AO
    private fun addPastureBedGrid(p: RectZone, seed: Int) {
        val target = bucket(MatId.PASTURE_GROUND)
        val w = p.w - 0.04f
        val d = p.d - 0.04f
        val x0 = p.x - w * 0.5f
        val z0 = p.z - d * 0.5f
        val subX = 12
        val subZ = 10
        val uRepeat = 3.2f
        val vRepeat = 2.8f
        val y = 0.030f
        val wellSide = if (seed % 2 == 0) -1f else 1f
        val wellX = p.x + wellSide * 3.55f
        val wellZ = p.z - 0.65f
        val troughX = p.x + 2.11f
        val troughZ = p.z + 0.30f
        val doorX = p.x
        val doorZ = p.z + 2.35f

        fun pastureVertexColor(px: Float, pz: Float): FloatArray {
            val wave = sin(px * 0.36f + pz * 0.29f + seed * 1.1f) * 0.5f + 0.5f
            val micro = cos(px * 1.15f - pz * 0.92f) * 0.04f
            // Organic trodden barnyard dirt around barn door, well & trough (soft natural blending!)
            val dBarn = hypot((px - p.x) * 0.85f, (pz - p.z) * 0.78f)
            val dDoor = hypot(px - doorX, pz - doorZ)
            val dWell = hypot(px - wellX, pz - wellZ)
            val dTrough = hypot((px - troughX) * 1.15f, (pz - troughZ) * 0.72f)

            val yardWear = (1f - ((dBarn - 1.4f) / 3.4f).coerceIn(0f, 1f)) * 0.62f
            val doorWear = (1f - ((dDoor - 0.3f) / 2.2f).coerceIn(0f, 1f)) * 0.68f
            val wellWear = (1f - ((dWell - 0.8f) / 1.9f).coerceIn(0f, 1f)) * 0.54f
            val wear = max(yardWear, max(doorWear, wellWear)).coerceIn(0f, 0.82f)
            val hayWarm = (1f - ((dTrough - 0.3f) / 1.7f).coerceIn(0f, 1f)) * 0.45f

            // Base lush meadow tint -> warm trodden earth loam -> subtle golden hay dust
            var sr = 0.92f + wave * 0.11f + micro
            var sg = 0.96f + wave * 0.08f + micro * 0.8f
            var sb = 0.84f + wave * 0.09f + micro * 0.6f
            sr = sr + (1.16f - sr) * wear + hayWarm * 0.16f
            sg = sg + (0.86f - sg) * wear + hayWarm * 0.08f
            sb = sb + (0.76f - sb) * wear - hayWarm * 0.06f

            // Crisp contact AO along all 4 wooden fence rails, barn plinth & stone well base
            val edgeX = min(px - x0, (x0 + w) - px)
            val edgeZ = min(pz - z0, (z0 + d) - pz)
            val fenceEdge = min(edgeX, edgeZ)
            val fenceAo = 0.86f + 0.14f * (fenceEdge / 1.10f).coerceIn(0f, 1f)
            val barnAo = 0.68f + 0.32f * ((dBarn - 1.55f) / 1.45f).coerceIn(0f, 1f)
            val wellAo = 0.72f + 0.28f * ((dWell - 0.95f) / 0.95f).coerceIn(0f, 1f)
            val ao = min(fenceAo, min(barnAo, wellAo))

            return floatArrayOf(
                lin((sr * ao).coerceIn(0.45f, 1.12f)),
                lin((sg * ao).coerceIn(0.45f, 1.10f)),
                lin((sb * ao).coerceIn(0.40f, 1.04f))
            )
        }

        for (iz in 0 until subZ) {
            val tz0 = iz.toFloat() / subZ
            val tz1 = (iz + 1).toFloat() / subZ
            val zz0 = z0 + tz0 * d
            val zz1 = z0 + tz1 * d
            for (ix in 0 until subX) {
                val tx0 = ix.toFloat() / subX
                val tx1 = (ix + 1).toFloat() / subX
                val xx0 = x0 + tx0 * w
                val xx1 = x0 + tx1 * w
                val c00 = pastureVertexColor(xx0, zz0); val c10 = pastureVertexColor(xx1, zz0)
                val c01 = pastureVertexColor(xx0, zz1); val c11 = pastureVertexColor(xx1, zz1)
                val u0 = tx0 * uRepeat; val u1 = tx1 * uRepeat
                val v0 = tz0 * vRepeat; val v1 = tz1 * vRepeat
                target.pushVertex(wx(xx0, zz0), y, wz(xx0, zz0), 0f, 1f, 0f, u0, v0, c00[0], c00[1], c00[2])
                target.pushVertex(wx(xx0, zz1), y, wz(xx0, zz1), 0f, 1f, 0f, u0, v1, c01[0], c01[1], c01[2])
                target.pushVertex(wx(xx1, zz1), y, wz(xx1, zz1), 0f, 1f, 0f, u1, v1, c11[0], c11[1], c11[2])
                target.pushVertex(wx(xx0, zz0), y, wz(xx0, zz0), 0f, 1f, 0f, u0, v0, c00[0], c00[1], c00[2])
                target.pushVertex(wx(xx1, zz1), y, wz(xx1, zz1), 0f, 1f, 0f, u1, v1, c11[0], c11[1], c11[2])
                target.pushVertex(wx(xx1, zz0), y, wz(xx1, zz0), 0f, 1f, 0f, u1, v0, c10[0], c10[1], c10[2])
            }
        }
    }

    // Organic randomly-rotated 3D crossed meadow grass, clover & wildflower X-tuft (zero grid or straight lines!)
    private fun addPastureGrassClump(
        cx: Float, cz: Float, width: Float, height: Float,
        yaw: Float, quadIdx: Int, rng: FastRng
    ) {
        val target = bucket(MatId.PASTURE_GRASS)
        val yBot = 0.028f
        val hw = width * 0.5f
        val wave = sin(cx * 0.52f + cz * 0.41f) * 0.5f + 0.5f
        val micro = (rng.nextFloat() - 0.5f) * 0.12f
        val r = lin((0.90f + wave * 0.10f + micro).coerceIn(0.76f, 1.02f))
        val g = lin((0.95f + wave * 0.07f + micro * 0.8f).coerceIn(0.82f, 1.04f))
        val b = lin((0.82f + wave * 0.08f + micro * 0.6f).coerceIn(0.70f, 0.96f))

        for (c in 0 until 2) {
            val ang = yaw + c * (PI.toFloat() * 0.5f) + (rng.nextFloat() - 0.5f) * 0.26f
            val tx = cos(ang); val tz = sin(ang)
            val nx = -tz; val nz = tx
            val q = (quadIdx + c) and 3
            val flip = ((quadIdx + c) and 1) == 1
            val u0 = if (flip) (q + 1) * 0.25f else q * 0.25f
            val u1 = if (flip) q * 0.25f else (q + 1) * 0.25f
            val lean = (if (c == 0) 0.045f else -0.045f) + (rng.nextFloat() - 0.5f) * 0.03f
            val ax = cx - tx * hw; val az = cz - tz * hw
            val bx = cx + tx * hw; val bz = cz + tz * hw
            val lx = nx * lean; val lz = nz * lean
            val wnxv = wnx(nx, nz) * 0.45f
            val wnzv = wnz(nx, nz) * 0.45f
            val wnyv = 0.89f

            target.pushVertex(wx(ax, az), yBot, wz(ax, az), wnxv, wnyv, wnzv, u0, 1f, r, g, b)
            target.pushVertex(wx(bx, bz), yBot, wz(bx, bz), wnxv, wnyv, wnzv, u1, 1f, r, g, b)
            target.pushVertex(wx(bx + lx, bz + lz), yBot + height, wz(bx + lx, bz + lz), wnxv, wnyv, wnzv, u1, 0f, r, g, b)

            target.pushVertex(wx(ax, az), yBot, wz(ax, az), wnxv, wnyv, wnzv, u0, 1f, r, g, b)
            target.pushVertex(wx(bx + lx, bz + lz), yBot + height, wz(bx + lx, bz + lz), wnxv, wnyv, wnzv, u1, 0f, r, g, b)
            target.pushVertex(wx(ax + lx, az + lz), yBot + height, wz(ax + lx, az + lz), wnxv, wnyv, wnzv, u0, 0f, r, g, b)
        }
    }

    // 8. ULTRA-PRECISION PASTURES (1024px turf beds + organic 3D scattered grass/clover tufts + weathered fences + 84 grazing sheep)
    private fun buildPastureFencesAndSheep() {
        resetGroup()
        val rng = FastRng(5555)
        val postR = lin(0.60f); val postG = lin(0.56f); val postB = lin(0.52f)
        val railR = lin(0.96f); val railG = lin(0.92f); val railB = lin(0.86f)

        AnnoLayout.pastures.forEachIndexed { idx, p ->
            val seed = idx + 1
            val hw = p.w * 0.5f; val hd = p.d * 0.5f
            val wellSide = if (seed % 2 == 0) -1f else 1f
            val wellX = p.x + wellSide * 3.55f; val wellZ = p.z - 0.65f
            val treeX = p.x - wellSide * 3.1f; val treeZ = p.z - 1.8f

            // 1. Ultra-high-resolution 1024px tiled pasture meadow turf & clover bed (exact pasture footprint!)
            addPastureBedGrid(p, seed)

            // 2. Organic jittered 3D crossed meadow grass, clover & wildflower tufts (ZERO grid/straight lines!)
            val xMin = p.x - hw + 0.36f; val xMax = p.x + hw - 0.36f
            val zMin = p.z - hd + 0.36f; val zMax = p.z + hd - 0.36f
            val cols = 12; val rows = 10
            val cellW = (xMax - xMin) / cols
            val cellD = (zMax - zMin) / rows
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val cx = xMin + (c + 0.12f + rng.nextFloat() * 0.76f) * cellW
                    val cz = zMin + (r + 0.12f + rng.nextFloat() * 0.76f) * cellD
                    // Cleanly exclude barn, hay trough, stone well & courtyard tree footprints
                    if (abs(cx - p.x) < 2.25f && abs(cz - p.z) < 2.60f) continue
                    if (hypot(cx - (p.x + 2.11f), cz - (p.z + 0.30f)) < 1.10f) continue
                    if (hypot(cx - wellX, cz - wellZ) < 1.45f) continue
                    if (hypot(cx - treeX, cz - treeZ) < 0.72f) continue
                    // Slightly taller wild-fescue & daisy tufts organically near fence corners/edges
                    val distEdge = min(min(cx - (p.x - hw), (p.x + hw) - cx), min(cz - (p.z - hd), (p.z + hd) - cz))
                    val nearFence = distEdge < 1.05f
                    if (!nearFence && rng.nextFloat() < 0.18f) continue // airy natural meadow variation
                    val clumpW = if (nearFence) 0.72f + rng.nextFloat() * 0.28f else 0.58f + rng.nextFloat() * 0.30f
                    val clumpH = if (nearFence) 0.22f + rng.nextFloat() * 0.10f else 0.14f + rng.nextFloat() * 0.09f
                    addPastureGrassClump(cx, cz, clumpW, clumpH, rng.nextFloat() * PI.toFloat(), rng.nextInt(4), rng)
                }
            }

            // 3. Exact post-and-rail wooden pasture fences upgraded to weathered split-oak PBR (MatId.PASTURE_TIMBER)
            for (sz in floatArrayOf(-1f, 1f)) {
                val z = p.z + sz * hd
                addBox(MatId.PASTURE_TIMBER, p.x, 0.22f, z, p.w, 0.07f, 0.06f, railR, railG, railB, uScale = p.w * 0.55f, vScale = 0.22f, botAO = 0.72f, topAO = 1.00f)
                addBox(MatId.PASTURE_TIMBER, p.x, 0.44f, z, p.w, 0.07f, 0.06f, railR, railG, railB, uScale = p.w * 0.55f, vScale = 0.22f, botAO = 0.78f, topAO = 1.02f)
                val postsX = max(4, (p.w / 2.2f).toInt())
                for (i in 0..postsX) addBox(MatId.PASTURE_TIMBER, p.x - hw + (p.w * i) / postsX, 0.31f, z, 0.11f, 0.62f, 0.11f, postR, postG, postB, uScale = 0.35f, vScale = 0.85f, botAO = 0.58f, topAO = 0.98f)
            }
            for (sx in floatArrayOf(-1f, 1f)) {
                val x = p.x + sx * hw
                addBox(MatId.PASTURE_TIMBER, x, 0.22f, p.z, 0.06f, 0.07f, p.d, railR, railG, railB, uScale = p.d * 0.55f, vScale = 0.22f, botAO = 0.72f, topAO = 1.00f)
                addBox(MatId.PASTURE_TIMBER, x, 0.44f, p.z, 0.06f, 0.07f, p.d, railR, railG, railB, uScale = p.d * 0.55f, vScale = 0.22f, botAO = 0.78f, topAO = 1.02f)
                val postsZ = max(4, (p.d / 2.2f).toInt())
                for (i in 1 until postsZ) addBox(MatId.PASTURE_TIMBER, x, 0.31f, p.z - hd + (p.d * i) / postsZ, 0.11f, 0.62f, 0.11f, postR, postG, postB, uScale = 0.35f, vScale = 0.85f, botAO = 0.58f, topAO = 0.98f)
            }

            // 4. 14 grazing sheep per pasture (84 total — exact same placement & grazing motion!)
            for (i in 0 until 14) {
                var sx = p.x; var sz = p.z
                for (tries in 0 until 12) {
                    sx = p.x + (rng.nextFloat() - 0.5f) * (p.w - 1.8f)
                    sz = p.z + (rng.nextFloat() - 0.5f) * (p.d - 1.8f)
                    if (hypot(sx - p.x, sz - p.z) > 3.1f) break
                }
                sheepActors.add(
                    SheepActor(
                        homeX = sx,
                        homeZ = sz,
                        pastureX = p.x,
                        pastureZ = p.z,
                        pastureHalfW = hw,
                        pastureHalfD = hd,
                        radius = 0.65f + rng.nextFloat() * 0.90f,
                        speed = 0.25f + rng.nextFloat() * 0.35f,
                        phase = rng.nextFloat() * TWO_PI
                    )
                )
            }
        }
    }

    // Subdivided high-res 1024px tiled golden paddy furrow & stubble bed (5,120px effective resolution across 30m paddy)
    private fun addWheatBedGrid(
        cx: Float, cz: Float, w: Float, d: Float,
        y: Float, subX: Int, subZ: Int, uRepeat: Float, vRepeat: Float
    ) {
        val target = bucket(MatId.WHEAT_BED)
        val x0 = cx - w * 0.5f
        val z0 = cz - d * 0.5f
        fun bedColor(px: Float, pz: Float): FloatArray {
            val wave = sin(px * 0.21f + pz * 0.16f) * 0.5f + 0.5f
            val r = (0.90f + wave * 0.10f).coerceIn(0.82f, 1.0f)
            val g = (0.86f + wave * 0.10f).coerceIn(0.78f, 0.98f)
            val b = (0.76f + wave * 0.10f).coerceIn(0.68f, 0.90f)
            return floatArrayOf(lin(r), lin(g), lin(b))
        }
        for (iz in 0 until subZ) {
            val tz0 = iz.toFloat() / subZ
            val tz1 = (iz + 1).toFloat() / subZ
            val zz0 = z0 + tz0 * d
            val zz1 = z0 + tz1 * d
            for (ix in 0 until subX) {
                val tx0 = ix.toFloat() / subX
                val tx1 = (ix + 1).toFloat() / subX
                val xx0 = x0 + tx0 * w
                val xx1 = x0 + tx1 * w
                val c00 = bedColor(xx0, zz0); val c10 = bedColor(xx1, zz0)
                val c01 = bedColor(xx0, zz1); val c11 = bedColor(xx1, zz1)
                val u0 = tx0 * uRepeat; val u1 = tx1 * uRepeat
                val v0 = tz0 * vRepeat; val v1 = tz1 * vRepeat
                target.pushVertex(wx(xx0, zz0), y, wz(xx0, zz0), 0f, 1f, 0f, u0, v0, c00[0], c00[1], c00[2])
                target.pushVertex(wx(xx0, zz1), y, wz(xx0, zz1), 0f, 1f, 0f, u0, v1, c01[0], c01[1], c01[2])
                target.pushVertex(wx(xx1, zz1), y, wz(xx1, zz1), 0f, 1f, 0f, u1, v1, c11[0], c11[1], c11[2])
                target.pushVertex(wx(xx0, zz0), y, wz(xx0, zz0), 0f, 1f, 0f, u0, v0, c00[0], c00[1], c00[2])
                target.pushVertex(wx(xx1, zz1), y, wz(xx1, zz1), 0f, 1f, 0f, u1, v1, c11[0], c11[1], c11[2])
                target.pushVertex(wx(xx1, zz0), y, wz(xx1, zz0), 0f, 1f, 0f, u1, v0, c10[0], c10[1], c10[2])
            }
        }
    }

    // Beveled trapezoidal grassy-earth paddy levee (논두렁) with damp dark base and sunlit rounded crown
    private fun addBeveledLevee(
        x1: Float, z1: Float, x2: Float, z2: Float,
        botHalfW: Float, topHalfW: Float, height: Float,
        lr: Float, lg: Float, lb: Float
    ) {
        val target = bucket(MatId.GROUND_DETAIL)
        val dx = x2 - x1; val dz = z2 - z1
        val len = max(0.01f, hypot(dx, dz))
        val px = -dz / len; val pz = dx / len
        val uLen = len * 0.22f
        val botAO = 0.64f; val topAO = 0.97f

        fun quad(
            ax: Float, ay: Float, az: Float, au: Float, av: Float, aAo: Float,
            bx: Float, by: Float, bz: Float, bu: Float, bv: Float, bAo: Float,
            cx: Float, cy: Float, cz: Float, cu: Float, cv: Float, cAo: Float,
            ex: Float, ey: Float, ez: Float, eu: Float, ev: Float, eAo: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            val wnxv = wnx(nx, nz); val wnzv = wnz(nx, nz)
            target.pushVertex(wx(ax, az), ay, wz(ax, az), wnxv, ny, wnzv, au, av, lr * aAo, lg * aAo, lb * aAo)
            target.pushVertex(wx(bx, bz), by, wz(bx, bz), wnxv, ny, wnzv, bu, bv, lr * bAo, lg * bAo, lb * bAo)
            target.pushVertex(wx(cx, cz), cy, wz(cx, cz), wnxv, ny, wnzv, cu, cv, lr * cAo, lg * cAo, lb * cAo)
            target.pushVertex(wx(ax, az), ay, wz(ax, az), wnxv, ny, wnzv, au, av, lr * aAo, lg * aAo, lb * aAo)
            target.pushVertex(wx(cx, cz), cy, wz(cx, cz), wnxv, ny, wnzv, cu, cv, lr * cAo, lg * cAo, lb * cAo)
            target.pushVertex(wx(ex, ez), ey, wz(ex, ez), wnxv, ny, wnzv, eu, ev, lr * eAo, lg * eAo, lb * eAo)
        }

        // Left slope
        quad(
            x1 - px * botHalfW, 0.005f, z1 - pz * botHalfW, 0f, 0f, botAO,
            x2 - px * botHalfW, 0.005f, z2 - pz * botHalfW, uLen, 0f, botAO,
            x2 - px * topHalfW, height, z2 - pz * topHalfW, uLen, 0.35f, topAO,
            x1 - px * topHalfW, height, z1 - pz * topHalfW, 0f, 0.35f, topAO,
            -px * 0.55f, 0.84f, -pz * 0.55f
        )
        // Top rounded ridge crown
        quad(
            x1 - px * topHalfW, height, z1 - pz * topHalfW, 0f, 0.35f, topAO,
            x2 - px * topHalfW, height, z2 - pz * topHalfW, uLen, 0.35f, topAO,
            x2 + px * topHalfW, height, z2 + pz * topHalfW, uLen, 0.65f, topAO,
            x1 + px * topHalfW, height, z1 + pz * topHalfW, 0f, 0.65f, topAO,
            0f, 1f, 0f
        )
        // Right slope
        quad(
            x1 + px * topHalfW, height, z1 + pz * topHalfW, 0f, 0.65f, topAO,
            x2 + px * topHalfW, height, z2 + pz * topHalfW, uLen, 0.65f, topAO,
            x2 + px * botHalfW, 0.005f, z2 + pz * botHalfW, uLen, 1f, botAO,
            x1 + px * botHalfW, 0.005f, z1 + pz * botHalfW, 0f, 1f, botAO,
            px * 0.55f, 0.84f, pz * 0.55f
        )
    }

    // Segmented, wind-tilted alpha-cutout 3D golden stalk & drooping grain-ear curtain (MatId.WHEAT_BLADES)
    private fun addWheatBladeCurtain(
        x1: Float, z1: Float, x2: Float, z2: Float,
        segs: Int, baseHeight: Float, tileWidth: Float,
        uOffset: Float, flipU: Boolean, leanTilt: Float,
        haystackFootprints: Array<FloatArray>,
        rng: FastRng
    ) {
        val target = bucket(MatId.WHEAT_BLADES)
        val dx = x2 - x1; val dz = z2 - z1
        val totalLen = hypot(dx, dz)
        if (totalLen < 0.45f) return
        val nxBase = -dz / totalLen
        val nzBase = dx / totalLen
        val uSpan = totalLen / tileWidth

        for (i in 0 until segs) {
            val t0 = i.toFloat() / segs
            val t1 = (i + 1).toFloat() / segs
            val tm = (t0 + t1) * 0.5f
            val mx = x1 + dx * tm
            val mz = z1 + dz * tm

            // Leave clean circular nesting pocket directly under sculpted haystacks (볏가리)
            var insideStack = false
            for (fp in haystackFootprints) {
                val ddx = mx - fp[0]; val ddz = mz - fp[1]
                if (ddx * ddx + ddz * ddz < fp[2] * fp[2]) {
                    insideStack = true
                    break
                }
            }
            if (insideStack) continue

            val ax = x1 + dx * t0; val az = z1 + dz * t0
            val bx = x1 + dx * t1; val bz = z1 + dz * t1

            // Coherent afternoon golden wind wave + organic micro-height variation along curtain
            val wave0 = sin(ax * 0.23f + az * 0.17f) * 0.5f + 0.5f
            val wave1 = sin(bx * 0.23f + bz * 0.17f) * 0.5f + 0.5f
            val h0 = baseHeight + wave0 * 0.16f + sin(ax * 1.15f - az * 0.92f) * 0.055f
            val h1 = baseHeight + wave1 * 0.16f + sin(bx * 1.15f - bz * 0.92f) * 0.055f

            // Prevailing diagonal breeze lean + gentle curtain inclination so top-down angles see full lush golden volume
            val lean0X = nxBase * leanTilt + 0.14f + wave0 * 0.09f
            val lean0Z = nzBase * leanTilt + 0.08f + wave0 * 0.05f
            val lean1X = nxBase * leanTilt + 0.14f + wave1 * 0.09f
            val lean1Z = nzBase * leanTilt + 0.08f + wave1 * 0.05f

            val u0 = if (flipU) uOffset + (1f - t0) * uSpan else uOffset + t0 * uSpan
            val u1 = if (flipU) uOffset + (1f - t1) * uSpan else uOffset + t1 * uSpan

            val micro = (rng.nextFloat() - 0.5f) * 0.06f
            val r0 = lin((0.91f + wave0 * 0.09f + micro).coerceIn(0.80f, 1.0f))
            val g0 = lin((0.86f + wave0 * 0.10f + micro).coerceIn(0.75f, 0.98f))
            val b0 = lin((0.76f + wave0 * 0.12f + micro * 0.7f).coerceIn(0.64f, 0.92f))
            val r1 = lin((0.91f + wave1 * 0.09f + micro).coerceIn(0.80f, 1.0f))
            val g1 = lin((0.86f + wave1 * 0.10f + micro).coerceIn(0.75f, 0.98f))
            val b1 = lin((0.76f + wave1 * 0.12f + micro * 0.7f).coerceIn(0.64f, 0.92f))

            val wnxv = wnx(nxBase, nzBase) * 0.65f
            val wnzv = wnz(nxBase, nzBase) * 0.65f
            val wnyv = 0.76f

            val yBot = 0.022f
            target.pushVertex(wx(ax, az), yBot, wz(ax, az), wnxv, wnyv, wnzv, u0, 1f, r0, g0, b0)
            target.pushVertex(wx(bx, bz), yBot, wz(bx, bz), wnxv, wnyv, wnzv, u1, 1f, r1, g1, b1)
            target.pushVertex(wx(bx + lean1X, bz + lean1Z), yBot + h1, wz(bx + lean1X, bz + lean1Z), wnxv, wnyv, wnzv, u1, 0f, r1, g1, b1)

            target.pushVertex(wx(ax, az), yBot, wz(ax, az), wnxv, wnyv, wnzv, u0, 1f, r0, g0, b0)
            target.pushVertex(wx(bx + lean1X, bz + lean1Z), yBot + h1, wz(bx + lean1X, bz + lean1Z), wnxv, wnyv, wnzv, u1, 0f, r1, g1, b1)
            target.pushVertex(wx(ax + lean0X, az + lean0Z), yBot + h0, wz(ax + lean0X, az + lean0Z), wnxv, wnyv, wnzv, u0, 0f, r0, g0, b0)
        }
    }

    // Smooth 7-ring organic bell-profile traditional grain stack (볏가리) with waist rope & wispy protruding straw eaves
    private fun addSculptedHaystack(
        hx: Float, hz: Float, sc: Float, seedAngle: Float
    ) {
        val target = bucket(MatId.WHEAT_GOLD)
        val segs = 14
        val sr = lin(0.95f); val sg = lin(0.84f); val sb = lin(0.46f)
        // Profile: [height, radius, vCoord, aoShade]
        val rings = arrayOf(
            floatArrayOf(0.00f, 0.88f, 1.00f, 0.56f),
            floatArrayOf(0.24f, 0.80f, 0.84f, 0.78f),
            floatArrayOf(0.49f, 0.64f, 0.68f, 0.72f), // cinched waist under rope
            floatArrayOf(0.66f, 0.84f, 0.55f, 0.94f), // flared overhanging straw shoulder
            floatArrayOf(0.96f, 0.72f, 0.37f, 1.02f),
            floatArrayOf(1.28f, 0.44f, 0.19f, 1.08f),
            floatArrayOf(1.56f, 0.13f, 0.05f, 1.12f),
            floatArrayOf(1.70f, 0.01f, 0.00f, 1.14f)
        )
        fun ringRadius(rIdx: Int, ang: Float): Float {
            val baseR = rings[rIdx][1] * sc
            if (rIdx == rings.lastIndex) return baseR
            val wobble = 1f + sin(ang * 3f + seedAngle + rIdx * 0.7f) * 0.036f + cos(ang * 5f - seedAngle) * 0.020f
            return baseR * wobble
        }
        for (r in 0 until rings.size - 1) {
            val y0 = rings[r][0] * sc; val y1 = rings[r + 1][0] * sc
            val v0 = rings[r][2]; val v1 = rings[r + 1][2]
            val ao0 = rings[r][3]; val ao1 = rings[r + 1][3]
            val slopeDy = y1 - y0
            val slopeDr = (rings[r][1] - rings[r + 1][1]) * sc
            val slopeLen = max(0.001f, hypot(slopeDy, slopeDr))
            val nHoriz = slopeDy / slopeLen
            val nVert = slopeDr / slopeLen

            for (i in 0 until segs) {
                val a0 = seedAngle + (i.toFloat() / segs) * TWO_PI
                val a1 = seedAngle + ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val r00 = ringRadius(r, a0); val r01 = ringRadius(r, a1)
                val r10 = ringRadius(r + 1, a0); val r11 = ringRadius(r + 1, a1)

                val p00x = wx(hx + c0 * r00, hz + s0 * r00); val p00z = wz(hx + c0 * r00, hz + s0 * r00)
                val p01x = wx(hx + c1 * r01, hz + s1 * r01); val p01z = wz(hx + c1 * r01, hz + s1 * r01)
                val p10x = wx(hx + c0 * r10, hz + s0 * r10); val p10z = wz(hx + c0 * r10, hz + s0 * r10)
                val p11x = wx(hx + c1 * r11, hz + s1 * r11); val p11z = wz(hx + c1 * r11, hz + s1 * r11)

                val n0x = wnx(c0, s0) * nHoriz; val n0z = wnz(c0, s0) * nHoriz
                val n1x = wnx(c1, s1) * nHoriz; val n1z = wnz(c1, s1) * nHoriz
                val u0 = (i.toFloat() / segs) * 2.2f
                val u1 = ((i + 1).toFloat() / segs) * 2.2f

                target.pushVertex(p00x, y0, p00z, n0x, nVert, n0z, u0, v0, sr * ao0, sg * ao0, sb * ao0)
                target.pushVertex(p01x, y0, p01z, n1x, nVert, n1z, u1, v0, sr * ao0, sg * ao0, sb * ao0)
                target.pushVertex(p11x, y1, p11z, n1x, nVert, n1z, u1, v1, sr * ao1, sg * ao1, sb * ao1)

                target.pushVertex(p00x, y0, p00z, n0x, nVert, n0z, u0, v0, sr * ao0, sg * ao0, sb * ao0)
                target.pushVertex(p11x, y1, p11z, n1x, nVert, n1z, u1, v1, sr * ao1, sg * ao1, sb * ao1)
                target.pushVertex(p10x, y1, p10z, n0x, nVert, n0z, u0, v1, sr * ao1, sg * ao1, sb * ao1)
            }
        }

        // Woven straw rope waist tie-band + dark wooden crown cap knot
        addCylinder(MatId.TIMBER_BARN, hx, 0.45f * sc, hz, 0.68f * sc, 0.68f * sc, 0.095f * sc, segs = 14, capTop = false, botAO = 0.72f, topAO = 0.88f)
        addCone(MatId.TIMBER_BARN, hx, 1.58f * sc, hz, 0.14f * sc, 0.18f * sc, segs = 8, botAO = 0.82f, topAO = 1.02f)

        // Wispy alpha-cutout protruding straw collar fringes around shoulder eave & grounded skirt
        val bladeTarget = bucket(MatId.WHEAT_BLADES)
        val fringeSegs = 10
        val fr = lin(0.97f); val fg = lin(0.92f); val fb = lin(0.80f)
        for (i in 0 until fringeSegs) {
            val a0 = seedAngle + (i.toFloat() / fringeSegs) * TWO_PI
            val a1 = seedAngle + ((i + 1).toFloat() / fringeSegs) * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val rTop = 0.79f * sc; val rBot = 0.96f * sc
            val yTop = 0.72f * sc; val yBot = 0.44f * sc
            val u0 = i * 0.45f; val u1 = (i + 1) * 0.45f
            val n0x = wnx(c0, s0) * 0.75f; val n0z = wnz(c0, s0) * 0.75f
            val n1x = wnx(c1, s1) * 0.75f; val n1z = wnz(c1, s1) * 0.75f
            // Hanging straw wisps: roots tucked into shoulder (v=1), sunlit tips hanging outward (v=0)
            bladeTarget.pushVertex(wx(hx + c0 * rTop, hz + s0 * rTop), yTop, wz(hx + c0 * rTop, hz + s0 * rTop), n0x, 0.65f, n0z, u0, 1f, fr, fg, fb)
            bladeTarget.pushVertex(wx(hx + c1 * rTop, hz + s1 * rTop), yTop, wz(hx + c1 * rTop, hz + s1 * rTop), n1x, 0.65f, n1z, u1, 1f, fr, fg, fb)
            bladeTarget.pushVertex(wx(hx + c1 * rBot, hz + s1 * rBot), yBot, wz(hx + c1 * rBot, hz + s1 * rBot), n1x, 0.65f, n1z, u1, 0f, fr, fg, fb)

            bladeTarget.pushVertex(wx(hx + c0 * rTop, hz + s0 * rTop), yTop, wz(hx + c0 * rTop, hz + s0 * rTop), n0x, 0.65f, n0z, u0, 1f, fr, fg, fb)
            bladeTarget.pushVertex(wx(hx + c1 * rBot, hz + s1 * rBot), yBot, wz(hx + c1 * rBot, hz + s1 * rBot), n1x, 0.65f, n1z, u1, 0f, fr, fg, fb)
            bladeTarget.pushVertex(wx(hx + c0 * rBot, hz + s0 * rBot), yBot, wz(hx + c0 * rBot, hz + s0 * rBot), n0x, 0.65f, n0z, u0, 0f, fr, fg, fb)
        }
    }

    // 9. ULTRA-PRECISION GOLDEN RICE/WHEAT PADDY (초정밀 황금 논):
    //    5,120px effective furrow & stubble bed + beveled grassy-earth levee (논두렁) + wooden irrigation sluices (물꼬)
    //    + 120 interlocking alpha-cutout 3D swaying stalk & drooping grain-ear curtains (~120,000 individual blades!)
    //    + 18 smooth 7-ring bell-profile sculpted haystacks (볏가리) with wispy straw fringes & harvest sheaves!
    private fun buildWheatField() {
        resetGroup()
        val wf = AnnoLayout.wheatField
        val rng = FastRng(777)

        val xMin = wf.x - wf.w * 0.5f
        val xMax = wf.x + wf.w * 0.5f
        val zMin = wf.z - wf.d * 0.5f
        val zMax = wf.z + wf.d * 0.5f

        // 1. Crisp 1024px tiled furrow soil & golden stubble paddy bed (replaces low-res ground patch)
        addWheatBedGrid(wf.x, wf.z, wf.w - 0.12f, wf.d - 0.12f, y = 0.032f, subX = 6, subZ = 6, uRepeat = 5.2f, vRepeat = 5.2f)

        // 2. Beveled trapezoidal grassy-earth perimeter paddy levee (논두렁) + timber irrigation sluice boards (물꼬)
        val br = lin(0.75f); val bg = lin(0.72f); val bb = lin(0.47f)
        addBeveledLevee(xMin - 0.12f, zMin, xMax + 0.12f, zMin, botHalfW = 0.30f, topHalfW = 0.13f, height = 0.14f, lr = br, lg = bg, lb = bb)
        addBeveledLevee(xMin - 0.12f, zMax, xMax + 0.12f, zMax, botHalfW = 0.30f, topHalfW = 0.13f, height = 0.14f, lr = br, lg = bg, lb = bb)
        addBeveledLevee(xMin, zMin - 0.12f, xMin, zMax + 0.12f, botHalfW = 0.30f, topHalfW = 0.13f, height = 0.14f, lr = br, lg = bg, lb = bb)
        addBeveledLevee(xMax, zMin - 0.12f, xMax, zMax + 0.12f, botHalfW = 0.30f, topHalfW = 0.13f, height = 0.14f, lr = br, lg = bg, lb = bb)
        // Small weathered timber sluice boards (물꼬) along the east levee
        for (szOff in floatArrayOf(-5.5f, 6.2f)) {
            addBox(MatId.TIMBER_BARN, xMax, 0.11f, wf.z + szOff, 0.36f, 0.16f, 0.52f, botAO = 0.65f, topAO = 0.92f)
            addBox(MatId.TIMBER_DARK, xMax - 0.10f, 0.14f, wf.z + szOff - 0.24f, 0.07f, 0.24f, 0.07f)
            addBox(MatId.TIMBER_DARK, xMax - 0.10f, 0.14f, wf.z + szOff + 0.24f, 0.07f, 0.24f, 0.07f)
        }

        // 3. Precompute the 18 sculpted haystack positions & circular nesting pockets
        val hsPositions = arrayOf(
            floatArrayOf(-0.36f, -0.34f), floatArrayOf(-0.14f, -0.32f), floatArrayOf(0.16f, -0.36f), floatArrayOf(0.34f, -0.26f),
            floatArrayOf(-0.38f, -0.10f), floatArrayOf(-0.18f, -0.06f), floatArrayOf(0.06f, -0.12f), floatArrayOf(0.28f, -0.04f),
            floatArrayOf(-0.32f, 0.14f), floatArrayOf(-0.08f, 0.16f), floatArrayOf(0.18f, 0.12f), floatArrayOf(0.36f, 0.20f),
            floatArrayOf(-0.28f, 0.34f), floatArrayOf(-0.02f, 0.36f), floatArrayOf(0.24f, 0.34f), floatArrayOf(-0.16f, -0.19f),
            floatArrayOf(0.04f, 0.02f), floatArrayOf(0.32f, -0.16f)
        )
        val hsScales = FloatArray(hsPositions.size) { 0.84f + rng.nextFloat() * 0.34f }
        val hsFootprints = Array(hsPositions.size) { i ->
            val hx = wf.x + hsPositions[i][0] * wf.w
            val hz = wf.z + hsPositions[i][1] * wf.d
            floatArrayOf(hx, hz, 0.72f * hsScales[i])
        }

        // 4. Ultra-dense organic scattered 3D golden grain X-tuft clusters (~1,520 randomly-rotated clumps, ZERO straight lines!)
        val margin = 0.55f
        val innerX0 = xMin + margin; val innerX1 = xMax - margin
        val innerZ0 = zMin + margin; val innerZ1 = zMax - margin
        val wheatTarget = bucket(MatId.WHEAT_BLADES)
        val gridCols = 39
        val gridRows = 39
        val stepX = (innerX1 - innerX0) / gridCols
        val stepZ = (innerZ1 - innerZ0) / gridRows
        val yBot = 0.032f

        for (rz in 0 until gridRows) {
            for (cxIdx in 0 until gridCols) {
                val px = innerX0 + (cxIdx + 0.08f + rng.nextFloat() * 0.84f) * stepX
                val pz = innerZ0 + (rz + 0.08f + rng.nextFloat() * 0.84f) * stepZ

                // Leave clean circular nesting pocket directly under sculpted haystacks (볏가리)
                var insideStack = false
                for (fp in hsFootprints) {
                    val ddx = px - fp[0]; val ddz = pz - fp[1]
                    if (ddx * ddx + ddz * ddz < fp[2] * fp[2]) {
                        insideStack = true
                        break
                    }
                }
                if (insideStack) continue

                val wave = sin(px * 0.23f + pz * 0.17f) * 0.5f + 0.5f
                val h = 0.72f + wave * 0.16f + (rng.nextFloat() - 0.5f) * 0.12f
                val halfW = 0.58f + rng.nextFloat() * 0.24f
                val baseYaw = rng.nextFloat() * PI.toFloat()
                val micro = (rng.nextFloat() - 0.5f) * 0.07f
                val rCol = lin((0.91f + wave * 0.09f + micro).coerceIn(0.80f, 1.02f))
                val gCol = lin((0.86f + wave * 0.10f + micro).coerceIn(0.75f, 0.99f))
                val bCol = lin((0.76f + wave * 0.11f + micro * 0.7f).coerceIn(0.64f, 0.92f))
                // Coherent golden afternoon wind lean across the field
                val windX = 0.14f + wave * 0.09f
                val windZ = 0.08f + wave * 0.05f

                for (card in 0 until 2) {
                    val ang = baseYaw + card * (PI.toFloat() * 0.5f) + (rng.nextFloat() - 0.5f) * 0.28f
                    val tx = cos(ang); val tz = sin(ang)
                    val nx = -tz; val nz = tx
                    val uStart = rng.nextFloat() * 4.0f
                    val uLen = 0.52f + rng.nextFloat() * 0.22f
                    val flip = ((cxIdx + rz + card) and 1) == 1
                    val u0 = if (flip) uStart + uLen else uStart
                    val u1 = if (flip) uStart else uStart + uLen
                    val tilt = if (card == 0) 0.16f else -0.14f
                    val lx = windX + nx * tilt
                    val lz = windZ + nz * tilt

                    val ax = px - tx * halfW; val az = pz - tz * halfW
                    val bx = px + tx * halfW; val bz = pz + tz * halfW
                    val wnxv = wnx(nx, nz) * 0.55f
                    val wnzv = wnz(nx, nz) * 0.55f
                    val wnyv = 0.83f

                    wheatTarget.pushVertex(wx(ax, az), yBot, wz(ax, az), wnxv, wnyv, wnzv, u0, 1f, rCol, gCol, bCol)
                    wheatTarget.pushVertex(wx(bx, bz), yBot, wz(bx, bz), wnxv, wnyv, wnzv, u1, 1f, rCol, gCol, bCol)
                    wheatTarget.pushVertex(wx(bx + lx, bz + lz), yBot + h, wz(bx + lx, bz + lz), wnxv, wnyv, wnzv, u1, 0f, rCol, gCol, bCol)

                    wheatTarget.pushVertex(wx(ax, az), yBot, wz(ax, az), wnxv, wnyv, wnzv, u0, 1f, rCol, gCol, bCol)
                    wheatTarget.pushVertex(wx(bx + lx, bz + lz), yBot + h, wz(bx + lx, bz + lz), wnxv, wnyv, wnzv, u1, 0f, rCol, gCol, bCol)
                    wheatTarget.pushVertex(wx(ax + lx, az + lz), yBot + h, wz(ax + lx, az + lz), wnxv, wnyv, wnzv, u0, 0f, rCol, gCol, bCol)
                }
            }
        }

        // 5. 18 smooth 7-ring organic bell-profile sculpted haystacks (볏가리) + propped harvest sheaves (볏단)
        for (idx in hsPositions.indices) {
            val sc = hsScales[idx]
            val hx = hsFootprints[idx][0]
            val hz = hsFootprints[idx][1]
            addSculptedHaystack(hx, hz, sc, seedAngle = rng.nextFloat() * TWO_PI)

            // Tied harvest sheaf bundle (볏단) propped organically next to alternating haystacks
            if (idx % 2 == 0) {
                val bx = hx + 0.94f * sc
                val bz = hz + 0.34f * sc
                val sr = lin(0.95f); val sg = lin(0.84f); val sb = lin(0.46f)
                addCylinder(MatId.WHEAT_GOLD, bx, 0f, bz, 0.31f * sc, 0.21f * sc, 0.36f * sc, segs = 10, lr = sr, lg = sg, lb = sb, capTop = false, botAO = 0.60f, topAO = 0.92f)
                addCylinder(MatId.TIMBER_BARN, bx, 0.33f * sc, bz, 0.23f * sc, 0.23f * sc, 0.06f * sc, segs = 10, capTop = false, botAO = 0.74f, topAO = 0.88f)
                addCone(MatId.WHEAT_GOLD, bx, 0.38f * sc, bz, 0.28f * sc, 0.38f * sc, segs = 10, lr = lin(0.98f), lg = lin(0.88f), lb = lin(0.50f), botAO = 0.82f, topAO = 1.10f)
            }
        }
    }

    // True 3D corrugated plowed soil ridges (두둑) & dark drainage troughs (고랑) registered 1:1 with MatId.CROP_SOIL
    private fun addPlowedFurrowMesh(
        cx: Float, cz: Float, w: Float, d: Float,
        numRidges: Int, subZ: Int
    ) {
        val target = bucket(MatId.CROP_SOIL)
        val x0 = cx - w * 0.5f
        val z0 = cz - d * 0.5f
        val stepX = w / numRidges
        val vRepeat = d / 6.4f
        // Cross-section across one ridge: [fracX, heightY, normalX, normalY, aoShade]
        val prof = arrayOf(
            floatArrayOf(0.00f, 0.025f, 0.00f, 1.00f, 0.72f),  // deep damp furrow trough
            floatArrayOf(0.22f, 0.115f, -0.44f, 0.90f, 0.96f), // sunlit west ridge slope
            floatArrayOf(0.50f, 0.152f, 0.00f, 1.00f, 1.06f),  // rounded tilled loam crest
            floatArrayOf(0.78f, 0.115f, 0.44f, 0.90f, 0.86f),  // shaded east ridge slope
            floatArrayOf(1.00f, 0.025f, 0.00f, 1.00f, 0.72f)   // next furrow trough
        )
        val lr = lin(0.96f); val lg = lin(0.94f); val lb = lin(0.92f)
        for (r in 0 until numRidges) {
            val rx0 = x0 + r * stepX
            for (s in 0 until 4) {
                val pA = prof[s]; val pB = prof[s + 1]
                val ax = rx0 + pA[0] * stepX; val bx = rx0 + pB[0] * stepX
                val ay = pA[1]; val by = pB[1]
                val uA = (r + pA[0]) / 8f; val uB = (r + pB[0]) / 8f
                val aoA = pA[4]; val aoB = pB[4]
                val nAx = wnx(pA[2], 0f); val nAz = wnz(pA[2], 0f); val nAy = pA[3]
                val nBx = wnx(pB[2], 0f); val nBz = wnz(pB[2], 0f); val nBy = pB[3]

                for (iz in 0 until subZ) {
                    val tz0 = iz.toFloat() / subZ
                    val tz1 = (iz + 1).toFloat() / subZ
                    val zz0 = z0 + tz0 * d
                    val zz1 = z0 + tz1 * d
                    val v0 = tz0 * vRepeat; val v1 = tz1 * vRepeat

                    target.pushVertex(wx(ax, zz0), ay, wz(ax, zz0), nAx, nAy, nAz, uA, v0, lr * aoA, lg * aoA, lb * aoA)
                    target.pushVertex(wx(ax, zz1), ay, wz(ax, zz1), nAx, nAy, nAz, uA, v1, lr * aoA, lg * aoA, lb * aoA)
                    target.pushVertex(wx(bx, zz1), by, wz(bx, zz1), nBx, nBy, nBz, uB, v1, lr * aoB, lg * aoB, lb * aoB)

                    target.pushVertex(wx(ax, zz0), ay, wz(ax, zz0), nAx, nAy, nAz, uA, v0, lr * aoA, lg * aoA, lb * aoA)
                    target.pushVertex(wx(bx, zz1), by, wz(bx, zz1), nBx, nBy, nBz, uB, v1, lr * aoB, lg * aoB, lb * aoB)
                    target.pushVertex(wx(bx, zz0), by, wz(bx, zz0), nBx, nBy, nBz, uB, v0, lr * aoB, lg * aoB, lb * aoB)
                }
            }
        }
    }

    // Segmented, outward-fanning alpha-cutout 3D leafy potato/vegetable row curtain (MatId.CROP_PLANTS)
    private fun addCropPlantCurtain(
        x1: Float, z1: Float, x2: Float, z2: Float,
        segs: Int, yBot: Float, baseHeight: Float, tileWidth: Float,
        uOffset: Float, flipU: Boolean, leanTilt: Float,
        crateFootprints: Array<FloatArray>,
        rng: FastRng
    ) {
        val target = bucket(MatId.CROP_PLANTS)
        val dx = x2 - x1; val dz = z2 - z1
        val totalLen = hypot(dx, dz)
        if (totalLen < 0.25f) return
        val nxBase = -dz / totalLen
        val nzBase = dx / totalLen
        val uSpan = totalLen / tileWidth

        for (i in 0 until segs) {
            val t0 = i.toFloat() / segs
            val t1 = (i + 1).toFloat() / segs
            val tm = (t0 + t1) * 0.5f
            val mx = x1 + dx * tm
            val mz = z1 + dz * tm

            var insideCrate = false
            for (fp in crateFootprints) {
                val ddx = mx - fp[0]; val ddz = mz - fp[1]
                if (ddx * ddx + ddz * ddz < fp[2] * fp[2]) {
                    insideCrate = true
                    break
                }
            }
            if (insideCrate) continue

            val ax = x1 + dx * t0; val az = z1 + dz * t0
            val bx = x1 + dx * t1; val bz = z1 + dz * t1

            val wave0 = sin(ax * 0.42f + az * 0.35f) * 0.5f + 0.5f
            val wave1 = sin(bx * 0.42f + bz * 0.35f) * 0.5f + 0.5f
            val h0 = baseHeight + wave0 * 0.11f + sin(ax * 1.9f - az * 1.6f) * 0.045f
            val h1 = baseHeight + wave1 * 0.11f + sin(bx * 1.9f - bz * 1.6f) * 0.045f

            val leanX = nxBase * leanTilt
            val leanZ = nzBase * leanTilt
            val u0 = if (flipU) uOffset + (1f - t0) * uSpan else uOffset + t0 * uSpan
            val u1 = if (flipU) uOffset + (1f - t1) * uSpan else uOffset + t1 * uSpan

            // Subtle natural foliage vigor variation (rich deep emerald -> warm sunlit olive)
            val micro = (rng.nextFloat() - 0.5f) * 0.12f
            val r0 = lin((0.86f + wave0 * 0.12f + micro).coerceIn(0.72f, 1.0f))
            val g0 = lin((0.91f + wave0 * 0.09f + micro * 0.9f).coerceIn(0.78f, 1.0f))
            val b0 = lin((0.80f + wave0 * 0.10f + micro * 0.7f).coerceIn(0.68f, 0.96f))
            val r1 = lin((0.86f + wave1 * 0.12f + micro).coerceIn(0.72f, 1.0f))
            val g1 = lin((0.91f + wave1 * 0.09f + micro * 0.9f).coerceIn(0.78f, 1.0f))
            val b1 = lin((0.80f + wave1 * 0.10f + micro * 0.7f).coerceIn(0.68f, 0.96f))

            val wnxv = wnx(nxBase, nzBase) * 0.65f
            val wnzv = wnz(nxBase, nzBase) * 0.65f
            val wnyv = 0.76f

            target.pushVertex(wx(ax, az), yBot, wz(ax, az), wnxv, wnyv, wnzv, u0, 1f, r0, g0, b0)
            target.pushVertex(wx(bx, bz), yBot, wz(bx, bz), wnxv, wnyv, wnzv, u1, 1f, r1, g1, b1)
            target.pushVertex(wx(bx + leanX, bz + leanZ), yBot + h1, wz(bx + leanX, bz + leanZ), wnxv, wnyv, wnzv, u1, 0f, r1, g1, b1)

            target.pushVertex(wx(ax, az), yBot, wz(ax, az), wnxv, wnyv, wnzv, u0, 1f, r0, g0, b0)
            target.pushVertex(wx(bx + leanX, bz + leanZ), yBot + h1, wz(bx + leanX, bz + leanZ), wnxv, wnyv, wnzv, u1, 0f, r1, g1, b1)
            target.pushVertex(wx(ax + leanX, az + leanZ), yBot + h0, wz(ax + leanX, az + leanZ), wnxv, wnyv, wnzv, u0, 0f, r0, g0, b0)
        }
    }

    // Sculpted wooden slatted potato harvest crate brimming with freshly dug golden-tan potatoes + optional burlap sack
    private fun addSculptedHarvestCrate(x: Float, z: Float, rot: Float, withSack: Boolean) {
        setGroup(x, z, rot)
        val y0 = 0.10f
        // 4 sturdy corner posts
        for (px in floatArrayOf(-0.27f, 0.27f)) {
            for (pz in floatArrayOf(-0.24f, 0.24f)) {
                addBox(MatId.TIMBER_DARK, px, y0 + 0.23f, pz, 0.065f, 0.46f, 0.065f, botAO = 0.66f, topAO = 0.96f)
            }
        }
        // Crate bottom + 2 tiers of slatted side planks with realistic shadow gaps
        addBox(MatId.TIMBER_DARK, 0f, y0 + 0.04f, 0f, 0.56f, 0.05f, 0.50f, botAO = 0.62f, topAO = 0.78f)
        for (tierY in floatArrayOf(y0 + 0.14f, y0 + 0.34f)) {
            addBox(MatId.TIMBER_BARN, 0f, tierY, -0.25f, 0.58f, 0.14f, 0.045f, botAO = 0.74f, topAO = 0.98f)
            addBox(MatId.TIMBER_BARN, 0f, tierY, 0.25f, 0.58f, 0.14f, 0.045f, botAO = 0.74f, topAO = 0.98f)
            addBox(MatId.TIMBER_BARN, -0.28f, tierY, 0f, 0.045f, 0.14f, 0.52f, botAO = 0.74f, topAO = 0.98f)
            addBox(MatId.TIMBER_BARN, 0.28f, tierY, 0f, 0.045f, 0.14f, 0.52f, botAO = 0.74f, topAO = 0.98f)
        }
        // Brimming mound of freshly dug golden-tan potatoes inside the crate!
        val pr = lin(0.76f); val pg = lin(0.61f); val pb = lin(0.36f)
        addSmoothLobe(MatId.WHEAT_GOLD, 0f, y0 + 0.36f, 0f, 0.24f, 0.14f, 0.21f, pr, pg, pb)
        addSmoothLobe(MatId.WHEAT_GOLD, -0.10f, y0 + 0.42f, 0.06f, 0.09f, 0.065f, 0.075f, lin(0.82f), lin(0.66f), lin(0.40f))
        addSmoothLobe(MatId.WHEAT_GOLD, 0.09f, y0 + 0.43f, -0.05f, 0.085f, 0.06f, 0.08f, lin(0.72f), lin(0.56f), lin(0.32f))
        addSmoothLobe(MatId.WHEAT_GOLD, 0.02f, y0 + 0.45f, 0.08f, 0.08f, 0.055f, 0.07f, lin(0.80f), lin(0.64f), lin(0.38f))

        // Companion plump cinched burlap potato sack (감자 포대) propped beside alternating crates
        if (withSack) {
            val sr = lin(0.68f); val sg = lin(0.59f); val sb = lin(0.42f)
            addSmoothLobe(MatId.CANVAS_COLOR, 0.52f, y0 + 0.24f, 0.08f, 0.22f, 0.26f, 0.20f, sr, sg, sb)
            addCylinder(MatId.TIMBER_DARK, 0.52f, y0 + 0.44f, 0.08f, 0.10f, 0.10f, 0.045f, segs = 8, capTop = false)
            addCylinder(MatId.CANVAS_COLOR, 0.52f, y0 + 0.48f, 0.08f, 0.09f, 0.15f, 0.10f, segs = 8, lr = sr, lg = sg, lb = sb, capTop = false)
        }
        resetGroup()
    }

    // 10. ULTRA-PRECISION PLOWED POTATO / CROP FIELD (초정밀 감자 밭):
    //     38 true 3D corrugated raised soil ridges (두둑) & moist troughs (고랑) with 1024px loam soil (MatId.CROP_SOIL)
    //     + low beveled earthen field border (밭두렁) + interlocking alpha-cutout 3D leafy potato bushes & blossoms (MatId.CROP_PLANTS)
    //     + 12 sculpted slatted timber harvest crates brimming with golden-tan potatoes & burlap sacks!
    private fun buildPotatoField() {
        resetGroup()
        val pf = AnnoLayout.potatoField
        val rng = FastRng(9090)
        val numRows = 38
        val stepX = pf.w / numRows
        val xMin = pf.x - pf.w * 0.5f
        val xMax = pf.x + pf.w * 0.5f
        val zMin = pf.z - pf.d * 0.5f
        val zMax = pf.z + pf.d * 0.5f

        // 1. True 3D corrugated 38-ridge plowed furrow & moist topsoil mesh registered 1:1 with MatId.CROP_SOIL
        addPlowedFurrowMesh(pf.x, pf.z, pf.w - 0.08f, pf.d - 0.08f, numRidges = numRows, subZ = 6)

        // 2. Low beveled dark-earth field border (밭두렁) grounding the plowed rows organically into the meadow
        val br = lin(0.54f); val bg = lin(0.45f); val bb = lin(0.30f)
        addBeveledLevee(xMin - 0.10f, zMin, xMax + 0.10f, zMin, botHalfW = 0.28f, topHalfW = 0.12f, height = 0.13f, lr = br, lg = bg, lb = bb)
        addBeveledLevee(xMin - 0.10f, zMax, xMax + 0.10f, zMax, botHalfW = 0.28f, topHalfW = 0.12f, height = 0.13f, lr = br, lg = bg, lb = bb)
        addBeveledLevee(xMin, zMin - 0.10f, xMin, zMax + 0.10f, botHalfW = 0.28f, topHalfW = 0.12f, height = 0.13f, lr = br, lg = bg, lb = bb)
        addBeveledLevee(xMax, zMin - 0.10f, xMax, zMax + 0.10f, botHalfW = 0.28f, topHalfW = 0.12f, height = 0.13f, lr = br, lg = bg, lb = bb)

        // 3. Precompute 12 harvest crate & burlap sack cluster locations (leave clean pockets in foliage!)
        val crateCoords = Array(12) {
            val cx = pf.x + (rng.nextFloat() - 0.5f) * pf.w * 0.80f
            val cz = pf.z + (rng.nextFloat() - 0.5f) * pf.d * 0.80f
            floatArrayOf(cx, cz, 0.70f, rng.nextFloat() * PI.toFloat())
        }

        // 4. Ultra-dense interlocking alpha-cutout 3D leafy potato rows & cross-baffle bush tufts along all 38 raised ridges!
        val zBot = zMin + 0.52f
        val zTop = zMax - 0.52f
        val crossTuftsPerRidge = 14
        val crossHalfW = 0.27f

        for (r in 0 until numRows) {
            val ridgeX = xMin + (r + 0.50f) * stepX
            val baseH = 0.48f + (rng.nextFloat() - 0.5f) * 0.08f

            // 4a. Paired outward-fanning V-shaped longitudinal leafy curtains rooted right into the 3D ridge crest
            addCropPlantCurtain(
                ridgeX - 0.06f, zBot, ridgeX - 0.06f, zTop,
                segs = 10, yBot = 0.122f, baseHeight = baseH, tileWidth = 2.65f,
                uOffset = rng.nextFloat() * 7.5f, flipU = (r % 2 == 0), leanTilt = -0.17f,
                crateFootprints = crateCoords, rng = rng
            )
            addCropPlantCurtain(
                ridgeX + 0.06f, zBot, ridgeX + 0.06f, zTop,
                segs = 10, yBot = 0.122f, baseHeight = baseH + 0.02f, tileWidth = 2.65f,
                uOffset = rng.nextFloat() * 7.5f, flipU = (r % 2 == 1), leanTilt = 0.17f,
                crateFootprints = crateCoords, rng = rng
            )

            // 4b. Angled cross-baffle leafy plant tufts seated along each ridge so every bush looks lush & 3D from all 360 deg!
            for (k in 0 until crossTuftsPerRidge) {
                val f = (k + 0.5f) / crossTuftsPerRidge
                val pz = zBot + f * (zTop - zBot) + (rng.nextFloat() - 0.5f) * 0.55f
                val ang = if ((r + k) % 2 == 0) 0.54f else -0.54f
                val dx = cos(ang) * crossHalfW
                val dz = sin(ang) * crossHalfW
                addCropPlantCurtain(
                    ridgeX - dx, pz - dz, ridgeX + dx, pz + dz,
                    segs = 1, yBot = 0.120f, baseHeight = baseH * (0.94f + rng.nextFloat() * 0.16f), tileWidth = 1.95f,
                    uOffset = rng.nextFloat() * 8.0f, flipU = ((r + k) % 2 == 0), leanTilt = if (k % 2 == 0) 0.10f else -0.10f,
                    crateFootprints = crateCoords, rng = rng
                )
            }
        }

        // 5. 12 sculpted slatted timber harvest crates overflowing with golden-tan potatoes & burlap potato sacks
        for (i in crateCoords.indices) {
            addSculptedHarvestCrate(crateCoords[i][0], crateCoords[i][1], crateCoords[i][3], withSack = (i % 2 == 0))
        }
        resetGroup()
    }

    // 11. 12 DETAILED WOODEN FARM WAGONS (with true round wheels & side rails) + 60 STROLLING VILLAGERS
    private fun buildCartsAndVillagers() {
        val carts = arrayOf(
            floatArrayOf(-15.5f, 14.5f, 0.30f, 1f), floatArrayOf(-16.2f, 26.5f, -0.20f, 1f),
            floatArrayOf(-4.8f, 3.2f, 1.55f, 0f), floatArrayOf(6.2f, 4.4f, 0.15f, 0f),
            floatArrayOf(14.5f, 10.2f, 1.58f, 0f), floatArrayOf(-10.2f, -9.8f, 0.05f, 0f),
            floatArrayOf(21.0f, -5.2f, 1.62f, 0f), floatArrayOf(28.5f, 13.8f, 0.12f, 1f),
            floatArrayOf(-28.0f, 12.2f, 1.48f, 1f), floatArrayOf(3.5f, 42.5f, 0.40f, 0f),
            floatArrayOf(-22.0f, 39.5f, -0.35f, 0f), floatArrayOf(16.0f, -21.0f, 1.52f, 0f)
        )
        for (c in carts) {
            setGroup(c[0], c[1], c[2])
            // Wagon bed + side rails + axles
            addBox(MatId.TIMBER_BARN, 0f, 0.54f, 0f, 1.15f, 0.26f, 1.98f)
            addBox(MatId.TIMBER_BARN, -0.54f, 0.78f, 0f, 0.07f, 0.28f, 1.92f)
            addBox(MatId.TIMBER_BARN, 0.54f, 0.78f, 0f, 0.07f, 0.28f, 1.92f)
            addBox(MatId.TIMBER_DARK, 0f, 0.36f, -0.58f, 1.38f, 0.09f, 0.09f)
            addBox(MatId.TIMBER_DARK, 0f, 0.36f, 0.58f, 1.38f, 0.09f, 0.09f)
            // 4 true cylindrical wooden wheels
            for (wx in floatArrayOf(-0.66f, 0.66f)) {
                for (wz in floatArrayOf(-0.58f, 0.58f)) {
                    addCartWheel(wx, 0.36f, wz, 0.35f, 0.10f, segs = 10)
                }
            }
            for (sx in floatArrayOf(-0.32f, 0.32f)) addBox(MatId.TIMBER_DARK, sx, 0.52f, 1.46f, 0.07f, 0.07f, 1.06f)
            if (c[3] > 0.5f) {
                addSmoothLobe(MatId.WHEAT_GOLD, 0f, 0.94f, 0f, 0.62f, 0.44f, 0.90f)
            } else {
                addCylinder(MatId.TIMBER_DARK, -0.22f, 0.68f, -0.24f, 0.26f, 0.24f, 0.54f, segs = 8)
                addBox(MatId.TIMBER_BARN, 0.24f, 0.88f, 0.28f, 0.46f, 0.44f, 0.52f)
            }
        }
        resetGroup()

        val rng = FastRng(2026)
        val tunics = arrayOf(
            floatArrayOf(0.46f, 0.28f, 0.21f), floatArrayOf(0.22f, 0.34f, 0.45f),
            floatArrayOf(0.52f, 0.42f, 0.24f), floatArrayOf(0.32f, 0.41f, 0.25f),
            floatArrayOf(0.56f, 0.24f, 0.20f), floatArrayOf(0.64f, 0.57f, 0.46f),
            floatArrayOf(0.27f, 0.27f, 0.30f)
        )
        for (i in 0 until 60) {
            val rd = AnnoLayout.roads[i % AnnoLayout.roads.size]
            val dx = rd.x2 - rd.x1; val dz = rd.z2 - rd.z1
            val len = max(1f, hypot(dx, dz))
            val nx = -dz / len; val nz = dx / len
            val lane = (rng.nextFloat() - 0.5f) * rd.w * 0.58f
            val tc = tunics[i % tunics.size]
            villagerActors.add(
                VillagerActor(
                    x1 = rd.x1 + nx * lane, z1 = rd.z1 + nz * lane,
                    x2 = rd.x2 + nx * lane, z2 = rd.z2 + nz * lane,
                    roadWidth = rd.w,
                    t = rng.nextFloat(),
                    dir = if (rng.nextFloat() > 0.5f) 1f else -1f,
                    speed = (0.9f + rng.nextFloat() * 0.9f) / len,
                    bobPhase = rng.nextFloat() * TWO_PI,
                    r = lin(tc[0]), g = lin(tc[1]), b = lin(tc[2])
                )
            )
        }
    }

    // 12. DENSE MULTI-SPHERE EUROPEAN OAK & LAYERED CONIFER FORESTS + SHRUBS
    private fun buildForestsAndShrubs() {
        resetGroup()
        val rng = FastRng(4242)

        val blockedRects = ArrayList<RectZone>()
        blockedRects.add(RectZone(AnnoLayout.wheatField.x, AnnoLayout.wheatField.z, AnnoLayout.wheatField.w + 2.2f, AnnoLayout.wheatField.d + 2.2f))
        blockedRects.add(RectZone(AnnoLayout.potatoField.x, AnnoLayout.potatoField.z, AnnoLayout.potatoField.w + 2.2f, AnnoLayout.potatoField.d + 2.2f))
        blockedRects.add(RectZone(AnnoLayout.marketPlaza.x, AnnoLayout.marketPlaza.z, AnnoLayout.marketPlaza.w + 2.5f, AnnoLayout.marketPlaza.d + 2.5f))
        blockedRects.add(RectZone(AnnoLayout.festivalPark.x, AnnoLayout.festivalPark.z, AnnoLayout.festivalPark.w + 2.0f, AnnoLayout.festivalPark.d + 2.0f))
        blockedRects.add(RectZone(AnnoLayout.warehouseX, AnnoLayout.warehouseZ, 12.5f, 14.5f))
        blockedRects.add(RectZone(AnnoLayout.grainFarmX, AnnoLayout.grainFarmZ, 10.5f, 14.5f))
        blockedRects.add(RectZone(AnnoLayout.distilleryX, AnnoLayout.distilleryZ, 10.5f, 8.5f))
        for (b in AnnoLayout.cityBlocks) blockedRects.add(RectZone(b.x, b.z, b.w + 2.4f, b.d + 2.4f))
        for (p in AnnoLayout.pastures) blockedRects.add(RectZone(p.x, p.z, p.w + 1.8f, p.d + 1.8f))

        fun isBlocked(x: Float, z: Float): Boolean {
            for (r in blockedRects) {
                if (abs(x - r.x) < r.w * 0.5f && abs(z - r.z) < r.d * 0.5f) return true
            }
            for (rd in AnnoLayout.roads) {
                val minX = min(rd.x1, rd.x2) - rd.w * 0.95f
                val maxX = max(rd.x1, rd.x2) + rd.w * 0.95f
                val minZ = min(rd.z1, rd.z2) - rd.w * 0.95f
                val maxZ = max(rd.z1, rd.z2) + rd.w * 0.95f
                if (x in minX..maxX && z in minZ..maxZ) return true
            }
            return false
        }

        val trees = ArrayList<FloatArray>(320) // [x, z, scale, isConifer, rotY, tintIdx]
        for (i in 0 until 920) {
            val x = (rng.nextFloat() - 0.5f) * (AnnoLayout.WORLD_W - 4f)
            val z = (rng.nextFloat() - 0.5f) * (AnnoLayout.WORLD_D - 4f)
            if (isBlocked(x, z)) continue
            if (x < -34f && x > -54f && z < -20f && z > -42f && rng.nextFloat() < 0.55f) continue

            var tooClose = false
            for (t in trees) {
                val dx = t[0] - x; val dz = t[1] - z
                if (dx * dx + dz * dz < 7.2f) { tooClose = true; break }
            }
            if (!tooClose) {
                trees.add(floatArrayOf(x, z, 0.78f + rng.nextFloat() * 0.74f, if (rng.nextFloat() < 0.28f) 1f else 0f, rng.nextFloat() * TWO_PI, rng.nextFloat()))
            }
        }

        val edges = arrayOf(
            floatArrayOf(-55f, 8f), floatArrayOf(-56f, 16f), floatArrayOf(-57f, 25f), floatArrayOf(-55f, 34f), floatArrayOf(-56f, 44f),
            floatArrayOf(-28f, -28f), floatArrayOf(-32f, -16f), floatArrayOf(-34f, -4f), floatArrayOf(-35f, 6f),
            floatArrayOf(60f, -35f), floatArrayOf(61f, -22f), floatArrayOf(60f, -10f), floatArrayOf(61f, 4f), floatArrayOf(60f, 18f), floatArrayOf(61f, 32f), floatArrayOf(59f, 44f),
            floatArrayOf(18f, 52f), floatArrayOf(30f, 53f), floatArrayOf(44f, 52f), floatArrayOf(54f, 51f), floatArrayOf(-44f, 52f), floatArrayOf(-30f, 53f)
        )
        for (pt in edges) {
            if (!isBlocked(pt[0], pt[1])) {
                trees.add(floatArrayOf(pt[0] + (rng.nextFloat() - 0.5f) * 1.6f, pt[1] + (rng.nextFloat() - 0.5f) * 1.6f, 0.95f + rng.nextFloat() * 0.52f, if (rng.nextFloat() < 0.35f) 1f else 0f, rng.nextFloat() * TWO_PI, rng.nextFloat()))
            }
        }

        // Subtle natural botanical tints applied over real studio-photographed oak/conifer leaf textures
        val broadleafPal = arrayOf(
            floatArrayOf(0.98f, 1.00f, 0.90f), floatArrayOf(0.88f, 0.94f, 0.84f),
            floatArrayOf(1.06f, 1.02f, 0.84f), floatArrayOf(0.84f, 0.92f, 0.86f), floatArrayOf(1.04f, 1.04f, 0.88f)
        )
        val coniferPal = arrayOf(
            floatArrayOf(0.84f, 0.94f, 0.86f), floatArrayOf(0.76f, 0.88f, 0.82f), floatArrayOf(0.92f, 0.98f, 0.88f)
        )

        for (tIdx in trees.indices) {
            val t = trees[tIdx]
            val tx = t[0]; val tz = t[1]; val s = t[2]; val isCon = t[3] > 0.5f; val rot = t[4]
            setGroup(tx, tz, rot)
            if (!isCon) {
                val c = broadleafPal[(t[5] * broadleafPal.size).toInt().coerceIn(0, broadleafPal.size - 1)]
                addPhotorealOakTree(0f, 0f, s, tIdx * 17 + 3, c[0], c[1], c[2], isCourtyard = false)
            } else {
                val c = coniferPal[(t[5] * coniferPal.size).toInt().coerceIn(0, coniferPal.size - 1)]
                addPhotorealConiferTree(0f, 0f, s, tIdx * 23 + 7, c[0], c[1], c[2])
            }
        }

        // Dense photorealistic ground shrubs & bushes tucked along woods, fences & meadows
        resetGroup()
        var bPlaced = 0
        for (i in 0 until 550) {
            if (bPlaced >= 180) break
            val x = (rng.nextFloat() - 0.5f) * (AnnoLayout.WORLD_W - 6f)
            val z = (rng.nextFloat() - 0.5f) * (AnnoLayout.WORLD_D - 6f)
            if (isBlocked(x, z)) continue
            val sc = 0.42f + rng.nextFloat() * 0.52f
            val c = broadleafPal[rng.nextInt(broadleafPal.size)]
            addPhotorealShrub(x, z, sc, bPlaced * 19 + 5, c[0] * 0.94f, c[1] * 0.96f, c[2] * 0.92f)
            bPlaced++
        }
    }

    // Smooth sculpted smoke puff unit mesh
    private fun buildSmokePuffUnitMesh(): FloatArray {
        resetGroup()
        val list = FloatList(2048)
        addSmoothLobe(MatId.SMOKE, 0f, 0f, 0f, 0.35f, 0.28f, 0.35f, 0.92f, 0.91f, 0.88f, aoStrength = 0.22f, target = list)
        return list.toTrimmedArray()
    }

    // Ultra-precision 3D curly-fleece sheep unit mesh (facing +Z, standing on y=0).
    // Sculpted 3D billowy fleece tuft displacement + woolly forehead topknot + fluffy bobtail + woolly leg breeches
    // + tapered Suffolk muzzle & drooping velvety ears, mapped to MatId.SHEEP_WOOL 1024px curly fleece PBR!
    private fun buildSheepUnitMesh(): FloatArray {
        resetGroup()
        val list = FloatList(24576)

        // 3D curly fleece tuft surface height function for genuinely tactile lumpy wool silhouette & sunlit normals
        fun woolTuftRelief(phi: Float, theta: Float, seedOff: Float): Float {
            val sT = sin(theta)
            val a = sin(phi * 6f + seedOff) * cos(theta * 5f + seedOff * 0.7f)
            val b = sin(phi * 11f - theta * 8f + seedOff * 1.3f) * 0.55f
            val c = cos(phi * 9f + theta * 9f - seedOff * 0.9f) * 0.45f
            val billow = (a + b + c) * 0.5f
            // Rounded lumpy tufts (soft valleys, plump domes) attenuated cleanly at poles
            return (billow * 0.65f + abs(billow) * 0.35f) * sT
        }

        // Smooth UV-mapped ellipsoid helper with optional 3D curly wool tuft sculpting & finite-difference normals
        fun addSheepPartLobe(
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            segs: Int, rings: Int,
            uMode: Int, // 0 = seamless curly wool (v=0.03..0.57), 1 = Suffolk face (+Z snout centered), 2 = velvety ear
            tintR: Float, tintG: Float, tintB: Float,
            aoStrength: Float,
            woolReliefAmp: Float = 0f,
            seedOff: Float = 0f,
            snoutTaper: Float = 0f
        ) {
            val lr = lin(tintR); val lg = lin(tintG); val lb = lin(tintB)

            fun evalPos(phi: Float, theta: Float, out: FloatArray) {
                val sinT = sin(theta); val cosT = cos(theta)
                val nxRaw = sinT * sin(phi)
                val nyRaw = cosT
                val nzRaw = sinT * cos(phi)
                var scaleR = 1f
                if (woolReliefAmp > 0f) {
                    scaleR += woolTuftRelief(phi, theta, seedOff) * woolReliefAmp
                }
                var sx = rx * scaleR
                var sy = ry * scaleR
                val sz = rz * scaleR
                // Natural anatomical sheep muzzle taper toward +Z snout
                if (snoutTaper > 0f && nzRaw > 0f) {
                    val t = nzRaw * nzRaw
                    sx *= (1f - snoutTaper * t)
                    sy *= (1f - snoutTaper * 0.72f * t)
                }
                out[0] = cx + sx * nxRaw
                out[1] = cy + sy * nyRaw
                out[2] = cz + sz * nzRaw
            }

            val p0 = FloatArray(3); val pU = FloatArray(3); val pV = FloatArray(3)
            fun emitVert(phi: Float, theta: Float) {
                evalPos(phi, theta, p0)
                val sinT = sin(theta); val cosT = cos(theta)
                var nx: Float; var ny: Float; var nz: Float
                if (woolReliefAmp > 0f && theta > 0.04f && theta < PI.toFloat() - 0.04f) {
                    val eps = 0.035f
                    evalPos(phi + eps, theta, pU)
                    evalPos(phi, theta + eps, pV)
                    val tx = pU[0] - p0[0]; val ty = pU[1] - p0[1]; val tz = pU[2] - p0[2]
                    val bx = pV[0] - p0[0]; val by = pV[1] - p0[1]; val bz = pV[2] - p0[2]
                    // Cross(d/dTheta, d/dPhi) points outward
                    nx = by * tz - bz * ty
                    ny = bz * tx - bx * tz
                    nz = bx * ty - by * tx
                    val nLen = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
                    nx /= nLen; ny /= nLen; nz /= nLen
                } else {
                    val nxRaw = sinT * sin(phi); val nyRaw = cosT; val nzRaw = sinT * cos(phi)
                    nx = nxRaw / rx; ny = nyRaw / ry; nz = nzRaw / rz
                    val nLen = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
                    nx /= nLen; ny /= nLen; nz /= nLen
                }
                // Extra warm crevice darkening inside recessed wool tuft valleys
                val tuftAo = if (woolReliefAmp > 0f) {
                    (0.95f + woolTuftRelief(phi, theta, seedOff) * 0.14f).coerceIn(0.82f, 1.06f)
                } else 1f
                val shade = ((1f - aoStrength) + aoStrength * (0.5f + 0.5f * ny)) * tuftAo
                val u: Float
                val v: Float
                when (uMode) {
                    0 -> {
                        u = ((phi + PI.toFloat()) / TWO_PI) * 2.4f
                        v = 0.03f + (theta / PI.toFloat()) * 0.54f
                    }
                    1 -> {
                        u = 0.273f + (phi / PI.toFloat()) * 0.255f
                        v = 0.622f + (0.5f - cosT * 0.5f) * 0.360f
                    }
                    else -> {
                        u = 0.58f + ((phi + PI.toFloat()) / TWO_PI) * 0.40f
                        v = 0.625f + (0.5f - cosT * 0.5f) * 0.165f
                    }
                }
                list.pushVertex(p0[0], p0[1], p0[2], nx, ny, nz, u, v, lr * shade, lg * shade, lb * shade)
            }

            for (r in 0 until rings) {
                val t0 = (r.toFloat() / rings) * PI.toFloat()
                val t1 = ((r + 1).toFloat() / rings) * PI.toFloat()
                for (s in 0 until segs) {
                    val pA = -PI.toFloat() + (s.toFloat() / segs) * TWO_PI
                    val pB = -PI.toFloat() + ((s + 1).toFloat() / segs) * TWO_PI
                    if (r > 0) {
                        emitVert(pA, t0); emitVert(pB, t1); emitVert(pB, t0)
                    }
                    if (r < rings - 1) {
                        emitVert(pA, t0); emitVert(pA, t1); emitVert(pB, t1)
                    }
                }
            }
        }

        // 1. Billowy 3D sculpted curly-wool fleece body (22x14 high-res tufted fleece + shoulder/rump billows + bobtail + woolly leg cuffs!)
        addSheepPartLobe(0f, 0.315f, 0f, 0.242f, 0.212f, 0.325f, segs = 22, rings = 14, uMode = 0, tintR = 0.99f, tintG = 0.98f, tintB = 0.95f, aoStrength = 0.28f, woolReliefAmp = 0.088f, seedOff = 0.3f)
        addSheepPartLobe(0f, 0.330f, -0.155f, 0.212f, 0.192f, 0.220f, segs = 16, rings = 10, uMode = 0, tintR = 0.97f, tintG = 0.95f, tintB = 0.92f, aoStrength = 0.30f, woolReliefAmp = 0.095f, seedOff = 1.9f)
        addSheepPartLobe(0f, 0.340f, 0.150f, 0.198f, 0.180f, 0.198f, segs = 16, rings = 10, uMode = 0, tintR = 1.00f, tintG = 0.99f, tintB = 0.96f, aoStrength = 0.26f, woolReliefAmp = 0.092f, seedOff = 3.5f)
        // Fluffy wool neck ruff collar & cute woolly bobtail
        addSheepPartLobe(0f, 0.365f, 0.235f, 0.135f, 0.125f, 0.115f, segs = 12, rings = 8, uMode = 0, tintR = 1.00f, tintG = 0.99f, tintB = 0.95f, aoStrength = 0.24f, woolReliefAmp = 0.105f, seedOff = 5.1f)
        addSheepPartLobe(0f, 0.295f, -0.345f, 0.072f, 0.082f, 0.068f, segs = 10, rings = 6, uMode = 0, tintR = 0.96f, tintG = 0.94f, tintB = 0.90f, aoStrength = 0.28f, woolReliefAmp = 0.11f, seedOff = 6.7f)
        // Woolly upper-leg fleece breeches around top of all 4 legs
        for (lx in floatArrayOf(-0.11f, 0.11f)) {
            for (lz in floatArrayOf(-0.16f, 0.14f)) {
                addSheepPartLobe(lx, 0.215f, lz, 0.072f, 0.068f, 0.072f, segs = 10, rings = 6, uMode = 0, tintR = 0.96f, tintG = 0.94f, tintB = 0.90f, aoStrength = 0.32f, woolReliefAmp = 0.09f, seedOff = lx * 7f + lz * 5f)
            }
        }

        // 2. Anatomical Suffolk sheep head with tapered muzzle, fluffy wool forehead topknot & velvety drooping ears!
        addSheepPartLobe(0f, 0.352f, 0.348f, 0.098f, 0.098f, 0.146f, segs = 16, rings = 10, uMode = 1, tintR = 1.00f, tintG = 1.00f, tintB = 1.00f, aoStrength = 0.20f, snoutTaper = 0.36f)
        // Fluffy wool forehead crown topknot (v = 0.625 is head UV, so map into wool region uMode = 0? Wait: keep head moving with neck!)
        // Place topknot inside head UV crown (uMode = 1, upper crown y < 680 is cream scalloped wool!) so it moves with head & grazes!
        addSheepPartLobe(0f, 0.435f, 0.315f, 0.078f, 0.048f, 0.074f, segs = 12, rings = 7, uMode = 1, tintR = 1.00f, tintG = 1.00f, tintB = 0.98f, aoStrength = 0.18f, woolReliefAmp = 0.11f, seedOff = 2.4f)
        addSheepPartLobe(-0.105f, 0.388f, 0.308f, 0.060f, 0.032f, 0.046f, segs = 10, rings = 6, uMode = 2, tintR = 1.00f, tintG = 1.00f, tintB = 1.00f, aoStrength = 0.18f)
        addSheepPartLobe(0.105f, 0.388f, 0.308f, 0.060f, 0.032f, 0.046f, segs = 10, rings = 6, uMode = 2, tintR = 1.00f, tintG = 1.00f, tintB = 1.00f, aoStrength = 0.18f)

        // 3. 4 smooth 10-segment slender dark Suffolk legs shading into glossy cloven keratin hooves
        val legSegs = 10
        val legH = 0.22f; val rBot = 0.035f; val rTop = 0.042f
        val vLegTop = 0.818f; val vLegBot = 0.992f
        val aoBot = lin(0.86f); val aoTop = lin(0.98f)
        for (lx in floatArrayOf(-0.11f, 0.11f)) {
            for (lz in floatArrayOf(-0.16f, 0.14f)) {
                for (i in 0 until legSegs) {
                    val a0 = (i.toFloat() / legSegs) * TWO_PI
                    val a1 = ((i + 1).toFloat() / legSegs) * TWO_PI
                    val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                    val u0 = 0.58f + (i.toFloat() / legSegs) * 0.40f
                    val u1 = 0.58f + ((i + 1).toFloat() / legSegs) * 0.40f
                    list.pushVertex(lx + c0 * rBot, 0f, lz + s0 * rBot, c0, 0f, s0, u0, vLegBot, aoBot, aoBot, aoBot)
                    list.pushVertex(lx + c1 * rTop, legH, lz + s1 * rTop, c1, 0f, s1, u1, vLegTop, aoTop, aoTop, aoTop)
                    list.pushVertex(lx + c1 * rBot, 0f, lz + s1 * rBot, c1, 0f, s1, u1, vLegBot, aoBot, aoBot, aoBot)

                    list.pushVertex(lx + c0 * rBot, 0f, lz + s0 * rBot, c0, 0f, s0, u0, vLegBot, aoBot, aoBot, aoBot)
                    list.pushVertex(lx + c0 * rTop, legH, lz + s0 * rTop, c0, 0f, s0, u0, vLegTop, aoTop, aoTop, aoTop)
                    list.pushVertex(lx + c1 * rTop, legH, lz + s1 * rTop, c1, 0f, s1, u1, vLegTop, aoTop, aoTop, aoTop)
                }
            }
        }
        return list.toTrimmedArray()
    }

    // Exact-envelope smooth multi-stack cylinder with micro-softened rim normals (preserves locked silhouette with zero faceting!)
    private fun addVillagerSmoothCylinder(
        cx: Float, y0: Float, cz: Float,
        rBot: Float, rTop: Float, h: Float,
        segs: Int, vTop: Float, vBot: Float,
        capTop: Boolean, botAO: Float, topAO: Float,
        target: FloatList,
        stacks: Int = 1
    ) {
        val y1 = y0 + h
        val slopeDy = h
        val slopeDr = rBot - rTop
        val slopeLen = max(0.001f, hypot(slopeDy, slopeDr))
        val nHoriz = slopeDy / slopeLen
        val nVert = slopeDr / slopeLen
        val nStacks = max(1, stacks)
        val rimHorizRaw = nHoriz * 0.78f
        val rimVertRaw = nVert * 0.78f + 0.22f
        val rimLen = max(0.001f, hypot(rimHorizRaw, rimVertRaw))
        val rimHoriz = rimHorizRaw / rimLen
        val rimVert = rimVertRaw / rimLen

        for (st in 0 until nStacks) {
            val t0 = st.toFloat() / nStacks
            val t1 = (st + 1).toFloat() / nStacks
            val ya = y0 + h * t0
            val yb = y0 + h * t1
            val ra = rBot + (rTop - rBot) * t0
            val rb = rBot + (rTop - rBot) * t1
            val va = vBot + (vTop - vBot) * t0
            val vb = vBot + (vTop - vBot) * t1
            val aoa = botAO + (topAO - botAO) * t0
            val aob = botAO + (topAO - botAO) * t1
            val useRimTop = capTop && st == nStacks - 1
            val topNH = if (useRimTop) rimHoriz else nHoriz
            val topNV = if (useRimTop) rimVert else nVert

            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                val u0 = i.toFloat() / segs; val u1 = (i + 1).toFloat() / segs
                val x00 = cx + c0 * ra; val z00 = cz + s0 * ra
                val x10 = cx + c1 * ra; val z10 = cz + s1 * ra
                val x01 = cx + c0 * rb; val z01 = cz + s0 * rb
                val x11 = cx + c1 * rb; val z11 = cz + s1 * rb
                val nx0 = c0 * nHoriz; val nz0 = s0 * nHoriz
                val nx1 = c1 * nHoriz; val nz1 = s1 * nHoriz
                val tnx0 = c0 * topNH; val tnz0 = s0 * topNH
                val tnx1 = c1 * topNH; val tnz1 = s1 * topNH

                target.pushVertex(x00, ya, z00, nx0, nVert, nz0, u0, va, aoa, aoa, aoa)
                target.pushVertex(x11, yb, z11, tnx1, topNV, tnz1, u1, vb, aob, aob, aob)
                target.pushVertex(x10, ya, z10, nx1, nVert, nz1, u1, va, aoa, aoa, aoa)

                target.pushVertex(x00, ya, z00, nx0, nVert, nz0, u0, va, aoa, aoa, aoa)
                target.pushVertex(x01, yb, z01, tnx0, topNV, tnz0, u0, vb, aob, aob, aob)
                target.pushVertex(x11, yb, z11, tnx1, topNV, tnz1, u1, vb, aob, aob, aob)
            }
        }

        if (capTop && rTop > 0.005f) {
            val capV = vTop + (vBot - vTop) * 0.14f
            val capEdgeH = nHoriz * 0.24f
            val capEdgeV = 0.97f
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                val u0 = i.toFloat() / segs; val u1 = (i + 1).toFloat() / segs
                val x01 = cx + c0 * rTop; val z01 = cz + s0 * rTop
                val x11 = cx + c1 * rTop; val z11 = cz + s1 * rTop
                target.pushVertex(cx, y1, cz, 0f, 1f, 0f, 0.5f, capV, topAO, topAO, topAO)
                target.pushVertex(x11, y1, z11, c1 * capEdgeH, capEdgeV, s1 * capEdgeH, u1, capV, topAO, topAO, topAO)
                target.pushVertex(x01, y1, z01, c0 * capEdgeH, capEdgeV, s0 * capEdgeH, u0, capV, topAO, topAO, topAO)
            }
        }
    }

    // Smooth lofted anatomical cross-section mesh (u=0.25 = exact forward +Z) for realistic human coat, sleeves & limbs!
    private fun addLoftedRings(
        ringsY: FloatArray,
        ringsCx: FloatArray,
        ringsCz: FloatArray,
        ringsRx: FloatArray,
        ringsRz: FloatArray,
        ringsV: FloatArray,
        ringsAO: FloatArray,
        segs: Int,
        target: FloatList,
        capTop: Boolean = false,
        capBot: Boolean = false,
        pleatAmp: Float = 0f,
        uCenter: Float = 0f,
        uSpan: Float = 1f
    ) {
        val nR = ringsY.size
        val px = Array(nR) { FloatArray(segs + 1) }
        val py = Array(nR) { FloatArray(segs + 1) }
        val pz = Array(nR) { FloatArray(segs + 1) }

        for (r in 0 until nR) {
            val y = ringsY[r]
            val cx = ringsCx[r]; val cz = ringsCz[r]
            val rx = ringsRx[r]; val rz = ringsRz[r]
            // Subtle tailored cloth pleat ripple on lower coat skirt rings only
            val skirtT = if (pleatAmp > 0f) (1f - r.toFloat() / max(1, nR - 1)).coerceIn(0f, 1f) else 0f
            val pAmp = pleatAmp * skirtT * skirtT
            for (s in 0..segs) {
                val a = (s.toFloat() / segs) * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val pleat = if (pAmp > 0f) 1f + sin(a * 6f) * pAmp else 1f
                px[r][s] = cx + ca * rx * pleat
                py[r][s] = y
                pz[r][s] = cz + sa * rz * pleat
            }
        }

        val nx = Array(nR) { FloatArray(segs + 1) }
        val ny = Array(nR) { FloatArray(segs + 1) }
        val nz = Array(nR) { FloatArray(segs + 1) }
        for (r in 0 until nR) {
            val rPrev = max(0, r - 1)
            val rNext = min(nR - 1, r + 1)
            for (s in 0..segs) {
                val sPrev = (s - 1 + segs) % segs
                val sNext = (s + 1) % segs
                val ux = px[r][sNext] - px[r][sPrev]
                val uy = py[r][sNext] - py[r][sPrev]
                val uz = pz[r][sNext] - pz[r][sPrev]
                val vx = px[rNext][s] - px[rPrev][s]
                val vy = py[rNext][s] - py[rPrev][s]
                val vz = pz[rNext][s] - pz[rPrev][s]
                // Cross(v_up, u_ccw) points outward!
                var nnx = vy * uz - vz * uy
                var nny = vz * ux - vx * uz
                var nnz = vx * uy - vy * ux
                val len = max(1e-5f, sqrt(nnx * nnx + nny * nny + nnz * nnz))
                nx[r][s] = nnx / len; ny[r][s] = nny / len; nz[r][s] = nnz / len
            }
        }

        for (r in 0 until nR - 1) {
            val v0 = ringsV[r]; val v1 = ringsV[r + 1]
            val ao0 = ringsAO[r]; val ao1 = ringsAO[r + 1]
            for (s in 0 until segs) {
                val u0 = uCenter + (s.toFloat() / segs) * uSpan
                val u1 = uCenter + ((s + 1).toFloat() / segs) * uSpan
                target.pushVertex(px[r][s], py[r][s], pz[r][s], nx[r][s], ny[r][s], nz[r][s], u0, v0, ao0, ao0, ao0)
                target.pushVertex(px[r + 1][s + 1], py[r + 1][s + 1], pz[r + 1][s + 1], nx[r + 1][s + 1], ny[r + 1][s + 1], nz[r + 1][s + 1], u1, v1, ao1, ao1, ao1)
                target.pushVertex(px[r][s + 1], py[r][s + 1], pz[r][s + 1], nx[r][s + 1], ny[r][s + 1], nz[r][s + 1], u1, v0, ao0, ao0, ao0)

                target.pushVertex(px[r][s], py[r][s], pz[r][s], nx[r][s], ny[r][s], nz[r][s], u0, v0, ao0, ao0, ao0)
                target.pushVertex(px[r + 1][s], py[r + 1][s], pz[r + 1][s], nx[r + 1][s], ny[r + 1][s], nz[r + 1][s], u0, v1, ao1, ao1, ao1)
                target.pushVertex(px[r + 1][s + 1], py[r + 1][s + 1], pz[r + 1][s + 1], nx[r + 1][s + 1], ny[r + 1][s + 1], nz[r + 1][s + 1], u1, v1, ao1, ao1, ao1)
            }
        }

        if (capTop) {
            val top = nR - 1
            val vTop = ringsV[top]; val ao = ringsAO[top]
            for (s in 0 until segs) {
                val u0 = uCenter + (s.toFloat() / segs) * uSpan
                val u1 = uCenter + ((s + 1).toFloat() / segs) * uSpan
                target.pushVertex(ringsCx[top], ringsY[top], ringsCz[top], 0f, 1f, 0f, uCenter + 0.5f * uSpan, vTop, ao, ao, ao)
                target.pushVertex(px[top][s + 1], py[top][s + 1], pz[top][s + 1], 0f, 1f, 0f, u1, vTop, ao, ao, ao)
                target.pushVertex(px[top][s], py[top][s], pz[top][s], 0f, 1f, 0f, u0, vTop, ao, ao, ao)
            }
        }
        if (capBot) {
            val vBot = ringsV[0]; val ao = ringsAO[0] * 0.85f
            for (s in 0 until segs) {
                val u0 = uCenter + (s.toFloat() / segs) * uSpan
                val u1 = uCenter + ((s + 1).toFloat() / segs) * uSpan
                target.pushVertex(ringsCx[0], ringsY[0], ringsCz[0], 0f, -1f, 0f, uCenter + 0.5f * uSpan, vBot, ao, ao, ao)
                target.pushVertex(px[0][s], py[0][s], pz[0][s], 0f, -1f, 0f, u0, vBot, ao, ao, ao)
                target.pushVertex(px[0][s + 1], py[0][s + 1], pz[0][s + 1], 0f, -1f, 0f, u1, vBot, ao, ao, ao)
            }
        }
    }

    // Smooth anatomical ellipsoid with optional jawline/nose/cranial sculpting (u=0.25 = exact front +Z)
    private fun addVillagerSmoothEllipsoid(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        rings: Int, segs: Int,
        vTop: Float, vBot: Float,
        aoStrength: Float,
        target: FloatList,
        sculptHumanHead: Boolean = false,
        uCenter: Float = 0f,
        uSpan: Float = 1f
    ) {
        val invRx = 1f / max(0.01f, rx)
        val invRy = 1f / max(0.01f, ry)
        val invRz = 1f / max(0.01f, rz)
        val minShade = 1f - aoStrength

        fun evalHead(phi: Float, th: Float, out: FloatArray) {
            val sp = sin(phi); val cp = cos(phi)
            val ux = sp * cos(th); val uy = cp; val uz = sp * sin(th)
            var px = ux * rx; var py = uy * ry; var pz = uz * rz
            if (sculptHumanHead) {
                // Realistic European cranial anatomy: tapered chin/jawline, fuller occiput, gentle brow & nose ridge
                if (uy < 0f) {
                    val jawT = (-uy).coerceIn(0f, 1f)
                    px *= (1f - jawT * 0.24f)
                    pz *= (1f - jawT * 0.14f)
                    // Subtle chin projection in +Z
                    if (uz > 0.35f) pz += (uz - 0.35f) * jawT * 0.010f
                }
                // Subtle anatomical nose bridge right at front center (+Z, around eye-to-mouth latitude)
                if (uz > 0.72f && uy > -0.35f && uy < 0.24f) {
                    val nxMask = max(0f, 1f - abs(ux) / 0.26f)
                    val nyMask = max(0f, 1f - abs(uy + 0.06f) / 0.28f)
                    pz += nxMask * nxMask * nyMask * 0.016f
                }
            }
            out[0] = cx + px; out[1] = cy + py; out[2] = cz + pz
        }

        val p0 = FloatArray(3)
        fun pushVert(r: Int, s: Int) {
            val phi = (r.toFloat() / rings) * PI.toFloat()
            val th = (s.toFloat() / segs) * TWO_PI
            val sp = sin(phi); val cp = cos(phi)
            val ux = sp * cos(th); val uy = cp; val uz = sp * sin(th)
            evalHead(phi, th, p0)
            var nx = ux * invRx; var ny = uy * invRy; var nz = uz * invRz
            val invLen = 1f / max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx *= invLen; ny *= invLen; nz *= invLen
            val u = uCenter + (s.toFloat() / segs) * uSpan
            val v = vTop + (r.toFloat() / rings) * (vBot - vTop)
            val shade = (minShade + aoStrength * (ny * 0.5f + 0.5f)).coerceIn(0.68f, 1.06f)
            target.pushVertex(p0[0], p0[1], p0[2], nx, ny, nz, u, v, shade, shade, shade)
        }

        for (r in 0 until rings) {
            for (s in 0 until segs) {
                if (r < rings - 1) {
                    pushVert(r, s)
                    pushVert(r + 1, s + 1)
                    pushVert(r + 1, s)
                }
                if (r > 0) {
                    pushVert(r, s)
                    pushVert(r, s + 1)
                    pushVert(r + 1, s + 1)
                }
            }
        }
    }

    // Ultra-detailed anatomical European villager tailored wool coat + articulated 3D left/right sleeves!
    // Maps cleanly to MatId.VILLAGER_GARMENT 1024px real photographic herringbone wool, lapels, shirt, cravat & leather belt.
    private fun buildVillagerTunicUnitMesh(): FloatArray {
        resetGroup()
        val list = FloatList(24576)

        // 1. Anatomically proportioned European tailored coat torso (flared knee skirt -> cinched belted waist -> broad chest -> collar)
        val torsoY  = floatArrayOf(0.215f, 0.255f, 0.305f, 0.355f, 0.388f, 0.422f, 0.475f, 0.528f, 0.562f, 0.588f)
        val torsoCx = FloatArray(torsoY.size) { 0f }
        val torsoCz = floatArrayOf(-0.008f, -0.005f, -0.002f, 0.000f, 0.002f, 0.004f, 0.006f, 0.004f, 0.000f, -0.002f)
        val torsoRx = floatArrayOf(0.146f, 0.136f, 0.122f, 0.104f, 0.097f, 0.103f, 0.118f, 0.124f, 0.118f, 0.056f)
        val torsoRz = floatArrayOf(0.118f, 0.108f, 0.095f, 0.083f, 0.079f, 0.083f, 0.090f, 0.088f, 0.082f, 0.054f)
        // Align leather belt (v = 0.60..0.65) cleanly onto the cinched waist rings (y = 0.388..0.422)!
        val torsoV  = floatArrayOf(0.995f, 0.905f, 0.800f, 0.695f, 0.630f, 0.585f, 0.505f, 0.425f, 0.378f, 0.355f)
        val torsoAO = floatArrayOf(0.76f,  0.81f,  0.86f,  0.90f,  0.92f,  0.94f,  0.98f,  1.01f,  1.02f,  0.98f)
        addLoftedRings(torsoY, torsoCx, torsoCz, torsoRx, torsoRz, torsoV, torsoAO, segs = 28, target = list, capTop = true, capBot = false, pleatAmp = 0.042f)

        // Tailored shoulder yoke & turned coat collar (maps to clean dyed herringbone wool v = 0.04..0.32)
        addVillagerSmoothEllipsoid(
            cx = 0f, cy = 0.562f, cz = 0f,
            rx = 0.142f, ry = 0.056f, rz = 0.096f,
            rings = 10, segs = 24, vTop = 0.04f, vBot = 0.30f,
            aoStrength = 0.16f, target = list
        )

        // 2. Sculpted 3D articulated LEFT & RIGHT coat sleeves (deltoid shoulder -> upper arm -> elbow -> forearm -> cuff!)
        // Cleanly separated from the waist (abs(x) >= 0.125) so arms visibly swing independently in MAIN_VS!
        for (side in floatArrayOf(-1f, 1f)) {
            // Rounded deltoid shoulder cap bridging yoke to sleeve
            addVillagerSmoothEllipsoid(
                cx = side * 0.132f, cy = 0.548f, cz = 0f,
                rx = 0.042f, ry = 0.044f, rz = 0.042f,
                rings = 8, segs = 14, vTop = 0.06f, vBot = 0.28f,
                aoStrength = 0.18f, target = list
            )
            val armY  = floatArrayOf(0.302f, 0.322f, 0.368f, 0.415f, 0.462f, 0.512f, 0.550f)
            val armCx = floatArrayOf(side * 0.144f, side * 0.144f, side * 0.143f, side * 0.142f, side * 0.139f, side * 0.136f, side * 0.130f)
            val armCz = floatArrayOf(0.018f, 0.016f, 0.010f, 0.002f, 0.000f, 0.000f, 0.000f)
            val armRx = floatArrayOf(0.025f, 0.027f, 0.029f, 0.032f, 0.035f, 0.038f, 0.039f)
            val armRz = floatArrayOf(0.026f, 0.028f, 0.030f, 0.033f, 0.036f, 0.039f, 0.040f)
            val armV  = floatArrayOf(0.31f,  0.27f,  0.22f,  0.17f,  0.13f,  0.09f,  0.05f)
            val armAO = floatArrayOf(0.84f,  0.87f,  0.90f,  0.93f,  0.96f,  0.99f,  1.01f)
            addLoftedRings(armY, armCx, armCz, armRx, armRz, armV, armAO, segs = 14, target = list, capTop = false, capBot = true)
        }
        return list.toTrimmedArray()
    }

    // Ultra-detailed anatomical European villager head, neck, ears, curved hat, sculpted hands, articulated legs & shaped boots!
    // Maps seamlessly to MatId.VILLAGER_HEAD (v=0..0.54 studio face/skin/hair, v=0.56..0.78 wool hat, v=0.80..1.00 trousers & leather boots).
    private fun buildVillagerHeadUnitMesh(): FloatArray {
        resetGroup()
        val list = FloatList(32768)

        // 1. True cylindrical human neck seamlessly joining collar (y=0.57) and jawline (y=0.64)
        addVillagerSmoothCylinder(
            cx = 0f, y0 = 0.568f, cz = -0.004f,
            rBot = 0.044f, rTop = 0.039f, h = 0.072f,
            segs = 18, vTop = 0.44f, vBot = 0.52f,
            capTop = false, botAO = 0.78f, topAO = 0.94f, target = list, stacks = 2
        )

        // 2. Anatomically sculpted European human head (jaw taper + chin + nose bridge + studio portrait face & hair)
        addVillagerSmoothEllipsoid(
            cx = 0f, cy = 0.706f, cz = 0.002f,
            rx = 0.084f, ry = 0.098f, rz = 0.089f,
            rings = 20, segs = 34, vTop = 0.00f, vBot = 0.535f,
            aoStrength = 0.14f, target = list, sculptHumanHead = true
        )
        // Subtle sculpted human ears on left & right temples (sampled from warm skin cheek area u=0.25, v=0.40..0.46)
        for (side in floatArrayOf(-1f, 1f)) {
            addVillagerSmoothEllipsoid(
                cx = side * 0.082f, cy = 0.700f, cz = -0.008f,
                rx = 0.015f, ry = 0.024f, rz = 0.018f,
                rings = 6, segs = 10, vTop = 0.40f, vBot = 0.47f,
                aoStrength = 0.18f, target = list, uCenter = 0.22f, uSpan = 0.06f
            )
        }

        // 3. Tailored 19th-century curved-brim wool-felt hat (curved dip front/back + gentle side curl + tapered crown!)
        val brimSegs = 32
        val bY = 0.774f; val bThick = 0.016f
        val rIn = 0.078f; val rOut = 0.138f
        for (i in 0 until brimSegs) {
            val a0 = (i.toFloat() / brimSegs) * TWO_PI
            val a1 = ((i + 1).toFloat() / brimSegs) * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val u0 = i.toFloat() / brimSegs; val u1 = (i + 1).toFloat() / brimSegs
            // Classic homburg/fedora subtle front/back dip and side lift!
            val curl0 = (c0 * c0 - s0 * s0) * 0.011f
            val curl1 = (c1 * c1 - s1 * s1) * 0.011f
            val yOutTop0 = bY + bThick + curl0; val yOutTop1 = bY + bThick + curl1
            val yOutBot0 = bY + curl0;          val yOutBot1 = bY + curl1
            val xIn0 = c0 * rIn; val zIn0 = s0 * rIn
            val xIn1 = c1 * rIn; val zIn1 = s1 * rIn
            val xOut0 = c0 * rOut; val zOut0 = s0 * rOut
            val xOut1 = c1 * rOut; val zOut1 = s1 * rOut
            // Upper brim surface
            list.pushVertex(xIn0, bY + bThick, zIn0, c0 * 0.15f, 0.98f, s0 * 0.15f, u0, 0.60f, 0.96f, 0.96f, 0.96f)
            list.pushVertex(xOut1, yOutTop1, zOut1, c1 * 0.22f, 0.97f, s1 * 0.22f, u1, 0.65f, 1.00f, 1.00f, 1.00f)
            list.pushVertex(xOut0, yOutTop0, zOut0, c0 * 0.22f, 0.97f, s0 * 0.22f, u0, 0.65f, 1.00f, 1.00f, 1.00f)
            list.pushVertex(xIn0, bY + bThick, zIn0, c0 * 0.15f, 0.98f, s0 * 0.15f, u0, 0.60f, 0.96f, 0.96f, 0.96f)
            list.pushVertex(xIn1, bY + bThick, zIn1, c1 * 0.15f, 0.98f, s1 * 0.15f, u1, 0.60f, 0.96f, 0.96f, 0.96f)
            list.pushVertex(xOut1, yOutTop1, zOut1, c1 * 0.22f, 0.97f, s1 * 0.22f, u1, 0.65f, 1.00f, 1.00f, 1.00f)
            // Outer brim rim edge
            list.pushVertex(xOut0, yOutBot0, zOut0, c0, 0f, s0, u0, 0.67f, 0.86f, 0.86f, 0.86f)
            list.pushVertex(xOut1, yOutTop1, zOut1, c1, 0f, s1, u1, 0.64f, 0.96f, 0.96f, 0.96f)
            list.pushVertex(xOut1, yOutBot1, zOut1, c1, 0f, s1, u1, 0.67f, 0.86f, 0.86f, 0.86f)
            list.pushVertex(xOut0, yOutBot0, zOut0, c0, 0f, s0, u0, 0.67f, 0.86f, 0.86f, 0.86f)
            list.pushVertex(xOut0, yOutTop0, zOut0, c0, 0f, s0, u0, 0.64f, 0.96f, 0.96f, 0.96f)
            list.pushVertex(xOut1, yOutTop1, zOut1, c1, 0f, s1, u1, 0.64f, 0.96f, 0.96f, 0.96f)
            // Under-brim surface
            list.pushVertex(xIn0, bY, zIn0, 0f, -1f, 0f, u0, 0.66f, 0.78f, 0.78f, 0.78f)
            list.pushVertex(xOut0, yOutBot0, zOut0, 0f, -1f, 0f, u0, 0.68f, 0.82f, 0.82f, 0.82f)
            list.pushVertex(xOut1, yOutBot1, zOut1, 0f, -1f, 0f, u1, 0.68f, 0.82f, 0.82f, 0.82f)
            list.pushVertex(xIn0, bY, zIn0, 0f, -1f, 0f, u0, 0.66f, 0.78f, 0.78f, 0.78f)
            list.pushVertex(xOut1, yOutBot1, zOut1, 0f, -1f, 0f, u1, 0.68f, 0.82f, 0.82f, 0.82f)
            list.pushVertex(xIn1, bY, zIn1, 0f, -1f, 0f, u1, 0.66f, 0.78f, 0.78f, 0.78f)
        }
        // Tapered sculpted hat crown with satin ribbon band (v = 0.56..0.78)
        val crownY  = floatArrayOf(0.786f, 0.806f, 0.838f, 0.862f, 0.876f)
        val crownCx = FloatArray(5) { 0f }
        val crownCz = FloatArray(5) { 0.002f }
        val crownRx = floatArrayOf(0.086f, 0.084f, 0.080f, 0.072f, 0.052f)
        val crownRz = floatArrayOf(0.092f, 0.090f, 0.085f, 0.077f, 0.056f)
        val crownV  = floatArrayOf(0.775f, 0.735f, 0.655f, 0.595f, 0.565f)
        val crownAO = floatArrayOf(0.88f,  0.92f,  0.97f,  1.01f,  1.03f)
        addLoftedRings(crownY, crownCx, crownCz, crownRx, crownRz, crownV, crownAO, segs = 28, target = list, capTop = true)

        // 4. Sculpted 3D human LEFT & RIGHT HANDS (abs(x) > 0.11, y = 0.25..0.305) mapped to natural skin tone (v < 0.54)!
        for (side in floatArrayOf(-1f, 1f)) {
            // Sculpted palm & gently curved fingers right below coat wrist cuff
            addVillagerSmoothEllipsoid(
                cx = side * 0.144f, cy = 0.282f, cz = 0.022f,
                rx = 0.018f, ry = 0.028f, rz = 0.024f,
                rings = 8, segs = 12, vTop = 0.42f, vBot = 0.50f,
                aoStrength = 0.18f, target = list, uCenter = 0.22f, uSpan = 0.06f
            )
            // Tapered finger tip cluster & inner thumb
            addVillagerSmoothEllipsoid(
                cx = side * 0.141f, cy = 0.258f, cz = 0.028f,
                rx = 0.014f, ry = 0.018f, rz = 0.017f,
                rings = 6, segs = 10, vTop = 0.43f, vBot = 0.49f,
                aoStrength = 0.20f, target = list, uCenter = 0.22f, uSpan = 0.06f
            )
            addVillagerSmoothEllipsoid(
                cx = side * 0.128f, cy = 0.278f, cz = 0.036f,
                rx = 0.010f, ry = 0.014f, rz = 0.014f,
                rings = 5, segs = 8, vTop = 0.43f, vBot = 0.49f,
                aoStrength = 0.18f, target = list, uCenter = 0.22f, uSpan = 0.06f
            )
        }

        // 5. True 2-joint articulated human LEGS (upper trouser thigh + knee + tapered calf + shaped forward-toed leather boots!)
        for (side in floatArrayOf(-1f, 1f)) {
            val lx = side * 0.056f
            // Upper trouser thigh -> knee -> tapered calf -> ankle (y = 0.065..0.335, tucked cleanly up under coat hem!)
            val legY  = floatArrayOf(0.062f, 0.105f, 0.155f, 0.195f, 0.255f, 0.335f)
            val legCx = FloatArray(6) { lx }
            val legCz = floatArrayOf(-0.004f, -0.005f, -0.002f, 0.003f, 0.002f, 0.000f)
            val legRx = floatArrayOf(0.030f, 0.034f, 0.037f, 0.040f, 0.044f, 0.047f)
            val legRz = floatArrayOf(0.032f, 0.035f, 0.038f, 0.041f, 0.045f, 0.048f)
            val legV  = floatArrayOf(0.920f, 0.875f, 0.840f, 0.822f, 0.812f, 0.804f)
            val legAO = floatArrayOf(0.84f,  0.88f,  0.92f,  0.95f,  0.96f,  0.92f)
            addLoftedRings(legY, legCx, legCz, legRx, legRz, legV, legAO, segs = 16, target = list, capTop = true)

            // Shaped oiled-calfskin European leather boot: heel + arched instep + rounded forward toe box (y = 0.0..0.070)!
            val bootY  = floatArrayOf(0.000f, 0.018f, 0.042f, 0.066f)
            val bootCx = FloatArray(4) { lx }
            val bootCz = floatArrayOf(0.024f, 0.022f, 0.012f, -0.002f)
            val bootRx = floatArrayOf(0.032f, 0.033f, 0.032f, 0.030f)
            val bootRz = floatArrayOf(0.056f, 0.056f, 0.046f, 0.034f)
            val bootV  = floatArrayOf(0.996f, 0.972f, 0.942f, 0.916f)
            val bootAO = floatArrayOf(0.76f,  0.84f,  0.90f,  0.92f)
            addLoftedRings(bootY, bootCx, bootCz, bootRx, bootRz, bootV, bootAO, segs = 16, target = list, capTop = true, capBot = true)
        }
        return list.toTrimmedArray()
    }

    companion object {
        private const val TWO_PI = 6.2831855f
        private const val SPHERE_RINGS = 4
        private const val SPHERE_SEGS = 8

        private val SPHERE_UNIT: FloatArray = FloatArray((SPHERE_RINGS + 1) * (SPHERE_SEGS + 1) * 5).also { arr ->
            var idx = 0
            for (r in 0..SPHERE_RINGS) {
                val phi = (r.toFloat() / SPHERE_RINGS) * PI.toFloat()
                val sp = sin(phi)
                val cp = cos(phi)
                val v = r.toFloat() / SPHERE_RINGS
                for (s in 0..SPHERE_SEGS) {
                    val th = (s.toFloat() / SPHERE_SEGS) * TWO_PI
                    arr[idx++] = sp * cos(th)
                    arr[idx++] = cp
                    arr[idx++] = sp * sin(th)
                    arr[idx++] = s.toFloat() / SPHERE_SEGS
                    arr[idx++] = v
                }
            }
        }
    }
}
