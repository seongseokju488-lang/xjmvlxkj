package com.example

import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.anno3d.AnnoGlView
import com.example.anno3d.WorldGeography
import com.example.ui.theme.WeightOfTheCrownTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WeightOfTheCrownTheme {
                AnnoDioramaScreen()
            }
        }
    }
}

@Composable
private fun AnnoDioramaScreen() {
    var glViewRef by remember { mutableStateOf<AnnoGlView?>(null) }
    var atlasExpanded by remember { mutableStateOf(false) }
    var atlasBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var camTargetX by remember { mutableFloatStateOf(2.5f) }
    var camTargetZ by remember { mutableFloatStateOf(8.5f) }
    var camDistance by remember { mutableFloatStateOf(102f) }
    var regionTitle by remember { mutableStateOf("아노 1800 왕관 마을") }
    var biomeSubtitle by remember { mutableStateOf("아우렐리아 중앙 온대 평원") }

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

    // Poll lightweight camera coordinates & world atlas bitmap at ~5Hz, updating Compose state only when changed
    LaunchedEffect(glViewRef) {
        var lastX = Float.NaN
        var lastZ = Float.NaN
        var lastDist = Float.NaN
        while (true) {
            val r = glViewRef?.renderer
            if (r != null) {
                if (atlasBitmap == null) {
                    r.worldExpansion.worldAtlasBitmap?.let { atlasBitmap = it }
                }
                val nx = r.currentTargetX
                val nz = r.currentTargetZ
                val nd = r.currentDistance
                if (lastX.isNaN() ||
                    kotlin.math.abs(nx - lastX) > 1.5f ||
                    kotlin.math.abs(nz - lastZ) > 1.5f ||
                    kotlin.math.abs(nd - lastDist) > 1.5f
                ) {
                    lastX = nx
                    lastZ = nz
                    lastDist = nd
                    camTargetX = nx
                    camTargetZ = nz
                    camDistance = nd
                    val (reg, bio) = WorldGeography.describeLocation(nx, nz, nd)
                    if (reg != regionTitle) regionTitle = reg
                    if (bio != biomeSubtitle) biomeSubtitle = bio
                }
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
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .testTag("native_opengl_view"),
            factory = { context ->
                AnnoGlView(context).also { glViewRef = it }
            }
        )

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
                        text = regionTitle,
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
                                text = "다대륙 세계 지도 (10,000x)",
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
                        val bmp = atlasBitmap
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(WorldGeography.WORLD_WIDTH / WorldGeography.WORLD_DEPTH)
                                .clip(RoundedCornerShape(12.dp))
                                .pointerInput(Unit) {
                                    detectTapGestures { tapOffset ->
                                        val normX = (tapOffset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        val normZ = (tapOffset.y / size.height.toFloat()).coerceIn(0f, 1f)
                                        val wx = (normX - 0.5f) * WorldGeography.WORLD_WIDTH
                                        val wz = (normZ - 0.5f) * WorldGeography.WORLD_DEPTH
                                        val targetDist = if (kotlin.math.abs(wx) < 220f && kotlin.math.abs(wz) < 220f) 102f else 1850f
                                        glViewRef?.renderer?.flyTo(wx, wz, targetDist)
                                    }
                                }
                                .testTag("world_atlas_minimap")
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "다대륙 세계 지도",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            // Live village pin & camera crosshair overlay
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val vX = size.width * 0.5f
                                val vY = size.height * 0.5f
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

                                val cX = ((camTargetX / WorldGeography.WORLD_WIDTH) + 0.5f).coerceIn(0f, 1f) * size.width
                                val cY = ((camTargetZ / WorldGeography.WORLD_DEPTH) + 0.5f).coerceIn(0f, 1f) * size.height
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
                                        if (lm.id == "village") {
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
