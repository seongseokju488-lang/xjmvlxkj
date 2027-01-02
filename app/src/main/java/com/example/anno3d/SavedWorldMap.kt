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
 * 3. "실제 지구 대륙" — real globe continent shapes at 1/1,000 of Earth's real land area (~148,940 km²),
 *    rendered with the locked central zone's Anno-1800 graphics quality.
 */
object SavedMapCatalog {
    const val NINE_CONTINENTS_ID = "nine_continents"
    const val SUPERCONTINENT_ID = "supercontinent"
    const val REAL_EARTH_ID = "real_earth"
    const val CENTRAL_SEA_ID = "central_sea"
    const val FOUR_CONTINENTS_ID = "four_continents"
    const val DONUT_CONTINENT_ID = "donut_continent"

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
                    nameKo = "아마존 대우림",
                    climateKo = "동부 아마존 열대우림 · 대하",
                    x = 14800f + WorldGeography.VERDANTIA_DX,
                    z = 11400f + WorldGeography.VERDANTIA_DZ,
                    accentHex = 0xFF22A055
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

    val realEarthMap: SavedWorldMap by lazy {
        SavedWorldMap(
            id = REAL_EARTH_ID,
            mapMode = WorldMapMode.REAL_EARTH,
            nameKo = "실제 지구 대륙",
            subtitleEn = "REAL EARTH GLOBE · 1/1,000 SCALE",
            badgeKo = "저장된 맵 · 실제 지구 1/1,000",
            worldScaleKo = "실제 지구 육지 면적 1/1,000 (~148,940 km²) · 7대륙",
            summaryKo = "실제 지구본의 대륙·반도·내해·주요 섬의 형태를 1/1,000 면적으로 정밀 구현한 지구 월드입니다. 고정 중앙 구역과 동일한 화사한 온대 PBR 그래픽으로 한반도·유럽·아메리카·아프리카·호주·남극과 세계 대하천·산맥·23개 도시가 펼쳐집니다.",
            highlightsKo = listOf(
                "실제 지구본 대륙 · 한반도·유럽·미주·호주",
                "실제 육지 면적 1/1,000 (~148,940 km²)",
                "고정 구역 동일 온대 PBR 그래픽",
                "세계 12대 대하천 · 히말라야·알프스·안데스 · 23도시"
            ),
            continents = listOf(
                ContinentMarker(
                    id = "earth_aurelia",
                    nameKo = "중앙 아우렐리아",
                    climateKo = "중앙 아프리카 · 고정 영지",
                    x = 0f,
                    z = 0f,
                    accentHex = 0xFFE5C17B,
                    isCapital = true
                ),
                ContinentMarker(
                    id = "earth_europe",
                    nameKo = "유럽 대륙",
                    climateKo = "알프스 · 다뉴브 · 런던·파리·로마",
                    x = RealEarthSpec.lonToX(10f),
                    z = RealEarthSpec.latToZ(49f),
                    accentHex = 0xFF83C763
                ),
                ContinentMarker(
                    id = "earth_east_asia",
                    nameKo = "아시아·한반도",
                    climateKo = "한강 · 양쯔강 · 서울·도쿄·베이징",
                    x = RealEarthSpec.lonToX(127.5f),
                    z = RealEarthSpec.latToZ(37.2f),
                    accentHex = 0xFFE8A4B4
                ),
                ContinentMarker(
                    id = "earth_north_america",
                    nameKo = "북아메리카",
                    climateKo = "로키 · 미시시피 · 뉴욕·시카고",
                    x = RealEarthSpec.lonToX(-98f),
                    z = RealEarthSpec.latToZ(42f),
                    accentHex = 0xFF6AB86A
                ),
                ContinentMarker(
                    id = "earth_south_america",
                    nameKo = "남아메리카",
                    climateKo = "안데스 · 아마존 · 리우·부에노스",
                    x = RealEarthSpec.lonToX(-58f),
                    z = RealEarthSpec.latToZ(-14f),
                    accentHex = 0xFF4EC27B
                ),
                ContinentMarker(
                    id = "earth_oceania",
                    nameKo = "오세아니아",
                    climateKo = "호주 대륙 · 대보초 · 시드니",
                    x = RealEarthSpec.lonToX(135f),
                    z = RealEarthSpec.latToZ(-25f),
                    accentHex = 0xFFE08B55
                ),
                ContinentMarker(
                    id = "earth_south_asia",
                    nameKo = "인도·히말라야",
                    climateKo = "히말라야 · 갠지스 · 델리",
                    x = RealEarthSpec.lonToX(79f),
                    z = RealEarthSpec.latToZ(24f),
                    accentHex = 0xFFF0C66B
                ),
                ContinentMarker(
                    id = "earth_greenland",
                    nameKo = "그린란드",
                    climateKo = "북극 빙하 · 대서양 북부",
                    x = RealEarthSpec.lonToX(-42f),
                    z = RealEarthSpec.latToZ(72f),
                    accentHex = 0xFF9AD4EA
                ),
                ContinentMarker(
                    id = "earth_antarctica",
                    nameKo = "남극 대륙",
                    climateKo = "남극 설원 · 종단 산맥",
                    x = RealEarthSpec.lonToX(25f),
                    z = RealEarthSpec.latToZ(-76f),
                    accentHex = 0xFFBCE4F7
                )
            ),
            spawnX = 2.5f,
            spawnZ = 8.5f,
            spawnDistance = 102f,
            defaultWeather = WeatherType.CLEAR
        )
    }

