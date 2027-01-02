package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.anno3d.WorldGeography
import com.example.ui.theme.EmeraldProsperity
import com.example.ui.theme.ImperialLatinFamily
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ParchmentGold
import com.example.ui.theme.ParchmentGoldBright
import com.example.ui.theme.ParchmentGoldDim
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.RoyalSansFamily
import com.example.ui.theme.RoyalSerifFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

enum class CoverEntryMode {
    ROYAL_VILLAGE,
    FORTRESS_WALL,
    WORLD_ATLAS
}

private data class GoldenMote(
    val xFrac: Float,
    val yOffset: Float,
    val speed: Float,
    val radiusDp: Float,
    val swayAmp: Float,
    val phase: Float,
    val peakAlpha: Float
)

@Composable
fun GameCoverScreen(
    onEnterWorld: (CoverEntryMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var worldReady by remember { mutableStateOf(false) }
    var ambientActive by remember { mutableStateOf(false) }

    // Defer ambient motion & heavy WorldGeography warm-up until AFTER Frame #0/#1 commit so
    // Android's 1000ms SurfaceSyncGroup (wmsSync-VRI[MainActivity]#0 & VRI[MainActivity]#1) resolves instantly.
    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        delay(120L)
        ambientActive = true
        delay(180L)
        withContext(Dispatchers.IO) {
            val prevPrio = try {
                android.os.Process.getThreadPriority(android.os.Process.myTid())
            } catch (_: Throwable) {
                android.os.Process.THREAD_PRIORITY_DEFAULT
            }
            try {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            } catch (_: Throwable) {
            }
            try {
                WorldGeography.warmUpCaches()
            } finally {
                try {
                    android.os.Process.setThreadPriority(prevPrio)
                } catch (_: Throwable) {
                }
            }
        }
        worldReady = true
    }

    val staticScale = remember { mutableStateOf(1.02f) }
    val staticDrift = remember { mutableStateOf(0f) }
    val staticMote = remember { mutableStateOf(0f) }
    val staticSheen = remember { mutableStateOf(-0.35f) }
    val staticPulse = remember { mutableStateOf(0.85f) }

    val kenBurnsScaleState: State<Float>
    val kenBurnsDriftXState: State<Float>
    val motePhaseState: State<Float>
    val ctaSheenState: State<Float>
    val pulseAlphaState: State<Float>
    if (ambientActive) {
        val infinite = rememberInfiniteTransition(label = "cover_atmosphere")
        kenBurnsScaleState = infinite.animateFloat(
            initialValue = 1.02f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ken_burns_scale"
        )
        kenBurnsDriftXState = infinite.animateFloat(
            initialValue = -12f,
            targetValue = 12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ken_burns_drift"
        )
        motePhaseState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "golden_mote_phase"
        )
        ctaSheenState = infinite.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "cta_sheen"
        )
        pulseAlphaState = infinite.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ready_dot_pulse"
        )
    } else {
        kenBurnsScaleState = staticScale
        kenBurnsDriftXState = staticDrift
        motePhaseState = staticMote
        ctaSheenState = staticSheen
        pulseAlphaState = staticPulse
    }

    val horizVignette = remember {
        Brush.horizontalGradient(
            0.00f to ObsidianDeep.copy(alpha = 0.90f),
            0.28f to ObsidianDeep.copy(alpha = 0.76f),
            0.50f to ObsidianDeep.copy(alpha = 0.34f),
            0.72f to Color.Transparent,
            1.00f to ObsidianDeep.copy(alpha = 0.22f)
        )
    }
    val vertVignette = remember {
        Brush.verticalGradient(
            0.00f to ObsidianDeep.copy(alpha = 0.42f),
            0.24f to Color.Transparent,
            0.72f to Color.Transparent,
            1.00f to ObsidianDeep.copy(alpha = 0.72f)
        )
    }
    val titleGoldBrush = remember {
        Brush.verticalGradient(
            0.0f to IvoryText,
            0.48f to ParchmentGoldBright,
            1.0f to ParchmentGold
        )
    }
    val eyebrowRuleBrush = remember {
        Brush.horizontalGradient(listOf(Color.Transparent, ParchmentGoldBright))
    }

    val motes = remember {
        listOf(
            GoldenMote(0.08f, 0.12f, 1.0f, 2.2f, 0.018f, 0.4f, 0.55f),
            GoldenMote(0.16f, 0.64f, 1.0f, 1.6f, 0.014f, 1.7f, 0.42f),
            GoldenMote(0.24f, 0.35f, 1.0f, 2.8f, 0.022f, 2.9f, 0.62f),
            GoldenMote(0.31f, 0.82f, 1.0f, 1.9f, 0.015f, 4.1f, 0.48f),
            GoldenMote(0.39f, 0.22f, 1.0f, 2.5f, 0.019f, 5.2f, 0.58f),
            GoldenMote(0.47f, 0.55f, 1.0f, 1.7f, 0.012f, 0.9f, 0.45f),
            GoldenMote(0.56f, 0.18f, 1.0f, 2.4f, 0.020f, 2.3f, 0.52f),
            GoldenMote(0.64f, 0.72f, 1.0f, 2.0f, 0.016f, 3.6f, 0.46f),
            GoldenMote(0.73f, 0.40f, 1.0f, 2.6f, 0.018f, 4.8f, 0.55f),
            GoldenMote(0.84f, 0.60f, 1.0f, 1.8f, 0.014f, 1.2f, 0.40f),
            GoldenMote(0.91f, 0.28f, 1.0f, 2.1f, 0.015f, 3.1f, 0.48f),
            GoldenMote(0.19f, 0.91f, 1.0f, 1.5f, 0.013f, 5.7f, 0.38f)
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
            .testTag("game_cover_root")
    ) {
        val isCompactHeight = maxHeight < 460.dp
        val isWideTablet = maxWidth >= 840.dp
        val titleFontSize = when {
            isCompactHeight -> 36.sp
            isWideTablet -> 56.sp
            else -> 44.sp
        }
        val titleLineHeight = when {
            isCompactHeight -> 42.sp
            isWideTablet -> 64.sp
            else -> 52.sp
        }

        // 1. Full-bleed Painterly Key Art with bounded decode size & deferred Ken Burns motion
        val coverContext = LocalContext.current
        val coverImageRequest = remember(coverContext) {
            ImageRequest.Builder(coverContext)
                .data(R.drawable.img_game_cover_art_1798286468232)
                .size(1280, 720)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
        AsyncImage(
            model = coverImageRequest,
            contentDescription = stringResource(R.string.cover_art_content_description),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (ambientActive) {
                        Modifier.graphicsLayer {
                            val s = kenBurnsScaleState.value
                            scaleX = s
                            scaleY = s
                            translationX = kenBurnsDriftXState.value
                        }
                    } else {
                        Modifier
                    }
                )
        )

        // 2. Painterly directional vignettes (cached brushes, zero per-frame allocations)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(horizVignette)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(vertVignette)
        )

        // 3. Drifting Golden Sunbeams / Embers & Cached Illuminated Chronicle Hairline Border (zero recompositions & zero Path/Brush allocs/frame)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val inset = 14.dp.toPx()
                    val corner = 18.dp.toPx()
                    val frameColor = ParchmentGold.copy(alpha = 0.36f)
                    val accentColor = ParchmentGoldBright.copy(alpha = 0.62f)
                    val stroke = 1.dp.toPx()
                    val accentStroke = stroke * 1.5f
                    val dSize = 3.5.dp.toPx()
                    val dOff = 6.dp.toPx()

                    val diamondsPath = Path().apply {
                        fun addDiamond(mx: Float, my: Float) {
                            moveTo(mx, my - dSize)
                            lineTo(mx + dSize, my)
                            lineTo(mx, my + dSize)
                            lineTo(mx - dSize, my)
                            close()
                        }
                        addDiamond(inset + dOff, inset + dOff)
                        addDiamond(w - inset - dOff, inset + dOff)
                        addDiamond(inset + dOff, h - inset - dOff)
                        addDiamond(w - inset - dOff, h - inset - dOff)
                    }
                    val moteRadiiPx = FloatArray(motes.size) { i -> motes[i].radiusDp.dp.toPx() }

                    onDrawBehind {
                        val phase = motePhaseState.value
                        val twoPi = (2.0 * PI).toFloat()
                        val piF = PI.toFloat()

                        // Soft golden sunlit motes drifting diagonally upward (zero heap allocations per frame)
                        for (i in motes.indices) {
                            val m = motes[i]
                            val prog = (m.yOffset - phase * m.speed + 1f) % 1f
                            val sway = sin((phase * twoPi + m.phase).toDouble()).toFloat() * m.swayAmp * w
                            val mx = (m.xFrac * w + sway).coerceIn(0f, w)
                            val my = prog * h
                            val edgeFade = sin((prog * piF).toDouble()).toFloat().coerceIn(0f, 1f)
                            val alpha = m.peakAlpha * edgeFade
                            val rPx = moteRadiiPx[i]
                            val pos = Offset(mx, my)
                            drawCircle(
                                color = ParchmentGold.copy(alpha = alpha * 0.22f),
                                radius = rPx * 3.0f,
                                center = pos
                            )
                            drawCircle(
                                color = ParchmentGoldBright.copy(alpha = alpha * 0.48f),
                                radius = rPx * 1.55f,
                                center = pos
                            )
                            drawCircle(
                                color = IvoryText.copy(alpha = alpha * 0.85f),
                                radius = rPx * 0.55f,
                                center = pos
                            )
                        }

                        // Outer delicate hairline rectangle
                        drawLine(frameColor, Offset(inset + corner, inset), Offset(w - inset - corner, inset), stroke)
                        drawLine(frameColor, Offset(inset + corner, h - inset), Offset(w - inset - corner, h - inset), stroke)
                        drawLine(frameColor, Offset(inset, inset + corner), Offset(inset, h - inset - corner), stroke)
                        drawLine(frameColor, Offset(w - inset, inset + corner), Offset(w - inset, h - inset - corner), stroke)

                        // Four gilded L-corner brackets + cached diamond finials
                        drawLine(accentColor, Offset(inset, inset), Offset(inset + corner, inset), accentStroke)
                        drawLine(accentColor, Offset(inset, inset), Offset(inset, inset + corner), accentStroke)
                        drawLine(accentColor, Offset(w - inset, inset), Offset(w - inset - corner, inset), accentStroke)
                        drawLine(accentColor, Offset(w - inset, inset), Offset(w - inset, inset + corner), accentStroke)
                        drawLine(accentColor, Offset(inset, h - inset), Offset(inset + corner, h - inset), accentStroke)
                        drawLine(accentColor, Offset(inset, h - inset), Offset(inset, h - inset - corner), accentStroke)
                        drawLine(accentColor, Offset(w - inset, h - inset), Offset(w - inset - corner, h - inset), accentStroke)
                        drawLine(accentColor, Offset(w - inset, h - inset), Offset(w - inset, h - inset - corner), accentStroke)
                        drawPath(diamondsPath, color = accentColor)
                    }
                }
        )

        // 4. Foreground Editorial Cover Content (safeDrawing inset protected)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(
                    horizontal = if (isWideTablet) 44.dp else 28.dp,
                    vertical = if (isCompactHeight) 18.dp else 28.dp
                )
        ) {
            // Top-right understated chronicle edition seal
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp),
                shape = RoundedCornerShape(100.dp),
                color = ObsidianDeep.copy(alpha = 0.56f),
                border = BorderStroke(1.dp, ParchmentGold.copy(alpha = 0.42f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(ParchmentGoldBright)
                    )
                    Text(
                        text = stringResource(R.string.cover_edition_badge),
                        color = ParchmentGoldBright,
                        fontFamily = ImperialLatinFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.2.sp
                    )
                }
            }

            // Left-aligned Monumental Title & Action Block
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .widthIn(max = if (isWideTablet) 450.dp else 370.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start
                ) {
                    // Hand-crafted Royal Crown Crest
                    RoyalCrownEmblem(
                        modifier = Modifier
                            .size(width = if (isCompactHeight) 44.dp else 56.dp, height = if (isCompactHeight) 28.dp else 36.dp)
                    )

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 12.dp))

                    // Imperial Latin Eyebrow with tapered hairline
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(26.dp)
                                .height(1.5.dp)
                                .background(eyebrowRuleBrush)
                        )
                        Text(
                            text = stringResource(R.string.cover_eyebrow_latin),
                            color = ParchmentGoldBright,
                            fontFamily = ImperialLatinFamily,
                            fontSize = if (isCompactHeight) 11.sp else 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 3.4.sp,
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 4.dp else 8.dp))

                    // Monumental Korean Title ("왕좌의 무게") with crisp embossed metallic gold finish (zero blur mask pass)
                    Box {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = TextStyle(
                                fontFamily = RoyalSerifFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = titleFontSize,
                                lineHeight = titleLineHeight,
                                letterSpacing = 1.5.sp,
                                color = ObsidianDeep.copy(alpha = 0.88f)
                            ),
                            maxLines = 1,
                            modifier = Modifier.padding(start = 1.dp, top = 3.dp)
                        )
                        Text(
                            text = stringResource(R.string.app_name),
                            style = TextStyle(
                                fontFamily = RoyalSerifFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = titleFontSize,
                                lineHeight = titleLineHeight,
                                letterSpacing = 1.5.sp,
                                brush = titleGoldBrush
                            ),
                            maxLines = 1,
                            modifier = Modifier.testTag("cover_game_title")
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 4.dp else 8.dp))

                    Text(
                        text = stringResource(R.string.cover_tagline),
                        color = ParchmentText,
                        fontFamily = RoyalSansFamily,
                        fontSize = if (isCompactHeight) 12.sp else 14.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 14.dp else 20.dp))

                    // Gilded ornamental diamond rule
                    OrnamentalGoldRule(modifier = Modifier.fillMaxWidth(0.78f))

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 16.dp else 24.dp))

                    // Primary Imperial CTA Button ("통치 시작하기")
                    ImperialPrimaryStartButton(
                        label = stringResource(R.string.cover_action_start),
                        sheenProgressState = ctaSheenState,
                        onClick = { onEnterWorld(CoverEntryMode.ROYAL_VILLAGE) },
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .heightIn(min = if (isCompactHeight) 50.dp else 56.dp)
                            .testTag("cover_start_game_button")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Secondary Functional Quick-Entry Actions (Fortress Wall Tour & World Atlas)
                    Row(
                        modifier = Modifier.fillMaxWidth(0.86f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CoverSecondaryActionButton(
                            icon = Icons.Rounded.Shield,
                            label = stringResource(R.string.cover_action_fortress_wall),
                            onClick = { onEnterWorld(CoverEntryMode.FORTRESS_WALL) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cover_fortress_wall_button")
                        )
                        CoverSecondaryActionButton(
                            icon = Icons.Rounded.Public,
                            label = stringResource(R.string.cover_action_world_atlas),
                            onClick = { onEnterWorld(CoverEntryMode.WORLD_ATLAS) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cover_world_atlas_button")
                        )
                    }
                }
            }

            // Bottom-right live world cache readiness badge
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 4.dp, end = 4.dp)
                    .testTag("cover_world_status_badge"),
                shape = RoundedCornerShape(100.dp),
                color = ObsidianDeep.copy(alpha = 0.66f),
                border = BorderStroke(1.dp, ParchmentGold.copy(alpha = 0.36f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .graphicsLayer {
                                alpha = if (worldReady) 1f else pulseAlphaState.value
                            }
                            .clip(CircleShape)
                            .background(if (worldReady) EmeraldProsperity else ParchmentGoldBright)
                    )
                    Text(
                        text = if (worldReady) {
                            stringResource(R.string.cover_status_ready)
                        } else {
                            stringResource(R.string.cover_status_warming)
                        },
                        color = if (worldReady) IvoryText else ParchmentText,
                        fontFamily = RoyalSansFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun RoyalCrownEmblem(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val crownPath = Path().apply {
                moveTo(w * 0.10f, h * 0.78f)
                lineTo(w * 0.04f, h * 0.28f)
                lineTo(w * 0.28f, h * 0.52f)
                lineTo(w * 0.50f, h * 0.12f)
                lineTo(w * 0.72f, h * 0.52f)
                lineTo(w * 0.96f, h * 0.28f)
                lineTo(w * 0.90f, h * 0.78f)
                close()
            }
            val fillBrush = Brush.verticalGradient(listOf(IvoryText, ParchmentGoldBright, ParchmentGold))
            val bandBrush = Brush.horizontalGradient(listOf(ParchmentGold, ParchmentGoldBright, ParchmentGold))
            val outlineStroke = Stroke(width = 1.2.dp.toPx())
            val bandStrokeW = 2.4.dp.toPx()
            val pearlR = 2.2.dp.toPx()
            onDrawBehind {
                drawPath(path = crownPath, brush = fillBrush)
                drawPath(path = crownPath, color = ParchmentGoldDim, style = outlineStroke)
                drawLine(
                    brush = bandBrush,
                    start = Offset(w * 0.09f, h * 0.90f),
                    end = Offset(w * 0.91f, h * 0.90f),
                    strokeWidth = bandStrokeW
                )
                drawCircle(IvoryText, pearlR * 1.15f, Offset(w * 0.50f, h * 0.10f))
                drawCircle(ParchmentGoldBright, pearlR, Offset(w * 0.04f, h * 0.26f))
                drawCircle(ParchmentGoldBright, pearlR, Offset(w * 0.96f, h * 0.26f))
            }
        }
    )
}

@Composable
private fun OrnamentalGoldRule(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(10.dp)
            .drawWithCache {
                val cy = size.height * 0.5f
                val d = 4.dp.toPx()
                val cx = 22.dp.toPx()
                val gap = 4.dp.toPx()
                val strokeW = 1.dp.toPx()
                val fadeBrush = Brush.horizontalGradient(
                    0f to ParchmentGoldBright.copy(alpha = 0.85f),
                    1f to Color.Transparent
                )
                val lineColor = ParchmentGoldBright.copy(alpha = 0.85f)
                val diamond = Path().apply {
                    moveTo(cx, cy - d)
                    lineTo(cx + d, cy)
                    lineTo(cx, cy + d)
                    lineTo(cx - d, cy)
                    close()
                }
                onDrawBehind {
                    drawLine(fadeBrush, Offset(cx + d + gap, cy), Offset(size.width, cy), strokeWidth = strokeW)
                    drawLine(lineColor, Offset(0f, cy), Offset(cx - d - gap, cy), strokeWidth = strokeW)
                    drawPath(diamond, color = ParchmentGoldBright)
                }
            }
    )
}

