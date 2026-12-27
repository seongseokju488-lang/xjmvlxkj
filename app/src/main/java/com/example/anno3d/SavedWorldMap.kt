package com.example.anno3d

import android.graphics.Bitmap

data class ContinentMarker(
    val id: String,
    val nameKo: String,
    val climateKo: String,
    val x: Float,
    val z: Float,
    val accentHex: Long,
    val isCapital: Boolean = false
)

data class SavedWorldMap(
    val id: String,
    val mapMode: WorldMapMode,
    val nameKo: String,
    val subtitleEn: String,
    val badgeKo: String,
    val worldScaleKo: String,
    val summaryKo: String,
    val highlightsKo: List<String>,
    val continents: List<ContinentMarker>,
    val spawnX: Float,
    val spawnZ: Float,
    val spawnDistance: Float,
    val defaultWeather: WeatherType
)

data class MapLaunchRequest(
    val savedMap: SavedWorldMap,
    val weather: WeatherType,
    val customTarget: Triple<Float, Float, Float>? = null,
    val openAtlasImmediately: Boolean = false
)

/**
 * Authoritative registry of playable saved worlds:
 * 1. "9개 대륙" — the full 9-continent world built so far (unchanged).
 * 2. "단일 초대륙" — a single unified supercontinent matching all 9 continents combined,
 *    with the locked central zone's sunlit temperate Anno-1800 graphics and all requested terrains.
 */
object SavedMapCatalog {
    const val NINE_CONTINENTS_ID = "nine_continents"
    const val SUPERCONTINENT_ID = "supercontinent"

    private val cachedAtlasBitmaps = arrayOfNulls<Bitmap>(WorldMapMode.entries.size)

    val nineContinentsMap: SavedWorldMap by lazy {
        SavedWorldMap(
            id = NINE_CONTINENTS_ID,
            mapMode = WorldMapMode.NINE_CONTINENTS,
            nameKo = "9개 대륙",
            subtitleEn = "NINE CONTINENTS",
            badgeKo = "저장된 맵 · 고정 배치",
            worldScaleKo = "9대륙 · 20무인도 · 2극지",
            summaryKo = "중앙 아우렐리아 대륙의 왕관 마을, 왕립 외성벽, 마차 제작소, 강변 모래지형을 비롯해 9개 고정 대륙과 20개 무인도가 펼쳐진 완성형 제국 월드입니다.",
            highlightsKo = listOf(
                "9개 대륙 · 20개 무인도 고정",
                "아우렐리아 왕립 외성벽",
                "아노 마차 제작소 · 26개 영지 시설",
                "강변 모래지형 · 4대 강 · 6대 호수"
            ),
            continents = listOf(
                ContinentMarker(
                    id = "aurelia",
                    nameKo = "아우렐리아",
                    climateKo = "메인 · 온대 평원",
                    x = 0f,
                    z = 0f,
                    accentHex = 0xFFE5C17B,
                    isCapital = true
                ),
                ContinentMarker(
                    id = "valeria",
                    nameKo = "발레리아",
                    climateKo = "북부 온대 초원",
                    x = 0f + WorldGeography.VALERIA_DX,
                    z = -12800f + WorldGeography.VALERIA_DZ,
                    accentHex = 0xFF83C763
                ),
                ContinentMarker(
                    id = "sylvania",
                    nameKo = "실바니아",
                    climateKo = "남부 온대 구릉",
                    x = 0f + WorldGeography.SYLVANIA_DX,
                    z = 12800f + WorldGeography.SYLVANIA_DZ,
                    accentHex = 0xFF78B458
                ),
                ContinentMarker(
                    id = "avalon",
                    nameKo = "아발론",
                    climateKo = "서부 해협 반도",
                    x = -21000f + WorldGeography.AVALON_DX,
                    z = 0f + WorldGeography.AVALON_DZ,
                    accentHex = 0xFF82BE62
                ),
                ContinentMarker(
                    id = "eldoria",
                    nameKo = "엘도리아",
                    climateKo = "동부 환초 내해",
                    x = 21000f + WorldGeography.ELDORIA_DX,
                    z = 0f + WorldGeography.ELDORIA_DZ,
                    accentHex = 0xFF5FBAD4
                ),
                ContinentMarker(
                    id = "nordheim",
                    nameKo = "노르드하임",
                    climateKo = "북서 빙하 타이가",
                    x = -14800f + WorldGeography.NORDHEIM_DX,
                    z = -11400f + WorldGeography.NORDHEIM_DZ,
                    accentHex = 0xFF9AD4EA
                ),
                ContinentMarker(
                    id = "solaris",
                    nameKo = "솔라리스",
                    climateKo = "북동 붉은 협곡",
                    x = 14800f + WorldGeography.SOLARIS_DX,
                    z = -11400f + WorldGeography.SOLARIS_DZ,
                    accentHex = 0xFFE08B55
                ),
                ContinentMarker(
                    id = "saharania",
                    nameKo = "사하라니아",
                    climateKo = "남서 황금 사막",
                    x = -14800f + WorldGeography.SAHARANIA_DX,
                    z = 11400f + WorldGeography.SAHARANIA_DZ,
                    accentHex = 0xFFF0C66B
                ),
                ContinentMarker(
                    id = "verdantia",
                    nameKo = "베르단티아",
                    climateKo = "남동 열대 군도",
                    x = 14800f + WorldGeography.VERDANTIA_DX,
                    z = 11400f + WorldGeography.VERDANTIA_DZ,
                    accentHex = 0xFF4EC27B
                )
            ),
            spawnX = 2.5f,
            spawnZ = 8.5f,
            spawnDistance = 102f,
            defaultWeather = WeatherType.CLEAR
        )
    }