    val centralSeaMap: SavedWorldMap by lazy {
        SavedWorldMap(
            id = CENTRAL_SEA_ID,
            mapMode = WorldMapMode.CENTRAL_SEA,
            nameKo = "중앙 내해 대륙",
            subtitleEn = "CENTRAL INLAND SEA · 10×",
            badgeKo = "10배 확장 환형 대륙 · 고정 구역 그래픽",
            worldScaleKo = "9대륙 합산 10배 육지 · 중앙 원형 바다",
            summaryKo = "중앙에 동그란 내해가 자리하고 사방 전체가 비옥한 대륙으로 둘러싸인 3:2 환형 월드입니다. 기존 대비 10배 확장된 초대형 육지 면적에 고정 구역의 화창한 아노 1800 온대 그래픽과 16개 항구·내륙 도시, 8대 방사형 강을 그대로 담았습니다.",
            highlightsKo = listOf(
                "중앙 원형 바다 · 사방 연속 대륙",
                "육지 면적 10배 확장 (126,000×84,000)",
                "고정 구역 100% 아노 1800 온대 그래픽",
                "16개 환형 항구·도시 · 8대 강 · 12개 호수"
            ),
            continents = listOf(
                ContinentMarker(
                    id = "central_sea_south_harbor",
                    nameKo = "남부 왕립 대항구",
                    climateKo = "수도 · 남부 내해 해안",
                    x = CentralSeaSpec.SPAWN_X,
                    z = CentralSeaSpec.SPAWN_Z,
                    accentHex = 0xFFE5C17B,
                    isCapital = true
                ),
                ContinentMarker(
                    id = "central_sea_basin",
                    nameKo = "중앙 원형 내해",
                    climateKo = "원형 내해 · 산호초 · 고래",
                    x = 0f,
                    z = 0f,
                    accentHex = 0xFF42A8C9
                ),
                ContinentMarker(
                    id = "central_sea_north",
                    nameKo = "북부 내해 평원",
                    climateKo = "북부 왕관 항구 · 고원",
                    x = 0f,
                    z = -33600f,
                    accentHex = 0xFF6BB56B
                ),
                ContinentMarker(
                    id = "central_sea_west",
                    nameKo = "서부 내해 대평원",
                    climateKo = "서부 대항구 · 밀밭",
                    x = -44100f,
                    z = 0f,
                    accentHex = 0xFFE3C05D
                ),
                ContinentMarker(
                    id = "central_sea_east",
                    nameKo = "동부 내해 대평원",
                    climateKo = "동부 대항구 · 숲·호수",
                    x = 44100f,
                    z = 0f,
                    accentHex = 0xFF5FB075
                ),
                ContinentMarker(
                    id = "central_sea_nw",
                    nameKo = "북서부 고원 지대",
                    climateKo = "북서부 삼림 · 대호수",
                    x = -46200f,
                    z = -29400f,
                    accentHex = 0xFF7FA87C
                ),
                ContinentMarker(
                    id = "central_sea_ne",
                    nameKo = "북동부 삼림 지대",
                    climateKo = "북동부 고산 · 목초지",
                    x = 46200f,
                    z = -29400f,
                    accentHex = 0xFF8AB568
                ),
                ContinentMarker(
                    id = "central_sea_sw",
                    nameKo = "남서부 곡창 지대",
                    climateKo = "남서부 포도원 · 해안",
                    x = -46200f,
                    z = 29400f,
                    accentHex = 0xFFD9B262
                ),
                ContinentMarker(
                    id = "central_sea_se",
                    nameKo = "남동부 화원 지대",
                    climateKo = "남동부 라벤더 · 해안",
                    x = 46200f,
                    z = 29400f,
                    accentHex = 0xFFC58FE0
                )
            ),
            spawnX = CentralSeaSpec.SPAWN_X,
            spawnZ = CentralSeaSpec.SPAWN_Z,
            spawnDistance = CentralSeaSpec.SPAWN_DISTANCE,
            defaultWeather = WeatherType.CLEAR
        )
    }

