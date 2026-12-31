package com.example

import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.example.anno3d.AnnoGlRenderer
import com.example.anno3d.AnnoGlView
import com.example.anno3d.MapLaunchRequest
import com.example.anno3d.SavedMapCatalog
import com.example.anno3d.WeatherType
import com.example.anno3d.WorldGeography
import com.example.ui.CoverEntryMode
import com.example.ui.GameCoverScreen
import com.example.ui.MapSelectionScreen
import com.example.ui.theme.WeightOfTheCrownTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Immediately begin prewarming village geometry, PBR textures & default world in background during cover screen
        AnnoGlRenderer.prewarm(applicationContext)
        setContent {
            WeightOfTheCrownTheme {
                WeightOfTheCrownApp()
            }
        }
    }
}

private enum class AppScreen {
    COVER,
    MAP_SELECT,
    WORLD
}

@Composable
private fun WeightOfTheCrownApp() {
    var currentScreen by rememberSaveable { mutableStateOf(AppScreen.COVER) }
    var selectedMapId by rememberSaveable { mutableStateOf(SavedMapCatalog.NINE_CONTINENTS_ID) }
    var selectedWeatherName by rememberSaveable { mutableStateOf(WeatherType.CLEAR.name) }
    var openAtlasOnEntry by rememberSaveable { mutableStateOf(false) }
    var customTargetEntry by rememberSaveable { mutableStateOf(false) }

    val activeLaunch = remember(selectedMapId, selectedWeatherName, openAtlasOnEntry, customTargetEntry) {
        val savedMap = SavedMapCatalog.findById(selectedMapId)
        val weather = WeatherType.entries.firstOrNull { it.name == selectedWeatherName } ?: savedMap.defaultWeather
        MapLaunchRequest(
            savedMap = savedMap,
            weather = weather,
            customTarget = if (customTargetEntry) Triple(255f, -155f, 340f) else null,
            openAtlasImmediately = openAtlasOnEntry
        )
    }

    val appContext = LocalContext.current.applicationContext
    Crossfade(
        targetState = currentScreen,
        animationSpec = tween(durationMillis = 180),
        label = "app_screen_transition"
    ) { screen ->
        when (screen) {
            AppScreen.COVER -> {
                GameCoverScreen(
                    onEnterWorld = { mode ->
                        when (mode) {
                            CoverEntryMode.ROYAL_VILLAGE -> {
                                currentScreen = AppScreen.MAP_SELECT
                            }
                            CoverEntryMode.FORTRESS_WALL -> {
                                selectedMapId = SavedMapCatalog.NINE_CONTINENTS_ID
                                selectedWeatherName = WeatherType.CLEAR.name
                                customTargetEntry = true
                                openAtlasOnEntry = false
                                AnnoGlRenderer.promotePrewarmToForeground(appContext, com.example.anno3d.WorldMapMode.NINE_CONTINENTS)
                                currentScreen = AppScreen.WORLD
                            }
                            CoverEntryMode.WORLD_ATLAS -> {
                                selectedMapId = SavedMapCatalog.NINE_CONTINENTS_ID
                                selectedWeatherName = WeatherType.CLEAR.name
                                customTargetEntry = false
                                openAtlasOnEntry = true
                                AnnoGlRenderer.promotePrewarmToForeground(appContext, com.example.anno3d.WorldMapMode.NINE_CONTINENTS)
                                currentScreen = AppScreen.WORLD
                            }
                        }
                    }
                )
            }

            AppScreen.MAP_SELECT -> {
                MapSelectionScreen(
                    initialSelectedMapId = selectedMapId,
                    onBackToCover = { currentScreen = AppScreen.COVER },
                    onLaunchMap = { request ->
                        selectedMapId = request.savedMap.id
                        selectedWeatherName = request.weather.name
                        customTargetEntry = request.customTarget != null
                        openAtlasOnEntry = request.openAtlasImmediately
                        AnnoGlRenderer.promotePrewarmToForeground(appContext, request.savedMap.mapMode)
                        currentScreen = AppScreen.WORLD
                    }
                )
            }

            AppScreen.WORLD -> {
                AnnoDioramaScreen(
                    launchRequest = activeLaunch,
                    onReturnToMapSelect = { currentScreen = AppScreen.MAP_SELECT },
                    onReturnToCover = { currentScreen = AppScreen.COVER }
                )
            }
        }
    }
}

