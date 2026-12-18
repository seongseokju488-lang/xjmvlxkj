package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.anno3d.Anno3DSceneView
import com.example.anno3d.AnnoRenderer
import com.example.anno3d.AnnoTerrain
import com.example.ui.theme.WeightOfTheCrownTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            WeightOfTheCrownTheme {
                AnnoDioramaScreen()
            }
        }
    }
}

@Composable
private fun AnnoDioramaScreen() {
    val renderer = remember { AnnoRenderer() }
    var activePresetId by remember { mutableStateOf("world") }

    Box(modifier = Modifier.fillMaxSize()) {
        // 100% Full-Screen Live 3D Multi-Continent Medieval World
        Anno3DSceneView(
            renderer = renderer,
            modifier = Modifier
                .fillMaxSize()
                .testTag("anno_3d_scene")
        )

        // Sleek floating Continent Quick-Travel Strip at top (respecting safeDrawing & 48dp touch targets)
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnnoTerrain.CONTINENT_PRESETS.forEach { preset ->
                val selected = activePresetId == preset.id
                Surface(
                    onClick = {
                        activePresetId = preset.id
                        renderer.flyToPreset(preset)
                    },
                    shape = RoundedCornerShape(24.dp),
                    color = if (selected) Color(0xE83D2F1C) else Color(0xBF181816),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) Color(0xFFE6C27A) else Color(0x889C8354)
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_continent_${preset.id}")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.labelKo,
                            color = if (selected) Color(0xFFF9E5B4) else Color(0xFFD8D0BE),
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Unobtrusive floating camera controls in bottom-right corner (48dp touch targets)
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CameraControlButton(
                testTag = "btn_zoom_in",
                onClick = { renderer.zoomByScale(1.25f) }
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "확대", tint = Color(0xFFE6D5A8), modifier = Modifier.size(22.dp))
            }
            CameraControlButton(
                testTag = "btn_zoom_out",
                onClick = { renderer.zoomByScale(0.78f) }
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "축소", tint = Color(0xFFE6D5A8), modifier = Modifier.size(22.dp))
            }
            CameraControlButton(
                testTag = "btn_world_overview",
                onClick = {
                    activePresetId = "world"
                    renderer.flyToWorldOverview()
                }
            ) {
                Icon(Icons.Rounded.Public, contentDescription = "세계 전경", tint = Color(0xFFE6D5A8), modifier = Modifier.size(22.dp))
            }
            CameraControlButton(
                testTag = "btn_reset_camera",
                onClick = {
                    activePresetId = "heartland"
                    renderer.resetCameraToReferenceView()
                }
            ) {
                Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "중앙 왕국", tint = Color(0xFFE6D5A8), modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun CameraControlButton(
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color(0xCC181816),
        border = BorderStroke(1.dp, Color(0xAA9C8354))
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag)
        ) {
            icon()
        }
    }
}