@Composable
private fun ImperialPrimaryStartButton(
    label: String,
    sheenProgressState: State<Float>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { RoundedCornerShape(14.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    val bgBrush = remember {
        Brush.horizontalGradient(
            0.0f to Color(0xFFB8883B),
            0.45f to ParchmentGoldBright,
            1.0f to ParchmentGold
        )
    }
    val sheenColors = remember {
        listOf(Color.Transparent, IvoryText.copy(alpha = 0.34f), Color.Transparent)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = ObsidianDeep.copy(alpha = 0.25f)),
                onClick = onClick
            )
    ) {
        // Animated subtle specular gold sheen sweeping across button (draw-phase only -> zero recompositions)
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    val rimColor = IvoryText.copy(alpha = 0.55f)
                    val rimStroke = Stroke(width = 1.2.dp.toPx())
                    val rimCorner = CornerRadius(14.dp.toPx())
                    val band = size.width * 0.28f
                    val sheenBrush = Brush.linearGradient(
                        colors = sheenColors,
                        start = Offset(0f, 0f),
                        end = Offset(band * 2f, size.height)
                    )
                    onDrawBehind {
                        val sx = sheenProgressState.value * size.width
                        translate(left = sx - band) {
                            drawRect(
                                brush = sheenBrush,
                                topLeft = Offset.Zero,
                                size = Size(band * 2f, size.height)
                            )
                        }
                        drawRoundRect(
                            color = rimColor,
                            style = rimStroke,
                            cornerRadius = rimCorner
                        )
                    }
                }
        )

        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = ObsidianDeep,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                color = ObsidianDeep,
                fontFamily = RoyalSerifFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.0.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CoverSecondaryActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = ObsidianDeep.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, ParchmentGold.copy(alpha = 0.52f)),
        shadowElevation = 4.dp,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ParchmentGoldBright,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = label,
                color = IvoryText,
                fontFamily = RoyalSansFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