    val fourContinentsMap: SavedWorldMap by lazy {
        val nw = FourContinentsSpec.NW
        val ne = FourContinentsSpec.NE
        val sw = FourContinentsSpec.SW
        val se = FourContinentsSpec.SE
        val nePort = FourContinentsSpec.pointRelativeToCoast(ne, 2.38f, 1800f)
        val swPort = FourContinentsSpec.pointRelativeToCoast(sw, -0.76f, 1800f)
        val sePort = FourContinentsSpec.pointRelativeToCoast(se, -2.38f, 1800f)
        SavedWorldMap(
            id = FOUR_CONTINENTS_ID,
            mapMode = WorldMapMode.FOUR_CONTINENTS,
            nameKo = "사대 대륙",
            subtitleEn = "FOUR CONTINENTS ARCHIPELAGO",
            badgeKo = "4대륙 · 사방 대양 · 고정 구역 그래픽",
            worldScaleKo = "각 대륙 = 중앙 내해 육지의 1/4 · 사방 대양",
            summaryKo = "중앙 십자 대양과 사방 외해로 둘러싸인 4개의 독립 대륙(아우렐리아·발레리아·아발론·엘도리아)으로 구성된 3:2 해양 월드입니다. 각 대륙은 중앙 내해 대륙 육지 면적의 약 4분의 1 규모이며, 고정 구역의 화창한 아노 1800 온대 그래픽과 16개 항구·내륙 도시, 8대 강, 12개 호수를 그대로 구현했습니다.",
            highlightsKo = listOf(
                "4개의 독립 대륙 · 사방 대양 및 십자 해협",
                "대륙당 중앙 내해 대륙의 1/4 정밀 면적",
                "고정 구역 100% 아노 1800 온대 그래픽",
                "16개 항구·내륙 도시 · 8대 강 · 12개 호수"
            ),
            continents = listOf(
                ContinentMarker(
                    id = "fc_nw_harbor",
                    nameKo = "아우렐리아 대항구",
                    climateKo = "수도 · 북서 대륙 해안",
                    x = FourContinentsSpec.SPAWN_X,
                    z = FourContinentsSpec.SPAWN_Z,
                    accentHex = 0xFFE5C17B,
                    isCapital = true
                ),
                ContinentMarker(
                    id = "fc_center_sea",
                    nameKo = "중앙 십자 대양",
                    climateKo = "4대륙 교차 해역 · 고래",
                    x = 0f,
                    z = 0f,
                    accentHex = 0xFF42A8C9
                ),
                ContinentMarker(
                    id = "fc_nw",
                    nameKo = "아우렐리아 북서",
                    climateKo = "북서 대륙 · 왕립 평원",
                    x = nw.cx,
                    z = nw.cz,
                    accentHex = 0xFF6BB56B
                ),
                ContinentMarker(
                    id = "fc_ne",
                    nameKo = "발레리아 북동",
                    climateKo = "북동 대륙 · 비취 삼림",
                    x = ne.cx,
                    z = ne.cz,
                    accentHex = 0xFF5FB075
                ),
                ContinentMarker(
                    id = "fc_sw",
                    nameKo = "아발론 남서",
                    climateKo = "남서 대륙 · 황금 곡창",
                    x = sw.cx,
                    z = sw.cz,
                    accentHex = 0xFFE3C05D
                ),
                ContinentMarker(
                    id = "fc_se",
                    nameKo = "엘도리아 남동",
                    climateKo = "남동 대륙 · 라벤더 화원",
                    x = se.cx,
                    z = se.cz,
                    accentHex = 0xFFC58FE0
                ),
                ContinentMarker(
                    id = "fc_ne_harbor",
                    nameKo = "발레리아 왕관항",
                    climateKo = "북동 대륙 · 내해 항구",
                    x = nePort[0],
                    z = nePort[1],
                    accentHex = 0xFF7AC97E
                ),
                ContinentMarker(
                    id = "fc_sw_harbor",
                    nameKo = "아발론 황금항",
                    climateKo = "남서 대륙 · 내해 항구",
                    x = swPort[0],
                    z = swPort[1],
                    accentHex = 0xFFD9B262
                ),
                ContinentMarker(
                    id = "fc_se_harbor",
                    nameKo = "엘도리아 백합항",
                    climateKo = "남동 대륙 · 내해 항구",
                    x = sePort[0],
                    z = sePort[1],
                    accentHex = 0xFFE8A4B4
                )
            ),
            spawnX = FourContinentsSpec.SPAWN_X,
            spawnZ = FourContinentsSpec.SPAWN_Z,
            spawnDistance = FourContinentsSpec.SPAWN_DISTANCE,
            defaultWeather = WeatherType.CLEAR
        )
    }

