package com.example.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.anno3d.AnnoGlRenderer
import com.example.anno3d.ContinentMarker
import com.example.anno3d.MapLaunchRequest
import com.example.anno3d.SavedMapCatalog
import com.example.anno3d.SavedWorldMap
import com.example.anno3d.WeatherType
import com.example.anno3d.WorldGeography
import com.example.ui.theme.EmeraldProsperity
import com.example.ui.theme.ImperialLatinFamily
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ParchmentGold
import com.example.ui.theme.ParchmentGoldBright
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.RoyalSansFamily
import com.example.ui.theme.RoyalSerifFamily
import com.example.ui.theme.SlateAbyss
import com.example.ui.theme.SlateSecondaryText
import com.example.ui.theme.SlateSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.hypot

@Composable
fun MapSelectionScreen(
    initialSelectedMapId: String = SavedMapCatalog.NINE_CONTINENTS_ID,
    onBackToCover: () -> Unit,
    onLaunchMap: (MapLaunchRequest) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToCover)

    val savedMaps = remember { SavedMapCatalog.savedMaps }
    var selectedMap by remember(initialSelectedMapId) {
        mutableStateOf(SavedMapCatalog.findById(initialSelectedMapId))
    }
    var spotlightContinent by remember(selectedMap.id) {
        mutableStateOf(selectedMap.continents.first())
    }
    var selectedWeather by remember(selectedMap.id) {
        mutableStateOf(selectedMap.defaultWeather)
    }
    var atlasBitmap by remember(selectedMap.mapMode) {
        mutableStateOf(SavedMapCatalog.getCachedAtlasBitmapOrNull(selectedMap.mapMode))
    }
    val appContext = LocalContext.current.applicationContext

    LaunchedEffect(selectedMap.mapMode) {
        val targetMode = selectedMap.mapMode
        // Immediately cancel any stale map prewarm before building the lightweight 2D atlas preview.
        AnnoGlRenderer.syncPrewarmForMapMode(targetMode)
        if (atlasBitmap == null) {
            atlasBitmap = withContext(Dispatchers.Default) {
                SavedMapCatalog.getOrBuildAtlasBitmap(targetMode)
            }
        }
        // Debounce heavy 3D world prewarming briefly so rapid map browsing stays 60fps while giving an early head-start.
        delay(250L)
        AnnoGlRenderer.prewarmForMapMode(appContext, targetMode)
    }

    val atlasImage = remember(atlasBitmap) { atlasBitmap?.asImageBitmap() }

    val backdropGradient = remember {
        Brush.verticalGradient(
            0.0f to ObsidianDeep.copy(alpha = 0.92f),
            0.5f to SlateAbyss.copy(alpha = 0.86f),
            1.0f to ObsidianDeep.copy(alpha = 0.96f)
        )
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_game_cover_art_1798286468232)
    } else {
        null
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianDeep)
            .testTag("map_selection_root")
    ) {
        val isCompactHeight = maxHeight < 460.dp

        // Subtle atmospheric backdrop echoing the cover art (reuses 1280x720 Coil cache entry)
        val mapBgContext = LocalContext.current
        val mapBgRequest = remember(mapBgContext) {
            ImageRequest.Builder(mapBgContext)
                .data(R.drawable.img_game_cover_art_1798286468232)
                .size(1280, 720)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
        AsyncImage(
            model = mapBgRequest,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            alpha = 0.20f,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backdropGradient)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(
                    horizontal = if (isCompactHeight) 16.dp else 24.dp,
                    vertical = if (isCompactHeight) 10.dp else 16.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 14.dp)
        ) {
            MapSelectionHeader(
                savedCount = savedMaps.size,
                isCompactHeight = isCompactHeight,
                onBackToCover = onBackToCover
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 12.dp else 18.dp)
            ) {
                // Left Pane: Saved Maps List + 9 Continents Roster
                SavedMapListPane(
                    savedMaps = savedMaps,
                    selectedMap = selectedMap,
                    spotlightContinent = spotlightContinent,
                    isCompactHeight = isCompactHeight,
                    onSelectMap = { map ->
                        selectedMap = map
                        spotlightContinent = map.continents.first()
                        selectedWeather = map.defaultWeather
                    },
                    onSelectContinent = { continent ->
                        spotlightContinent = continent
                    },
                    modifier = Modifier
                        .weight(0.43f)
                        .fillMaxHeight()
                )

                // Right Pane: Live Topographical Atlas Preview, Map Details, Weather & Launch CTA
                SavedMapDetailPane(
                    selectedMap = selectedMap,
                    spotlightContinent = spotlightContinent,
                    selectedWeather = selectedWeather,
                    atlasImage = atlasImage,
                    isCompactHeight = isCompactHeight,
                    onSelectContinent = { spotlightContinent = it },
                    onSelectWeather = { selectedWeather = it },
                    onLaunch = {
                        onLaunchMap(
                            MapLaunchRequest(
                                savedMap = selectedMap,
                                weather = selectedWeather
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(0.57f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun MapSelectionHeader(
    savedCount: Int,
    isCompactHeight: Boolean,
    onBackToCover: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                onClick = onBackToCover,
                shape = RoundedCornerShape(12.dp),
                color = SlateSurface.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, ParchmentGold.copy(alpha = 0.40f)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("map_select_back_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_return_to_cover),
                        tint = ParchmentGoldBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.map_select_back_cover),
                        fontFamily = RoyalSansFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = IvoryText
                    )
                }
            }

            Column {
                Text(
                    text = stringResource(R.string.map_select_eyebrow_latin),
                    fontFamily = ImperialLatinFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (isCompactHeight) 9.sp else 10.sp,
                    letterSpacing = 2.8.sp,
                    color = ParchmentGold
                )
                Text(
                    text = stringResource(R.string.map_select_title),
                    fontFamily = RoyalSerifFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isCompactHeight) 20.sp else 24.sp,
                    color = IvoryText
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = SlateSurface.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, ParchmentGold.copy(alpha = 0.34f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Map,
                    contentDescription = null,
                    tint = ParchmentGoldBright,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = stringResource(R.string.map_select_count_format, savedCount),
                    fontFamily = RoyalSansFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = ParchmentText
                )
            }
        }
    }
}

@Composable
private fun SavedMapListPane(
    savedMaps: List<SavedWorldMap>,
    selectedMap: SavedWorldMap,
    spotlightContinent: ContinentMarker,
    isCompactHeight: Boolean,
    onSelectMap: (SavedWorldMap) -> Unit,
    onSelectContinent: (ContinentMarker) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = SlateAbyss.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, ParchmentGold.copy(alpha = 0.28f)),
        shadowElevation = 6.dp
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(if (isCompactHeight) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 12.dp)
        ) {
            item(key = "saved_maps_header") {
                Text(
                    text = stringResource(R.string.map_select_list_header),
                    fontFamily = RoyalSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = ParchmentGold,
                    letterSpacing = 0.8.sp
                )
            }

            items(savedMaps, key = { it.id }) { map ->
                val isSelected = map.id == selectedMap.id
                SavedMapCard(
                    map = map,
                    isSelected = isSelected,
                    isCompactHeight = isCompactHeight,
                    onClick = { onSelectMap(map) }
                )
            }

            item(key = "continents_header") {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isRealEarth = selectedMap.mapMode == com.example.anno3d.WorldMapMode.REAL_EARTH
                    val isSuper = selectedMap.mapMode == com.example.anno3d.WorldMapMode.SUPERCONTINENT
                    val isCentralSea = selectedMap.mapMode == com.example.anno3d.WorldMapMode.CENTRAL_SEA
                    val isFourContinents = selectedMap.mapMode == com.example.anno3d.WorldMapMode.FOUR_CONTINENTS
                    val isDonutContinent = selectedMap.mapMode == com.example.anno3d.WorldMapMode.DONUT_CONTINENT
                    Text(
                        text = stringResource(
                            when {
                                isRealEarth -> R.string.map_select_earth_regions_header
                                isSuper -> R.string.map_select_regions_header
                                isCentralSea -> R.string.map_select_central_sea_regions_header
                                isFourContinents -> R.string.map_select_four_continents_regions_header
                                isDonutContinent -> R.string.map_select_donut_continent_regions_header
                                else -> R.string.map_select_continents_header
                            }
                        ),
                        fontFamily = RoyalSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = ParchmentGold
                    )
                    Text(
                        text = when {
                            isRealEarth -> "실제 지구 · 1/1,000"
                            isSuper -> "단일 초대륙 · ${selectedMap.continents.size}권역"
                            isCentralSea -> "중앙 원형 내해 · 3:2"
                            isFourContinents -> "4개 대륙 · 사방 대양 · 3:2"
                            isDonutContinent -> "초대형 도넛 · 안팎 바다 · 1:1"
                            else -> "${selectedMap.continents.size}대륙 고정"
                        },
                        fontFamily = RoyalSansFamily,
                        fontSize = 11.sp,
                        color = SlateSecondaryText
                    )
                }
            }

            item(key = "continents_grid") {
                val rows = remember(selectedMap.continents) { selectedMap.continents.chunked(3) }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { continent ->
                                val highlighted = continent.id == spotlightContinent.id
                                ContinentChip(
                                    continent = continent,
                                    highlighted = highlighted,
                                    onClick = { onSelectContinent(continent) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedMapCard(
    map: SavedWorldMap,
    isSelected: Boolean,
    isCompactHeight: Boolean,
    onClick: () -> Unit
) {
    val selectedBrush = remember {
        Brush.horizontalGradient(
            listOf(
                ParchmentGold.copy(alpha = 0.14f),
                Color.Transparent
            )
        )
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) SlateSurface.copy(alpha = 0.96f) else ObsidianDeep.copy(alpha = 0.65f),
        border = BorderStroke(
            width = if (isSelected) 1.6.dp else 1.dp,
            color = if (isSelected) ParchmentGoldBright else ParchmentGold.copy(alpha = 0.24f)
        ),
        shadowElevation = if (isSelected) 4.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .testTag("saved_map_card_${map.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isSelected) Modifier.background(selectedBrush) else Modifier)
                .padding(if (isCompactHeight) 11.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ParchmentGold.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, ParchmentGold.copy(alpha = 0.48f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = ParchmentGoldBright,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = map.nameKo,
                            fontFamily = RoyalSerifFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isCompactHeight) 16.sp else 18.sp,
                            color = IvoryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = map.worldScaleKo,
                            fontFamily = RoyalSansFamily,
                            fontSize = 11.sp,
                            color = ParchmentText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isSelected) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = EmeraldProsperity.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, EmeraldProsperity.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldProsperity,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = stringResource(R.string.map_select_selected_badge),
                                fontFamily = RoyalSansFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = IvoryText
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                map.highlightsKo.forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ObsidianDeep.copy(alpha = 0.65f),
                        border = BorderStroke(0.8.dp, ParchmentGold.copy(alpha = 0.26f))
                    ) {
                        Text(
                            text = tag,
                            fontFamily = RoyalSansFamily,
                            fontSize = 10.sp,
                            color = ParchmentText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinentChip(
    continent: ContinentMarker,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) {
            ParchmentGold.copy(alpha = 0.20f)
        } else {
            ObsidianDeep.copy(alpha = 0.58f)
        },
        border = BorderStroke(
            width = if (highlighted) 1.2.dp else 0.8.dp,
            color = if (highlighted) ParchmentGoldBright else ParchmentGold.copy(alpha = 0.22f)
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("continent_chip_${continent.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(continent.accentHex))
                )
                Text(
                    text = continent.nameKo,
                    fontFamily = RoyalSansFamily,
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.sp,
                    color = if (highlighted) IvoryText else ParchmentText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = continent.climateKo,
                fontFamily = RoyalSansFamily,
                fontSize = 9.sp,
                color = SlateSecondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SavedMapDetailPane(
    selectedMap: SavedWorldMap,
    spotlightContinent: ContinentMarker,
    selectedWeather: WeatherType,
    atlasImage: androidx.compose.ui.graphics.ImageBitmap?,
    isCompactHeight: Boolean,
    onSelectContinent: (ContinentMarker) -> Unit,
    onSelectWeather: (WeatherType) -> Unit,
    onLaunch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = SlateAbyss.copy(alpha = 0.84f),
        border = BorderStroke(1.dp, ParchmentGold.copy(alpha = 0.30f)),
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isCompactHeight) 11.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 12.dp)
        ) {
            // Interactive Topographical World Atlas Preview (preserves exact world aspect ratio, e.g. 2:1 for Real Earth)
            val previewWorldW = WorldGeography.worldWidthFor(selectedMap.mapMode)
            val previewWorldD = WorldGeography.worldDepthFor(selectedMap.mapMode)
            val worldAspect = (previewWorldW / previewWorldD).coerceAtLeast(0.5f)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0E2334))
                    .testTag("map_select_atlas_preview"),
                contentAlignment = Alignment.Center
            ) {
                val containerAspect = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else worldAspect
                val preserveExactAspect =
                    selectedMap.mapMode == com.example.anno3d.WorldMapMode.REAL_EARTH ||
                        selectedMap.mapMode == com.example.anno3d.WorldMapMode.CENTRAL_SEA ||
                        selectedMap.mapMode == com.example.anno3d.WorldMapMode.FOUR_CONTINENTS ||
                        selectedMap.mapMode == com.example.anno3d.WorldMapMode.DONUT_CONTINENT
                val mapModifier = if (preserveExactAspect) {
                    if (containerAspect > worldAspect) {
                        Modifier.fillMaxHeight().width(maxHeight * worldAspect)
                    } else {
                        Modifier.fillMaxWidth().height(maxWidth / worldAspect)
                    }
                } else {
                    Modifier.fillMaxSize()
                }
                Box(
                    modifier = mapModifier.pointerInput(selectedMap.id, selectedMap.continents) {
                        detectTapGestures { tapOffset ->
                            val normX = (tapOffset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val normZ = (tapOffset.y / size.height.toFloat()).coerceIn(0f, 1f)
                            val wx = (normX - 0.5f) * previewWorldW
                            val wz = (normZ - 0.5f) * previewWorldD
                            val nearest = selectedMap.continents.minByOrNull { c ->
                                hypot((c.x - wx).toDouble(), (c.z - wz).toDouble())
                            }
                            if (nearest != null) {
                                onSelectContinent(nearest)
                            }
                        }
                    }
                ) {
                    if (atlasImage != null) {
                        Image(
                            bitmap = atlasImage,
                            contentDescription = selectedMap.nameKo,
                            contentScale = ContentScale.FillBounds,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.map_select_atlas_loading, selectedMap.nameKo),
                                fontFamily = RoyalSansFamily,
                                fontSize = 12.sp,
                                color = ParchmentText
                            )
                        }
                    }

                    // Plot all continent/region markers with draw-phase-only pulsing spotlight beacon (zero recompositions/sec)
                    AtlasContinentMarkersOverlay(
                        continents = selectedMap.continents,
                        spotlightContinentId = spotlightContinent.id,
                        previewWorldW = previewWorldW,
                        previewWorldD = previewWorldD
                    )
                }

                // Subtle maritime graticule, compass rose & double-bezel cartographic frame (cached, zero allocations)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val outerCorner = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                            val innerInset = 4.dp.toPx()
                            val innerCorner = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                            val outerStroke = Stroke(width = 1.6.dp.toPx())
                            val innerStroke = Stroke(width = 0.75.dp.toPx())
                            val outerGold = ParchmentGold.copy(alpha = 0.62f)
                            val innerGold = ParchmentGold.copy(alpha = 0.24f)
                            val gridColor = ParchmentGoldBright.copy(alpha = 0.08f)
                            val gridStrokeWidth = 0.75.dp.toPx()

                            // Compass rose geometry anchored at bottom-left
                            val cRadius = 17.dp.toPx()
                            val cx = 28.dp.toPx()
                            val cy = size.height - 28.dp.toPx()
                            val compassBg = ObsidianDeep.copy(alpha = 0.64f)
                            val compassRing = ParchmentGold.copy(alpha = 0.52f)
                            val compassNorth = ParchmentGoldBright
                            val compassMinor = ParchmentText.copy(alpha = 0.55f)
                            val northNeedle = Path().apply {
                                moveTo(cx, cy - cRadius * 0.78f)
                                lineTo(cx + cRadius * 0.20f, cy)
                                lineTo(cx, cy - cRadius * 0.14f)
                                lineTo(cx - cRadius * 0.20f, cy)
                                close()
                            }
                            val southNeedle = Path().apply {
                                moveTo(cx, cy + cRadius * 0.78f)
                                lineTo(cx + cRadius * 0.18f, cy)
                                lineTo(cx, cy + cRadius * 0.14f)
                                lineTo(cx - cRadius * 0.18f, cy)
                                close()
                            }
                            val eastWestNeedle = Path().apply {
                                moveTo(cx - cRadius * 0.68f, cy)
                                lineTo(cx, cy - cRadius * 0.14f)
                                lineTo(cx + cRadius * 0.68f, cy)
                                lineTo(cx, cy + cRadius * 0.14f)
                                close()
                            }
                            val innerSize = Size(
                                (size.width - innerInset * 2f).coerceAtLeast(0f),
                                (size.height - innerInset * 2f).coerceAtLeast(0f)
                            )

                            onDrawBehind {
                                // Subtle latitude & longitude graticule lines
                                for (i in 1..3) {
                                    val y = size.height * (i / 4f)
                                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = gridStrokeWidth)
                                }
                                for (i in 1..5) {
                                    val x = size.width * (i / 6f)
                                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = gridStrokeWidth)
                                }

                                // Double-bezel imperial cartographic frame
                                drawRoundRect(
                                    color = innerGold,
                                    topLeft = Offset(innerInset, innerInset),
                                    size = innerSize,
                                    cornerRadius = innerCorner,
                                    style = innerStroke
                                )
                                drawRoundRect(
                                    color = outerGold,
                                    cornerRadius = outerCorner,
                                    style = outerStroke
                                )

                                // Compact vector nautical compass rose (bottom-left)
                                drawCircle(color = compassBg, radius = cRadius, center = Offset(cx, cy))
                                drawCircle(color = compassRing, radius = cRadius, center = Offset(cx, cy), style = innerStroke)
                                drawCircle(color = innerGold, radius = cRadius * 0.68f, center = Offset(cx, cy), style = innerStroke)
                                drawPath(eastWestNeedle, color = compassMinor)
                                drawPath(southNeedle, color = compassMinor)
                                drawPath(northNeedle, color = compassNorth)
                                drawCircle(color = IvoryText, radius = 1.8.dp.toPx(), center = Offset(cx, cy))
                            }
                        }
                )

                // Top-left active spotlight continent label
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianDeep.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, ParchmentGold.copy(alpha = 0.42f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(spotlightContinent.accentHex))
                        )
                        Text(
                            text = "${spotlightContinent.nameKo} · ${spotlightContinent.climateKo}",
                            fontFamily = RoyalSansFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = IvoryText
                        )
                    }
                }

                // Bottom-right saved map title cartouche
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianDeep.copy(alpha = 0.84f),
                    border = BorderStroke(1.dp, ParchmentGold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "${selectedMap.nameKo} · ${stringResource(R.string.map_select_atlas_hint)}",
                        fontFamily = RoyalSansFamily,
                        fontSize = 10.sp,
                        color = ParchmentText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Scrollable lower controls for compact heights
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 10.dp)
            ) {
                Text(
                    text = selectedMap.summaryKo,
                    fontFamily = RoyalSansFamily,
                    fontSize = if (isCompactHeight) 11.sp else 12.sp,
                    lineHeight = if (isCompactHeight) 16.sp else 18.sp,
                    color = ParchmentText,
                    maxLines = if (isCompactHeight) 2 else 3,
                    overflow = TextOverflow.Ellipsis
                )

                // Starting Weather Selector + Launch Button row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.map_select_weather_label),
                            fontFamily = RoyalSansFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = SlateSecondaryText
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(WeatherType.entries, key = { it.name }) { weather ->
                                val active = weather == selectedWeather
                                Surface(
                                    onClick = { onSelectWeather(weather) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) {
                                        ParchmentGold.copy(alpha = 0.24f)
                                    } else {
                                        ObsidianDeep.copy(alpha = 0.65f)
                                    },
                                    border = BorderStroke(
                                        width = if (active) 1.2.dp else 0.8.dp,
                                        color = if (active) ParchmentGoldBright else ParchmentGold.copy(alpha = 0.24f)
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("map_select_weather_${weather.name}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = weatherIconForSelection(weather),
                                            contentDescription = weather.labelKo,
                                            tint = if (active) ParchmentGoldBright else ParchmentText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = weather.labelKo,
                                            fontFamily = RoyalSansFamily,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 12.sp,
                                            color = if (active) IvoryText else ParchmentText
                                        )
                                    }
                                }
                            }
                        }
                    }

                    LaunchMapButton(
                        label = stringResource(R.string.map_select_launch_button_format, selectedMap.nameKo),
                        onClick = onLaunch
                    )
                }
            }
        }
    }
}