@Composable
private fun AnnoDioramaScreen(
    launchRequest: MapLaunchRequest,
    onReturnToMapSelect: () -> Unit = {},
    onReturnToCover: () -> Unit = {}
) {
    var glViewRef by remember(launchRequest.savedMap.id) { mutableStateOf<AnnoGlView?>(null) }

    val exitToMapSelect = {
        glViewRef?.renderer?.shutdownForScreenExit()
        glViewRef?.onPause()
        onReturnToMapSelect()
    }
    val exitToCover = {
        glViewRef?.renderer?.shutdownForScreenExit()
        glViewRef?.onPause()
        onReturnToCover()
    }

    BackHandler(onBack = exitToMapSelect)

    // Synchronize the active map mode & promote any background prewarm to full foreground speed BEFORE AnnoGlView mounts
    val worldAppContext = LocalContext.current.applicationContext
    remember(launchRequest.savedMap.mapMode) {
        AnnoGlRenderer.promotePrewarmToForeground(worldAppContext, launchRequest.savedMap.mapMode)
        true
    }

    var atlasExpanded by remember(launchRequest) { mutableStateOf(launchRequest.openAtlasImmediately) }
    var appliedEntryCamera by remember(launchRequest) { mutableStateOf(false) }
    var weatherExpanded by remember { mutableStateOf(false) }
    var currentWeather by remember(launchRequest) { mutableStateOf(launchRequest.weather) }
    var autoWeather by remember { mutableStateOf(false) }
    var atlasBitmap by remember(launchRequest.savedMap.id) { mutableStateOf<Bitmap?>(null) }
    var camTargetX by remember(launchRequest) { mutableFloatStateOf(launchRequest.savedMap.spawnX) }
    var camTargetZ by remember(launchRequest) { mutableFloatStateOf(launchRequest.savedMap.spawnZ) }
    val isCentralSeaLaunch = launchRequest.savedMap.mapMode == com.example.anno3d.WorldMapMode.CENTRAL_SEA
    var regionTitle by remember(launchRequest.savedMap.id) {
        mutableStateOf(if (isCentralSeaLaunch) "남부 왕립 대항구" else "아노 1800 왕관 마을")
    }
    var biomeSubtitle by remember(launchRequest.savedMap.id) {
        mutableStateOf(if (isCentralSeaLaunch) "중앙 내해 대륙 · 남부 해안 온대 평원" else "아우렐리아 중앙 온대 평원")
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, glViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val latestAtlasExpanded by rememberUpdatedState(atlasExpanded)
    val atlasImageBitmap = remember(atlasBitmap) { atlasBitmap?.asImageBitmap() }

    // Poll lightweight camera coordinates & world atlas bitmap at ~5Hz, keeping geography queries off the main thread
    LaunchedEffect(glViewRef, launchRequest) {
        delay(350L)
        var lastX = Float.NaN
        var lastZ = Float.NaN
        var lastDist = Float.NaN
        var lastAtlasOpen = false
        while (true) {
            val r = glViewRef?.renderer
            if (r != null) {
                if (!appliedEntryCamera) {
                    appliedEntryCamera = true
                    launchRequest.customTarget?.let { (tx, tz, dist) ->
                        r.flyTo(tx, tz, dist)
                    }
                    r.setWeather(launchRequest.weather)
                }
                if (atlasBitmap == null) {
                    r.worldExpansion.worldAtlasBitmap?.let { atlasBitmap = it }
                }
                val nx = r.currentTargetX
                val nz = r.currentTargetZ
                val nd = r.currentDistance
                val atlasOpen = latestAtlasExpanded
                val moved =
                    lastX.isNaN() ||
                    kotlin.math.abs(nx - lastX) > 2.5f ||
                    kotlin.math.abs(nz - lastZ) > 2.5f ||
                    kotlin.math.abs(nd - lastDist) > 2.5f
                if (moved || (atlasOpen && !lastAtlasOpen)) {
                    lastX = nx
                    lastZ = nz
                    lastDist = nd
                    if (atlasOpen) {
                        camTargetX = nx
                        camTargetZ = nz
                    }
                    if (moved) {
                        val (reg, bio) = withContext(Dispatchers.Default) {
                            WorldGeography.describeLocation(nx, nz, nd)
                        }
                        if (reg != regionTitle) regionTitle = reg
                        if (bio != biomeSubtitle) biomeSubtitle = bio
                    }
                }
                lastAtlasOpen = atlasOpen
                val rw = r.currentWeatherType
                if (rw != currentWeather) currentWeather = rw
                val ra = r.isAutoWeatherEnabled
                if (ra != autoWeather) autoWeather = ra
            }
            delay(200L)
        }
    }

    val panelBg = ComposeColor(0xC91D1A15)
    val panelBorder = ComposeColor(0x55E6D4B0)
    val textPrimary = ComposeColor(0xFFF7EFE0)
    val textSecondary = ComposeColor(0xFFD3C3A3)
    val buttonColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = ComposeColor(0x45E6D8BE),
        contentColor = textPrimary
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("anno_diorama_root")
    ) {
        key(launchRequest.savedMap.id) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("native_opengl_view"),
                factory = { context ->
                    WorldGeography.setMapMode(launchRequest.savedMap.mapMode)
                    AnnoGlRenderer.syncPrewarmForMapMode(launchRequest.savedMap.mapMode)
                    AnnoGlView(context).also { glViewRef = it }
                },
                onRelease = { view ->
                    view.renderer.shutdownForScreenExit()
                    view.onPause()
                }
            )
        }

        // Top-left compact live Region & Biome indicator pill
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 16.dp, top = 12.dp, end = 80.dp)
                .testTag("region_status_badge"),
            shape = RoundedCornerShape(14.dp),
            color = panelBg,
            border = BorderStroke(1.dp, panelBorder),
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Terrain,
                    contentDescription = null,
                    tint = ComposeColor(0xFFE5C17B),
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "${launchRequest.savedMap.nameKo} · $regionTitle",
                        color = textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = biomeSubtitle,
                        color = textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Top-right World Atlas toggle button & collapsible interactive Multi-Continent Map
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 12.dp, end = 16.dp),
            horizontalAlignment = Alignment.End
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = panelBg,
                    border = BorderStroke(1.dp, panelBorder),
                    shadowElevation = 6.dp
                ) {
                    FilledTonalIconButton(
                        onClick = exitToCover,
                        colors = buttonColors,
                        modifier = Modifier
                            .padding(3.dp)
                            .testTag("return_to_cover_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = stringResource(R.string.action_return_to_cover)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = panelBg,
                    border = BorderStroke(1.dp, panelBorder),
                    shadowElevation = 6.dp
                ) {
                    FilledTonalIconButton(
                        onClick = exitToMapSelect,
                        colors = buttonColors,
                        modifier = Modifier
                            .padding(3.dp)
                            .testTag("return_to_map_select_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Map,
                            contentDescription = stringResource(R.string.action_open_map_select)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = panelBg,
                    border = BorderStroke(1.dp, panelBorder),
                    shadowElevation = 6.dp
                ) {
                    FilledTonalIconButton(
                        onClick = { atlasExpanded = !atlasExpanded },
                        colors = buttonColors,
                        modifier = Modifier
                            .padding(3.dp)
                            .testTag("world_atlas_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (atlasExpanded) Icons.Rounded.Close else Icons.Rounded.Public,
                            contentDescription = if (atlasExpanded) "세계 지도 닫기" else "세계 지도 열기"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            AnimatedVisibility(
                visible = atlasExpanded,
                enter = fadeIn() + scaleIn(initialScale = 0.92f),
                exit = fadeOut() + scaleOut(targetScale = 0.92f)
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(min = 240.dp, max = 316.dp)
                        .testTag("world_atlas_panel"),
                    shape = RoundedCornerShape(18.dp),
                    color = ComposeColor(0xE01A1713),
                    border = BorderStroke(1.dp, panelBorder),
                    shadowElevation = 10.dp
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${launchRequest.savedMap.nameKo} · 세계 지도",
                                color = textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "터치하여 이동",
                                color = textSecondary,
                                fontSize = 10.sp
                            )
                        }

                        // Interactive tap-to-fly Topographical World Map
                        val imgBmp = atlasImageBitmap
                        val mapW = WorldGeography.worldWidthFor(launchRequest.savedMap.mapMode)
                        val mapD = WorldGeography.worldDepthFor(launchRequest.savedMap.mapMode)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(mapW / mapD)
                                .clip(RoundedCornerShape(12.dp))
                                .pointerInput(launchRequest.savedMap.id) {
                                    detectTapGestures { tapOffset ->
                                        val normX = (tapOffset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        val normZ = (tapOffset.y / size.height.toFloat()).coerceIn(0f, 1f)
                                        val wx = (normX - 0.5f) * mapW
                                        val wz = (normZ - 0.5f) * mapD
                                        val targetDist = if (!isCentralSeaLaunch && kotlin.math.abs(wx) < 220f && kotlin.math.abs(wz) < 220f) 102f else 1850f
                                        glViewRef?.renderer?.flyTo(wx, wz, targetDist)
                                    }
                                }
                                .testTag("world_atlas_minimap")
                        ) {
                            if (imgBmp != null) {
                                Image(
                                    bitmap = imgBmp,
                                    contentDescription = "세계 지도",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            // Live capital pin & camera crosshair overlay
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val vX = ((launchRequest.savedMap.spawnX / mapW) + 0.5f).coerceIn(0f, 1f) * size.width
                                val vY = ((launchRequest.savedMap.spawnZ / mapD) + 0.5f).coerceIn(0f, 1f) * size.height
                                drawCircle(
                                    color = ComposeColor(0xFFFFD97D),
                                    radius = 4.dp.toPx(),
                                    center = Offset(vX, vY)
                                )
                                drawCircle(
                                    color = ComposeColor(0xFF2B2113),
                                    radius = 4.dp.toPx(),
                                    center = Offset(vX, vY),
                                    style = Stroke(width = 1.2.dp.toPx())
                                )

                                val cX = ((camTargetX / mapW) + 0.5f).coerceIn(0f, 1f) * size.width
                                val cY = ((camTargetZ / mapD) + 0.5f).coerceIn(0f, 1f) * size.height
                                drawCircle(
                                    color = ComposeColor(0xFFFFFFFF),
                                    radius = 7.dp.toPx(),
                                    center = Offset(cX, cY),
                                    style = Stroke(width = 1.8.dp.toPx())
                                )
                                drawCircle(
                                    color = ComposeColor(0xFFE55B3C),
                                    radius = 2.8.dp.toPx(),
                                    center = Offset(cX, cY)
                                )
                            }
                        }

                        // Quick continent & landform teleport chips (48.dp touch target height)
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                            modifier = Modifier.testTag("world_landmark_chips")
                        ) {
                            items(WorldGeography.landmarks, key = { it.id }) { lm ->
                                Surface(
                                    onClick = {
                                        if (lm.id == "village" || lm.id == "central_sea_south_harbor") {
                                            glViewRef?.renderer?.resetView()
                                        } else {
                                            glViewRef?.renderer?.flyTo(lm.x, lm.z, lm.viewDistance)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = ComposeColor(0x38E6D8BE),
                                    border = BorderStroke(1.dp, ComposeColor(0x55E6D4B0)),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("landmark_chip_${lm.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = ComposeColor(lm.accentHex),
                                            modifier = Modifier.size(8.dp)
                                        ) {}
                                        Column {
                                            Text(
                                                text = lm.nameKo,
                                                color = textPrimary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = lm.subtitleKo,
                                                color = textSecondary,
                                                fontSize = 9.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 128.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom-left compact dynamic Weather HUD (5 presets + auto-cycle toggle)
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 16.dp, bottom = 16.dp, end = 88.dp),
            horizontalAlignment = Alignment.Start
        ) {
            AnimatedVisibility(
                visible = weatherExpanded,
                enter = fadeIn() + scaleIn(initialScale = 0.92f),
                exit = fadeOut() + scaleOut(targetScale = 0.92f)
            ) {
                Surface(
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .widthIn(min = 232.dp, max = 286.dp)
                        .testTag("weather_selector_panel"),
                    shape = RoundedCornerShape(18.dp),
                    color = ComposeColor(0xE01A1713),
                    border = BorderStroke(1.dp, panelBorder),
                    shadowElevation = 10.dp
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "날씨 설정",
                                    color = textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = currentWeather.subtitleKo,
                                    color = textSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = {
                                    val next = !autoWeather
                                    autoWeather = next
                                    glViewRef?.renderer?.setAutoWeather(next)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (autoWeather) ComposeColor(0x55E5C17B) else ComposeColor(0x28E6D8BE),
                                border = BorderStroke(
                                    1.dp,
                                    if (autoWeather) ComposeColor(0xFFE5C17B) else ComposeColor(0x45E6D4B0)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("weather_auto_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Autorenew,
                                        contentDescription = if (autoWeather) "자동 날씨 변화 끄기" else "자동 날씨 변화 켜기",
                                        tint = if (autoWeather) ComposeColor(0xFFFFDF94) else textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "자동",
                                        color = if (autoWeather) textPrimary else textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        val firstRow = remember { listOf(WeatherType.CLEAR, WeatherType.FOG, WeatherType.RAIN) }
                        val secondRow = remember { listOf(WeatherType.STORM, WeatherType.SNOW) }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            firstRow.forEach { type ->
                                WeatherOptionButton(
                                    type = type,
                                    selected = currentWeather == type,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        currentWeather = type
                                        autoWeather = false
                                        glViewRef?.renderer?.setWeather(type)
                                    }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            secondRow.forEach { type ->
                                WeatherOptionButton(
                                    type = type,
                                    selected = currentWeather == type,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        currentWeather = type
                                        autoWeather = false
                                        glViewRef?.renderer?.setWeather(type)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                onClick = { weatherExpanded = !weatherExpanded },
                shape = RoundedCornerShape(16.dp),
                color = panelBg,
                border = BorderStroke(1.dp, panelBorder),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("weather_toggle_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = weatherIcon(currentWeather),
                        contentDescription = if (weatherExpanded) "날씨 설정 닫기" else "날씨 설정 열기",
                        tint = weatherAccent(currentWeather),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = currentWeather.labelKo,
                        color = textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (autoWeather) {
                        Text(
                            text = "자동",
                            color = ComposeColor(0xFFE5C17B),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Minimal floating camera controls tucked cleanly in bottom-right with safeDrawing insets
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = panelBg,
            border = BorderStroke(1.dp, panelBorder),
            tonalElevation = 4.dp,
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FilledTonalIconButton(
                    onClick = { glViewRef?.renderer?.zoomBy(0.72f) },
                    colors = buttonColors,
                    modifier = Modifier.testTag("camera_zoom_in_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "확대"
                    )
                }

                FilledTonalIconButton(
                    onClick = { glViewRef?.renderer?.zoomBy(1.42f) },
                    colors = buttonColors,
                    modifier = Modifier.testTag("camera_zoom_out_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "축소"
                    )
                }

                FilledTonalIconButton(
                    onClick = { glViewRef?.renderer?.rotateBy(0.45f) },
                    colors = buttonColors,
                    modifier = Modifier.testTag("camera_rotate_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RotateRight,
                        contentDescription = "시점 회전"
                    )
                }

                FilledTonalIconButton(
                    onClick = { glViewRef?.renderer?.resetView() },
                    colors = buttonColors,
                    modifier = Modifier.testTag("camera_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "아노 마을 기본 시점으로 복귀"
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherOptionButton(
    type: WeatherType,
    selected: Boolean,
    textPrimary: ComposeColor,
    textSecondary: ComposeColor,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = weatherAccent(type)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) ComposeColor(0x52E6D8BE) else ComposeColor(0x24E6D8BE),
        border = BorderStroke(
            width = if (selected) 1.3.dp else 1.dp,
            color = if (selected) accent else ComposeColor(0x40E6D4B0)
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("weather_option_${type.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = weatherIcon(type),
                contentDescription = "${type.labelKo} 날씨 선택",
                tint = accent,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = type.labelKo,
                color = if (selected) textPrimary else textSecondary,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

private fun weatherIcon(type: WeatherType): ImageVector = when (type) {
    WeatherType.CLEAR -> Icons.Rounded.WbSunny
    WeatherType.FOG -> Icons.Rounded.Cloud
    WeatherType.RAIN -> Icons.Rounded.WaterDrop
    WeatherType.STORM -> Icons.Rounded.Thunderstorm
    WeatherType.SNOW -> Icons.Rounded.AcUnit
}

private fun weatherAccent(type: WeatherType): ComposeColor = when (type) {
    WeatherType.CLEAR -> ComposeColor(0xFFF5C96B)
    WeatherType.FOG -> ComposeColor(0xFFC5D0DC)
    WeatherType.RAIN -> ComposeColor(0xFF7BC0F5)
    WeatherType.STORM -> ComposeColor(0xFFAAB8FF)
    WeatherType.SNOW -> ComposeColor(0xFFC2EEFF)
}