    val donutContinentMap: SavedWorldMap by lazy {
        SavedWorldMap(
            id = DONUT_CONTINENT_ID,
            mapMode = WorldMapMode.DONUT_CONTINENT,
            nameKo = "도넛 초대륙",
            subtitleEn = "ULTRA-LARGE DONUT RING CONTINENT",
            badgeKo = "초대형 도넛 대륙 · 안팎 바다 · 고정 그래픽",
            worldScaleKo = "초대형 환형 대륙 (180,000×180,000) · 내해 + 외해",
            summaryKo = "안쪽의 광활한 원형 내해와 바깥쪽 사방 대양 사이에 초대형 도넛 모양 대륙이 펼쳐진 1:1 환형 초대륙 월드입니다. 기존 초대륙보다 약 1.9배 넓은 초대형 육지 면적 위에 고정 구역과 동일한 화창한 아노 1800 온대 그래픽, 24개 내해·내륙·외항 도시, 12대 내·외해 강, 16개 호수를 구현했습니다.",
            highlightsKo = listOf(
                "안쪽 원형 내해 + 바깥쪽 사방 대양의 완벽한 도넛 대륙",
                "9대륙 합산 약 19배 · 초대형 육지 면적 (180,000×180,000)",
                "고정 구역 100% 아노 1800 온대 그래픽 · 4계절 · 동서 순환",
                "24개 항구·성읍 · 12대 강 · 16개 호수 · 산호초·고래 해역"
            ),
            continents = listOf(
                ContinentMarker(
                    id = "dn_south_harbor",
                    nameKo = "남부 왕립 내해항",
                    climateKo = "수도 · 남부 내해 해안",
                    x = DonutContinentSpec.SPAWN_X,
                    z = DonutContinentSpec.SPAWN_Z,
                    accentHex = 0xFFE5C17B,
                    isCapital = true
                ),
                ContinentMarker(
                    id = "dn_inner_sea",
                    nameKo = "중앙 원형 내해",
                    climateKo = "안쪽 원형 바다 · 산호초 · 고래",
                    x = 0f,
                    z = 0f,
                    accentHex = 0xFF42A8C9
                ),
                ContinentMarker(
                    id = "dn_outer_ocean",
                    nameKo = "바깥쪽 대양",
                    climateKo = "사방 외해 · 심해 · 고래 떼",
                    x = 83_500f,
                    z = -62_000f,
                    accentHex = 0xFF2B7DA8
                ),
                ContinentMarker(
                    id = "dn_north",
                    nameKo = "북부 왕관 대평원",
                    climateKo = "북부 내·외해 · 왕관 산맥",
                    x = 0f,
                    z = -52_000f,
                    accentHex = 0xFF6BB56B
                ),
                ContinentMarker(
                    id = "dn_east",
                    nameKo = "동부 비취 대평원",
                    climateKo = "동부 대하천 · 비취 성읍",
                    x = 52_000f,
                    z = 0f,
                    accentHex = 0xFF5FB075
                ),
                ContinentMarker(
                    id = "dn_west",
                    nameKo = "서부 화강 대평원",
                    climateKo = "서부 대초원 · 외해 항구",
                    x = -52_000f,
                    z = 0f,
                    accentHex = 0xFFE3C05D
                ),
                ContinentMarker(
                    id = "dn_ne",
                    nameKo = "북동 알프스 산맥",
                    climateKo = "고산 능선 · 침엽 삼림 · 호반",
                    x = 37_000f,
                    z = -37_000f,
                    accentHex = 0xFF8AB568
                ),
                ContinentMarker(
                    id = "dn_sw",
                    nameKo = "남서 호박 곡창",
                    climateKo = "황금 밀밭 · 내·외해 강변",
                    x = -37_000f,
                    z = 37_000f,
                    accentHex = 0xFFD9B262
                ),
                ContinentMarker(
                    id = "dn_se",
                    nameKo = "남동 라벤더 화원",
                    climateKo = "꽃지대 · 진주 호수 · 외항",
                    x = 37_000f,
                    z = 37_000f,
                    accentHex = 0xFFC58FE0
                )
            ),
            spawnX = DonutContinentSpec.SPAWN_X,
            spawnZ = DonutContinentSpec.SPAWN_Z,
            spawnDistance = DonutContinentSpec.SPAWN_DISTANCE,
            defaultWeather = WeatherType.CLEAR
        )
    }