@Composable
private fun AtlasContinentMarkersOverlay(
    continents: List<ContinentMarker>,
    spotlightContinentId: String,
    previewWorldW: Float,
    previewWorldD: Float
) {
    val infinite = rememberInfiniteTransition(label = "atlas_beacon_anim")
    val beaconPulseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beacon_pulse"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        // Read animated state ONLY in DrawScope -> zero recompositions per frame!
        val pulse = beaconPulseState.value
        val pulseStroke = Stroke(width = 2.dp.toPx())
        val thinRingStroke = Stroke(width = 1.2.dp.toPx())
        val baseRadius = 8.dp.toPx()
        val pulseSpan = 15.dp.toPx()
        val spotlightRingR = 7.4.dp.toPx()
        val spotlightDotR = 5.2.dp.toPx()
        val capitalOuterR = 6.2.dp.toPx()
        val normalBgR = 5.2.dp.toPx()
        val normalDotR = 3.4.dp.toPx()
        val shadowOffset = Offset(1.dp.toPx(), 1.6.dp.toPx())
        val pinShadowColor = Color.Black.copy(alpha = 0.55f)
        val pinBgColor = ObsidianDeep.copy(alpha = 0.90f)

        continents.forEach { continent ->
            val px = ((continent.x / previewWorldW) + 0.5f)
                .coerceIn(0.05f, 0.95f) * size.width
            val py = ((continent.z / previewWorldD) + 0.5f)
                .coerceIn(0.06f, 0.94f) * size.height
            val center = Offset(px, py)
            val pinColor = Color(continent.accentHex)

            if (continent.id == spotlightContinentId) {
                drawCircle(
                    color = ParchmentGoldBright.copy(alpha = (1f - pulse) * 0.72f),
                    radius = baseRadius + pulseSpan * pulse,
                    center = center,
                    style = pulseStroke
                )
                drawCircle(
                    color = pinShadowColor,
                    radius = spotlightRingR + 1.4.dp.toPx(),
                    center = center + shadowOffset
                )
                drawCircle(
                    color = pinBgColor,
                    radius = spotlightRingR,
                    center = center
                )
                drawCircle(
                    color = Color.White,
                    radius = spotlightRingR,
                    center = center,
                    style = pulseStroke
                )
                drawCircle(
                    color = pinColor,
                    radius = spotlightDotR,
                    center = center
                )
            } else {
                drawCircle(
                    color = pinShadowColor,
                    radius = (if (continent.isCapital) capitalOuterR else normalBgR) + 0.8.dp.toPx(),
                    center = center + shadowOffset
                )
                drawCircle(
                    color = pinBgColor,
                    radius = if (continent.isCapital) capitalOuterR else normalBgR,
                    center = center
                )
                if (continent.isCapital) {
                    drawCircle(
                        color = ParchmentGoldBright.copy(alpha = 0.85f),
                        radius = capitalOuterR,
                        center = center,
                        style = thinRingStroke
                    )
                }
                drawCircle(
                    color = pinColor,
                    radius = if (continent.isCapital) 4.0.dp.toPx() else normalDotR,
                    center = center
                )
            }
        }
    }
}