    val supercontinentMap: SavedWorldMap by lazy {
        val sc = SupercontinentSpec.FEATURE_SCALE
        SavedWorldMap(
            id = SUPERCONTINENT_ID,
            mapMode = WorldMapMode.SUPERCONTINENT,
            nameKo = "단일 초대륙",
            subtitleEn = "UNIFIED SUPERCONTINENT · 10X",
            badgeKo = "저장된 맵 · 10배 초대륙",
            worldScaleKo = "9대륙 합산의 10배 크기 · 단일 온대 초대륙",
            summaryKo = "9개 대륙을 모두 합친 면적의 10배 규모로 확장된 초거대 단일 초대륙입니다. 고정 중앙 구역과 동일한 화사한 온대 그래픽과 해상도를 유지하며 왕립 외성벽, 마차 제작소, 16대 강, 40개 강변 모래지형, 진흙·꽃지대, 숲·철광산·석산, 해안 영지가 전역에 배치되어 있습니다.",
            highlightsKo = listOf(
                "9개 대륙 합산 × 10배 초대형 면적",
                "고정 구역 동일 온대 그래픽·해상도",
                "왕립 외성벽 · 마차 제작소 · 26개 시설",
                "16대 강 · 40 강변 모래 · 20 진흙 · 54 꽃지대"
            ),
            continents = listOf(
                ContinentMarker(
                    id = "sc_aurelia",
                    nameKo = "아우렐리아 왕도",
                    climateKo = "중앙 고정 영지 · 외성벽",
                    x = 0f,
                    z = 0f,
                    accentHex = 0xFFE5C17B,
                    isCapital = true
                ),
                ContinentMarker(
                    id = "sc_north",
                    nameKo = "북부 왕립 평원",
                    climateKo = "북부 강변 모래 · 꽃지대",
                    x = 0f,
                    z = -9600f * sc,
                    accentHex = 0xFF83C763
                ),
                ContinentMarker(
                    id = "sc_south",
                    nameKo = "남부 황금 곡창",
                    climateKo = "남부 대하천 · 목초지",
                    x = 0f,
                    z = 9600f * sc,
                    accentHex = 0xFF9ED164
                ),
                ContinentMarker(
                    id = "sc_west",
                    nameKo = "서부 에메랄드 평원",
                    climateKo = "서부 대숲 · 진흙지대",
                    x = -12600f * sc,
                    z = 0f,
                    accentHex = 0xFF6AB86A
                ),
                ContinentMarker(
                    id = "sc_east",
                    nameKo = "동부 햇살 고원",
                    climateKo = "동부 호수 · 철광산",
                    x = 12600f * sc,
                    z = 0f,
                    accentHex = 0xFF7AC97E
                ),
                ContinentMarker(
                    id = "sc_nw",
                    nameKo = "북서부 비취 계곡",
                    climateKo = "온대 삼림 · 강변 모래",
                    x = -11400f * sc,
                    z = -7800f * sc,
                    accentHex = 0xFF6BBF84
                ),
                ContinentMarker(
                    id = "sc_ne",
                    nameKo = "북동부 벚꽃 능선",
                    climateKo = "온대 구릉 · 야생화 초원",
                    x = 11400f * sc,
                    z = -7800f * sc,
                    accentHex = 0xFFE8A4B4
                ),
                ContinentMarker(
                    id = "sc_sw",
                    nameKo = "남서부 버들 강변",
                    climateKo = "습지 진흙 · 석산 지대",
                    x = -11400f * sc,
                    z = 7800f * sc,
                    accentHex = 0xFF8BC470
                ),
                ContinentMarker(
                    id = "sc_se",
                    nameKo = "남동부 해안 구릉",
                    climateKo = "온대 해안 · 산호초 해역",
                    x = 11400f * sc,
                    z = 7800f * sc,
                    accentHex = 0xFF5FBAD4
                )
            ),
            spawnX = 2.5f,
            spawnZ = 8.5f,
            spawnDistance = 102f,
            defaultWeather = WeatherType.CLEAR
        )
    }

    val savedMaps: List<SavedWorldMap> by lazy {
        listOf(nineContinentsMap, supercontinentMap)
    }

    fun findById(id: String): SavedWorldMap {
        return savedMaps.firstOrNull { it.id == id } ?: nineContinentsMap
    }

    fun getOrBuildAtlasBitmap(mode: WorldMapMode = WorldGeography.currentMapMode): Bitmap {
        val idx = mode.ordinal
        cachedAtlasBitmaps[idx]?.let { if (!it.isRecycled) return it }
        synchronized(this) {
            cachedAtlasBitmaps[idx]?.let { if (!it.isRecycled) return it }
            val prevMode = WorldGeography.currentMapMode
            val switched = prevMode != mode
            if (switched) WorldGeography.setMapMode(mode)
            val workers = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(2, 6)
            val pool = java.util.concurrent.Executors.newFixedThreadPool(workers) { r ->
                Thread(r, "AtlasPreviewWorker").apply { isDaemon = true }
            }
            return try {
                WorldGeography.warmUpCaches(pool)
                val (atlas, bathy) = WorldGeography.generateAtlasAndBathymetryBitmaps(pool)
                if (!bathy.isRecycled) bathy.recycle()
                cachedAtlasBitmaps[idx] = atlas
                atlas
            } finally {
                pool.shutdownNow()
                if (switched) WorldGeography.setMapMode(prevMode)
            }
        }
    }
}
