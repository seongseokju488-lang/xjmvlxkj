package com.example

import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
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
import com.example.anno3d.FreshwaterHotspotZone
import com.example.anno3d.MapLaunchRequest
import com.example.anno3d.OceanHotspotZone
import com.example.anno3d.SavedMapCatalog
import com.example.anno3d.SeasonType
import com.example.anno3d.WeatherType
import com.example.anno3d.WildlifeHotspotZone
import com.example.anno3d.WorldGeography
import com.example.ui.CoverEntryMode
import com.example.ui.GameCoverScreen
import com.example.ui.MapSelectionScreen
import com.example.ui.theme.WeightOfTheCrownTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var prewarmScheduledRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WeightOfTheCrownTheme {
                WeightOfTheCrownApp()
            }
        }
        // Defer heavy background village/texture prewarming until AFTER MainActivity's first frame
        // commits so SurfaceSyncGroup(wmsSync-VRI[MainActivity]#0) completes well under 1000ms
        // without CPU, class-loading, or ART GC contention on cold start.
        val appCtx = applicationContext
        val decor = window.decorView
        val startPrewarm = Runnable {
            if (!isFinishing && !isDestroyed) {
                AnnoGlRenderer.prewarm(appCtx)
            }
        }
        prewarmScheduledRunnable = startPrewarm
        decor.post {
            if (!isFinishing && !isDestroyed) {
                android.view.Choreographer.getInstance().postFrameCallback {
                    if (!isFinishing && !isDestroyed) {
                        decor.postDelayed(startPrewarm, 250L)
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        prewarmScheduledRunnable?.let { window?.decorView?.removeCallbacks(it) }
        prewarmScheduledRunnable = null
        super.onDestroy()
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

    val appContext = LocalContext.current.applicationContext
    // Direct screen dispatch (never wrap native GLSurfaceView inside Compose Crossfade alpha transitions,
    // which trigger 1000ms SurfaceSyncGroup stalls and black surface holes on Android 14-16).
    when (currentScreen) {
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
            AnnoDioramaScreen(
                launchRequest = activeLaunch,
                onReturnToMapSelect = { currentScreen = AppScreen.MAP_SELECT },
                onReturnToCover = { currentScreen = AppScreen.COVER }
            )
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
    var seasonExpanded by remember { mutableStateOf(false) }
    var currentSeason by remember(launchRequest) { mutableStateOf(SeasonType.SUMMER) }
    var autoSeason by remember { mutableStateOf(false) }
    var atlasBitmap by remember(launchRequest.savedMap.id) {
        mutableStateOf(SavedMapCatalog.getCachedAtlasBitmapOrNull(launchRequest.savedMap.mapMode))
    }
    var camTargetX by remember(launchRequest) { mutableFloatStateOf(launchRequest.savedMap.spawnX) }
    var camTargetZ by remember(launchRequest) { mutableFloatStateOf(launchRequest.savedMap.spawnZ) }
    val launchMapMode = launchRequest.savedMap.mapMode
    var regionTitle by remember(launchRequest.savedMap.id) {
        mutableStateOf(
            when (launchMapMode) {
                com.example.anno3d.WorldMapMode.CENTRAL_SEA -> "남부 왕립 대항구"
                com.example.anno3d.WorldMapMode.FOUR_CONTINENTS -> "아우렐리아 왕립 대항구"
                com.example.anno3d.WorldMapMode.DONUT_CONTINENT -> "도넛 남부 왕립 내해항"
                else -> "아노 1800 왕관 마을"
            }
        )
    }
    var biomeSubtitle by remember(launchRequest.savedMap.id) {
        mutableStateOf(
            when (launchMapMode) {
                com.example.anno3d.WorldMapMode.CENTRAL_SEA -> "중앙 내해 대륙 · 남부 해안 온대 평원"
                com.example.anno3d.WorldMapMode.FOUR_CONTINENTS -> "사대 대륙 · 북서 대륙 해안 온대 평원"
                com.example.anno3d.WorldMapMode.DONUT_CONTINENT -> "도넛 초대륙 · 남부 내해 온대 평원"
                else -> "아우렐리아 중앙 온대 평원"
            }
        )
    }
    var activeOceanHotspot by remember(launchRequest.savedMap.id) {
        mutableStateOf<OceanHotspotZone?>(null)
    }
    var activeFreshwaterHotspot by remember(launchRequest.savedMap.id) {
        mutableStateOf<FreshwaterHotspotZone?>(null)
    }
    var activeWildlifeHotspot by remember(launchRequest.savedMap.id) {
        mutableStateOf<WildlifeHotspotZone?>(null)
    }
    var atlasFilterMode by rememberSaveable(launchRequest.savedMap.id) { mutableStateOf(0) } // 0=All, 1=Land, 2=Wildlife, 3=Freshwater, 4=Ocean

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
    val atlasImageBitmap = remember(atlasBitmap) {
        atlasBitmap?.takeIf { !it.isRecycled }?.asImageBitmap()
    }

    // Poll lightweight camera coordinates & world atlas bitmap at ~5Hz, keeping geography queries off the main thread
    LaunchedEffect(glViewRef, launchRequest) {
        delay(250L)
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
                if (atlasBitmap == null || atlasBitmap?.isRecycled == true) {
                    r.worldExpansion.worldAtlasBitmap
                        ?.takeIf { !it.isRecycled }
                        ?.let { atlasBitmap = it }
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
                        val (regBio, hotspots) = withContext(Dispatchers.Default) {
                            val desc = WorldGeography.describeLocation(nx, nz, nd)
                            val hz = if (nd < 2100f) WorldGeography.findOceanHotspotAt(nx, nz, extraRadius = 175f) else null
                            val fz = if (hz == null && nd < 1350f) WorldGeography.findFreshwaterHotspotAt(nx, nz, extraRadius = 85f) else null
                            val wz = if (hz == null && fz == null && nd < 1150f) WorldGeography.findWildlifeHotspotAt(nx, nz, extraRadius = 72f) else null
                            desc to Triple(hz, fz, wz)
                        }
                        if (regBio.first != regionTitle) regionTitle = regBio.first
                        if (regBio.second != biomeSubtitle) biomeSubtitle = regBio.second
                        if (hotspots.first != activeOceanHotspot) activeOceanHotspot = hotspots.first
                        if (hotspots.second != activeFreshwaterHotspot) activeFreshwaterHotspot = hotspots.second
                        if (hotspots.third != activeWildlifeHotspot) activeWildlifeHotspot = hotspots.third
                    }
                }
                lastAtlasOpen = atlasOpen
                val rw = r.currentWeatherType
                if (rw != currentWeather) currentWeather = rw
                val ra = r.isAutoWeatherEnabled
                if (ra != autoWeather) autoWeather = ra
                val rs = r.currentSeasonType
                if (rs != currentSeason) currentSeason = rs
                val rsa = r.isAutoSeasonEnabled
                if (rsa != autoSeason) autoSeason = rsa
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
                    AnnoGlRenderer.syncPrewarmForMapMode(launchRequest.savedMap.mapMode, clearForeground = false)
                    AnnoGlRenderer.requestMapModeNonBlocking(launchRequest.savedMap.mapMode)
                    AnnoGlView(context, launchRequest.savedMap.mapMode).also { glViewRef = it }
                },
                onRelease = { view ->
                    view.renderer.shutdownForScreenExit()
                    view.onPause()
                }
            )
        }

        // Top-left compact live Region & Biome indicator pill (auto-highlights Ocean, Freshwater & Wildlife Concentration Zones)
        val liveOcean = activeOceanHotspot
        val liveFresh = if (liveOcean == null) activeFreshwaterHotspot else null
        val liveWildlife = if (liveOcean == null && liveFresh == null) activeWildlifeHotspot else null
        val activeZoneBadgeKo = liveOcean?.type?.badgeKo ?: liveFresh?.type?.badgeKo ?: liveWildlife?.type?.badgeKo
        val badgeAccent = when {
            liveOcean != null -> ComposeColor(liveOcean.accentHex)
            liveFresh != null -> ComposeColor(liveFresh.accentHex)
            liveWildlife != null -> ComposeColor(liveWildlife.accentHex)
            else -> ComposeColor(0xFFE5C17B)
        }
        val badgeIcon = when {
            liveOcean != null -> Icons.Rounded.Waves
            liveFresh != null -> Icons.Rounded.WaterDrop
            liveWildlife != null -> Icons.Rounded.Pets
            else -> Icons.Rounded.Terrain
        }
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 16.dp, top = 12.dp, end = 80.dp)
                .testTag("region_status_badge"),
            shape = RoundedCornerShape(14.dp),
            color = panelBg,
            border = BorderStroke(
                width = 1.dp,
                color = if (activeZoneBadgeKo != null) badgeAccent.copy(alpha = 0.68f) else panelBorder
            ),
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = badgeAccent,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${launchRequest.savedMap.nameKo} · $regionTitle",
                            color = textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (activeZoneBadgeKo != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = badgeAccent.copy(alpha = 0.24f),
                                border = BorderStroke(0.8.dp, badgeAccent.copy(alpha = 0.72f))
                            ) {
                                Text(
                                    text = activeZoneBadgeKo,
                                    color = textPrimary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                    }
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

                        // Interactive tap-to-fly Topographical World Map with Ocean, Freshwater & Wildlife Concentration Zone Pins
                        val imgBmp = atlasImageBitmap
                        val mapW = WorldGeography.worldWidthFor(launchRequest.savedMap.mapMode)
                        val mapD = WorldGeography.worldDepthFor(launchRequest.savedMap.mapMode)
                        val oceanHotspots = remember(launchRequest.savedMap.mapMode) {
                            WorldGeography.oceanHotspotZones
                        }
                        val freshwaterHotspots = remember(launchRequest.savedMap.mapMode) {
                            WorldGeography.freshwaterHotspotZones
                        }
                        val wildlifeHotspots = remember(launchRequest.savedMap.mapMode) {
                            WorldGeography.wildlifeHotspotZones
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(mapW / mapD)
                                .clip(RoundedCornerShape(12.dp))
                                .pointerInput(launchRequest.savedMap.id, oceanHotspots, freshwaterHotspots, wildlifeHotspots) {
                                    detectTapGestures { tapOffset ->
                                        val wPx = size.width.toFloat().coerceAtLeast(1f)
                                        val hPx = size.height.toFloat().coerceAtLeast(1f)
                                        // Snap directly to the closest ocean, freshwater or wildlife concentration zone pin within 15dp
                                        var snappedX = Float.NaN
                                        var snappedZ = Float.NaN
                                        var snappedDist = 0f
                                        var bestDistSq = Float.MAX_VALUE
                                        val hitRadiusPx = 15.dp.toPx()
                                        val hitRadiusSq = hitRadiusPx * hitRadiusPx
                                        for (hz in oceanHotspots) {
                                            val hx = ((hz.x / mapW) + 0.5f).coerceIn(0f, 1f) * wPx
                                            val hy = ((hz.z / mapD) + 0.5f).coerceIn(0f, 1f) * hPx
                                            val dx = tapOffset.x - hx
                                            val dy = tapOffset.y - hy
                                            val d2 = dx * dx + dy * dy
                                            if (d2 <= hitRadiusSq && d2 < bestDistSq) {
                                                bestDistSq = d2
                                                snappedX = hz.x
                                                snappedZ = hz.z
                                                snappedDist = hz.viewDistance
                                            }
                                        }
                                        for (fz in freshwaterHotspots) {
                                            val fx = ((fz.x / mapW) + 0.5f).coerceIn(0f, 1f) * wPx
                                            val fy = ((fz.z / mapD) + 0.5f).coerceIn(0f, 1f) * hPx
                                            val dx = tapOffset.x - fx
                                            val dy = tapOffset.y - fy
                                            val d2 = dx * dx + dy * dy
                                            if (d2 <= hitRadiusSq && d2 < bestDistSq) {
                                                bestDistSq = d2
                                                snappedX = fz.x
                                                snappedZ = fz.z
                                                snappedDist = fz.viewDistance
                                            }
                                        }
                                        for (wz in wildlifeHotspots) {
                                            val wxPin = ((wz.x / mapW) + 0.5f).coerceIn(0f, 1f) * wPx
                                            val wyPin = ((wz.z / mapD) + 0.5f).coerceIn(0f, 1f) * hPx
                                            val dx = tapOffset.x - wxPin
                                            val dy = tapOffset.y - wyPin
                                            val d2 = dx * dx + dy * dy
                                            if (d2 <= hitRadiusSq && d2 < bestDistSq) {
                                                bestDistSq = d2
                                                snappedX = wz.x
                                                snappedZ = wz.z
                                                snappedDist = wz.viewDistance
                                            }
                                        }
                                        if (!snappedX.isNaN()) {
                                            glViewRef?.renderer?.flyTo(snappedX, snappedZ, snappedDist)
                                        } else {
                                            val normX = (tapOffset.x / wPx).coerceIn(0f, 1f)
                                            val normZ = (tapOffset.y / hPx).coerceIn(0f, 1f)
                                            val wx = (normX - 0.5f) * mapW
                                            val wz = (normZ - 0.5f) * mapD
                                            val targetDist = if (WorldGeography.hasLockedCentralVillage && kotlin.math.abs(wx) < 220f && kotlin.math.abs(wz) < 220f) 102f else 1850f
                                            glViewRef?.renderer?.flyTo(wx, wz, targetDist)
                                        }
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

                            // Live Ocean, Freshwater & Wildlife Concentration Zone pins, capital pin & camera crosshair overlay
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val haloR = 6.2.dp.toPx()
                                val dotR = 2.9.dp.toPx()
                                val rimStroke = 0.9.dp.toPx()
                                for (hz in oceanHotspots) {
                                    val hx = ((hz.x / mapW) + 0.5f).coerceIn(0f, 1f) * size.width
                                    val hy = ((hz.z / mapD) + 0.5f).coerceIn(0f, 1f) * size.height
                                    val pinCol = ComposeColor(hz.accentHex)
                                    drawCircle(
                                        color = pinCol.copy(alpha = 0.28f),
                                        radius = haloR,
                                        center = Offset(hx, hy)
                                    )
                                    drawCircle(
                                        color = pinCol.copy(alpha = 0.78f),
                                        radius = haloR * 0.78f,
                                        center = Offset(hx, hy),
                                        style = Stroke(width = rimStroke)
                                    )
                                    drawCircle(
                                        color = pinCol,
                                        radius = dotR,
                                        center = Offset(hx, hy)
                                    )
                                }

                                // Freshwater Concentration Zone pins (bright mint-rimmed markers on rivers & lakes)
                                val freshHaloR = 5.2.dp.toPx()
                                val freshDotR = 2.6.dp.toPx()
                                for (fz in freshwaterHotspots) {
                                    val fx = ((fz.x / mapW) + 0.5f).coerceIn(0f, 1f) * size.width
                                    val fy = ((fz.z / mapD) + 0.5f).coerceIn(0f, 1f) * size.height
                                    val pinCol = ComposeColor(fz.accentHex)
                                    drawCircle(
                                        color = pinCol.copy(alpha = 0.30f),
                                        radius = freshHaloR,
                                        center = Offset(fx, fy)
                                    )
                                    drawCircle(
                                        color = ComposeColor(0xD9E8FFF6),
                                        radius = freshHaloR * 0.72f,
                                        center = Offset(fx, fy),
                                        style = Stroke(width = rimStroke)
                                    )
                                    drawCircle(
                                        color = pinCol,
                                        radius = freshDotR,
                                        center = Offset(fx, fy)
                                    )
                                }

                                // Terrestrial Wildlife Concentration Zone pins (warm gold-rimmed Bear & Rabbit markers)
                                val wildHaloR = 5.4.dp.toPx()
                                val wildDotR = 2.7.dp.toPx()
                                for (wz in wildlifeHotspots) {
                                    val wxPin = ((wz.x / mapW) + 0.5f).coerceIn(0f, 1f) * size.width
                                    val wyPin = ((wz.z / mapD) + 0.5f).coerceIn(0f, 1f) * size.height
                                    val pinCol = ComposeColor(wz.accentHex)
                                    drawCircle(
                                        color = pinCol.copy(alpha = 0.32f),
                                        radius = wildHaloR,
                                        center = Offset(wxPin, wyPin)
                                    )
                                    drawCircle(
                                        color = ComposeColor(0xE6FFE8C2),
                                        radius = wildHaloR * 0.76f,
                                        center = Offset(wxPin, wyPin),
                                        style = Stroke(width = rimStroke)
                                    )
                                    drawCircle(
                                        color = pinCol,
                                        radius = wildDotR,
                                        center = Offset(wxPin, wyPin)
                                    )
                                }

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

                                val wrappedCamX = WorldGeography.wrapWorldX(camTargetX, mapW)
                                val cX = ((wrappedCamX / mapW) + 0.5f).coerceIn(0f, 1f) * size.width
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

                        // 5-segment Atlas filter tabs (All / Land / Wildlife / Freshwater / Ocean — each >= 55x48.dp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val filterSpecs = listOf(
                                Triple(0, stringResource(R.string.atlas_filter_all), "atlas_filter_all"),
                                Triple(1, stringResource(R.string.atlas_filter_land), "atlas_filter_land"),
                                Triple(2, stringResource(R.string.atlas_filter_wildlife), "atlas_filter_wildlife"),
                                Triple(3, stringResource(R.string.atlas_filter_freshwater_short), "atlas_filter_freshwater"),
                                Triple(4, stringResource(R.string.atlas_filter_ocean_mini), "atlas_filter_ocean")
                            )
                            for ((modeIdx, label, tag) in filterSpecs) {
                                val selected = atlasFilterMode == modeIdx
                                val isWildTab = modeIdx == 2
                                val isFreshTab = modeIdx == 3
                                val isOceanTab = modeIdx == 4
                                Surface(
                                    onClick = { atlasFilterMode = modeIdx },
                                    shape = RoundedCornerShape(10.dp),
                                    color = when {
                                        selected && isWildTab -> ComposeColor(0x66C47A3C)
                                        selected && isFreshTab -> ComposeColor(0x6622A88B)
                                        selected && isOceanTab -> ComposeColor(0x662B8CE6)
                                        selected -> ComposeColor(0x55E5C17B)
                                        else -> ComposeColor(0x26E6D8BE)
                                    },
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = when {
                                            selected && isWildTab -> ComposeColor(0xCCF2A66E)
                                            selected && isFreshTab -> ComposeColor(0xCC5CE6C8)
                                            selected && isOceanTab -> ComposeColor(0xCC58B4FF)
                                            selected -> ComposeColor(0xCCE5C17B)
                                            else -> ComposeColor(0x38E6D4B0)
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag(tag)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) textPrimary else textSecondary,
                                            fontSize = 10.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Quick continent, landform, wildlife, freshwater & ocean hotspot teleport chips (48.dp touch target height)
                        val activeLandmarks = remember(launchRequest.savedMap.mapMode) {
                            WorldGeography.landmarks
                        }
                        val filteredLandmarks = remember(activeLandmarks, atlasFilterMode) {
                            when (atlasFilterMode) {
                                1 -> activeLandmarks.filter { !it.isOceanHotspot && !it.isFreshwaterHotspot && !it.isWildlifeHotspot }
                                2 -> activeLandmarks.filter { it.isWildlifeHotspot }
                                3 -> activeLandmarks.filter { it.isFreshwaterHotspot }
                                4 -> activeLandmarks.filter { it.isOceanHotspot }
                                else -> {
                                    val hasHeroRabbitLand = activeLandmarks.any { it.id == "rabbit_region" }
                                    if (hasHeroRabbitLand) {
                                        activeLandmarks.filter { it.id != "wildlife_rabbit_hero" }
                                    } else {
                                        activeLandmarks
                                    }
                                }
                            }
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                            modifier = Modifier.testTag("world_landmark_chips")
                        ) {
                            items(filteredLandmarks, key = { it.id }) { lm ->
                                Surface(
                                    onClick = {
                                        if (lm.id == "village" || lm.id == "central_sea_south_harbor") {
                                            glViewRef?.renderer?.resetView()
                                        } else {
                                            glViewRef?.renderer?.flyTo(lm.x, lm.z, lm.viewDistance)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = when {
                                        lm.isOceanHotspot -> ComposeColor(0x38205D96)
                                        lm.isFreshwaterHotspot -> ComposeColor(0x38196B5E)
                                        lm.isWildlifeHotspot -> ComposeColor(0x3D6E4124)
                                        else -> ComposeColor(0x38E6D8BE)
                                    },
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (lm.isOceanHotspot || lm.isFreshwaterHotspot || lm.isWildlifeHotspot) {
                                            ComposeColor(lm.accentHex).copy(alpha = 0.72f)
                                        } else {
                                            ComposeColor(0x55E6D4B0)
                                        }
                                    ),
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

            AnimatedVisibility(
                visible = seasonExpanded,
                enter = fadeIn() + scaleIn(initialScale = 0.92f),
                exit = fadeOut() + scaleOut(targetScale = 0.92f)
            ) {
                Surface(
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .widthIn(min = 232.dp, max = 286.dp)
                        .testTag("season_selector_panel"),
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
                                    text = stringResource(R.string.season_panel_title),
                                    color = textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = currentSeason.subtitleKo,
                                    color = textSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = {
                                    val next = !autoSeason
                                    autoSeason = next
                                    glViewRef?.renderer?.setAutoSeason(next)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (autoSeason) ComposeColor(0x55E5C17B) else ComposeColor(0x28E6D8BE),
                                border = BorderStroke(
                                    1.dp,
                                    if (autoSeason) ComposeColor(0xFFE5C17B) else ComposeColor(0x45E6D4B0)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("season_auto_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Autorenew,
                                        contentDescription = stringResource(
                                            if (autoSeason) R.string.season_auto_disable_cd else R.string.season_auto_enable_cd
                                        ),
                                        tint = if (autoSeason) ComposeColor(0xFFFFDF94) else textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.season_auto_label),
                                        color = if (autoSeason) textPrimary else textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        val seasonRow1 = remember { listOf(SeasonType.SPRING, SeasonType.SUMMER) }
                        val seasonRow2 = remember { listOf(SeasonType.AUTUMN, SeasonType.WINTER) }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            seasonRow1.forEach { type ->
                                SeasonOptionButton(
                                    type = type,
                                    selected = currentSeason == type,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        currentSeason = type
                                        autoSeason = false
                                        glViewRef?.renderer?.setSeason(type)
                                    }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            seasonRow2.forEach { type ->
                                SeasonOptionButton(
                                    type = type,
                                    selected = currentSeason == type,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        currentSeason = type
                                        autoSeason = false
                                        glViewRef?.renderer?.setSeason(type)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        val next = !weatherExpanded
                        weatherExpanded = next
                        if (next) seasonExpanded = false
                    },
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

                Surface(
                    onClick = {
                        val next = !seasonExpanded
                        seasonExpanded = next
                        if (next) weatherExpanded = false
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = panelBg,
                    border = BorderStroke(1.dp, panelBorder),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("season_toggle_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = seasonIcon(currentSeason),
                            contentDescription = stringResource(
                                if (seasonExpanded) R.string.season_toggle_close_cd else R.string.season_toggle_open_cd
                            ),
                            tint = seasonAccent(currentSeason),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = currentSeason.labelKo,
                            color = textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (autoSeason) {
                            Text(
                                text = stringResource(R.string.season_auto_label),
                                color = ComposeColor(0xFFE5C17B),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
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

@Composable
private fun SeasonOptionButton(
    type: SeasonType,
    selected: Boolean,
    textPrimary: ComposeColor,
    textSecondary: ComposeColor,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = seasonAccent(type)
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
            .testTag("season_option_${type.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = seasonIcon(type),
                contentDescription = stringResource(R.string.season_option_cd_format, type.labelKo),
                tint = accent,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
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

private fun seasonIcon(type: SeasonType): ImageVector = when (type) {
    SeasonType.SPRING -> Icons.Rounded.LocalFlorist
    SeasonType.SUMMER -> Icons.Rounded.WbSunny
    SeasonType.AUTUMN -> Icons.Rounded.Park
    SeasonType.WINTER -> Icons.Rounded.AcUnit
}

private fun seasonAccent(type: SeasonType): ComposeColor = when (type) {
    SeasonType.SPRING -> ComposeColor(0xFFFFA8C8)
    SeasonType.SUMMER -> ComposeColor(0xFF9BE07A)
    SeasonType.AUTUMN -> ComposeColor(0xFFFF9248)
    SeasonType.WINTER -> ComposeColor(0xFFB3E5FF)
}