@Composable
private fun LaunchMapButton(
    label: String,
    onClick: () -> Unit
) {
    val shape = remember { RoundedCornerShape(14.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    val buttonBg = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xFFD6A84E),
                Color(0xFFF0CB7B),
                Color(0xFFC9953B)
            )
        )
    }
    val infinite = rememberInfiniteTransition(label = "launch_cta_anim")
    val sheenState = infinite.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "launch_sheen"
    )

    Box(
        modifier = Modifier
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(buttonBg)
            .drawWithCache {
                val sheenWidth = 120.dp.toPx()
                val sheenBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(sheenWidth, size.height)
                )
                val borderCorner = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                val borderStroke = Stroke(width = 1.2.dp.toPx())
                val borderColor = Color(0xFFFFF2CF).copy(alpha = 0.65f)
                onDrawWithContent {
                    drawContent()
                    // Read sheenState ONLY during draw phase -> zero recompositions & zero Brush allocations!
                    val sheenX = size.width * sheenState.value - sheenWidth * 0.5f
                    translate(left = sheenX) {
                        drawRect(
                            brush = sheenBrush,
                            topLeft = Offset.Zero,
                            size = Size(sheenWidth, size.height)
                        )
                    }
                    drawRoundRect(
                        color = borderColor,
                        cornerRadius = borderCorner,
                        style = borderStroke
                    )
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = IvoryText),
                onClick = onClick
            )
            .testTag("map_select_launch_button"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = ObsidianDeep,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                fontFamily = RoyalSerifFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = ObsidianDeep
            )
        }
    }
}

private fun weatherIconForSelection(type: WeatherType): ImageVector = when (type) {
    WeatherType.CLEAR -> Icons.Rounded.WbSunny
    WeatherType.FOG -> Icons.Rounded.Cloud
    WeatherType.RAIN -> Icons.Rounded.WaterDrop
    WeatherType.STORM -> Icons.Rounded.Thunderstorm
    WeatherType.SNOW -> Icons.Rounded.AcUnit
}