    val savedMaps: List<SavedWorldMap> by lazy {
        listOf(nineContinentsMap, supercontinentMap, realEarthMap, centralSeaMap, fourContinentsMap, donutContinentMap)
    }

    fun findById(id: String): SavedWorldMap = when (id) {
        NINE_CONTINENTS_ID -> nineContinentsMap
        SUPERCONTINENT_ID -> supercontinentMap
        REAL_EARTH_ID -> realEarthMap
        CENTRAL_SEA_ID -> centralSeaMap
        FOUR_CONTINENTS_ID -> fourContinentsMap
        DONUT_CONTINENT_ID -> donutContinentMap
        else -> nineContinentsMap
    }

    private val atlasPreviewPool: java.util.concurrent.ExecutorService by lazy {
        val workers = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 2)
        java.util.concurrent.Executors.newFixedThreadPool(workers) { r ->
            Thread({
                try {
                    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
                } catch (_: Throwable) {
                }
                r.run()
            }, "AtlasPreviewWorker").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY
            }
        }
    }

    fun getCachedAtlasBitmapOrNull(mode: WorldMapMode): Bitmap? {
        val bmp = cachedAtlasBitmaps[mode.ordinal]
        return if (bmp != null && !bmp.isRecycled) bmp else null
    }

    fun getOrBuildAtlasBitmap(mode: WorldMapMode = WorldGeography.currentMapMode): Bitmap {
        val idx = mode.ordinal
        cachedAtlasBitmaps[idx]?.let { if (!it.isRecycled) return it }
        synchronized(this) {
            cachedAtlasBitmaps[idx]?.let { if (!it.isRecycled) return it }
            val prevMode = WorldGeography.currentMapMode
            val switched = prevMode != mode
            val atlas = WorldGeography.runInMapMode(mode) {
                WorldGeography.warmUpCaches(atlasPreviewPool)
                WorldMapPreviewRenderer.generateHdPreviewBitmap(atlasPreviewPool)
            }
            cachedAtlasBitmaps[idx] = atlas
            // Only restore prevMode while idle on MapSelectionScreen — never flip mode out from under a launched 3D world!
            if (switched && !AnnoGlRenderer.isForegroundWorldActive()) {
                WorldGeography.setMapMode(prevMode)
            }
            return atlas
        }
    }
}
