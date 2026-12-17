package com.ybvr.ybvrxrdemoapp.screens.playbackControls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

private val VideoBackdrop = Brush.verticalGradient(
    listOf(Color(0xFF2A2320), Color(0xFF14100E))
)
private val PlaceholderColor = Color(0xFF3A2F2A)

/** A 16:9 mock stage: a video backdrop with the control cluster laid over it, lower-centered. */
@Composable
private fun MockStage(
    modifier: Modifier = Modifier,
    background: @Composable BoxScope.() -> Unit = {},
    cluster: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(VideoBackdrop),
    ) {
        background()
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 40.dp),
        ) { cluster() }
    }
}

// BoxScope alias so the slot lambdas can use align().
private typealias BoxScope = androidx.compose.foundation.layout.BoxScope

/**
 * Multiview + Immersive variant: control-room layout (main screen + 4 miniscreens) with the
 * Camera-Map button above the control panel.
 */
@Composable
fun MultiviewImmersiveScreen(modifier: Modifier = Modifier) {
    MockStage(
        modifier = modifier,
        background = { ControlRoomBackground() },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PlaybackToggleBar(showCameraMap = true)
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
            PlaybackControlsPanel()
        }
    }
}

/**
 * Only Immersive variant: single immersive video with a Camera-Map button and the camera-map
 * popup above the control panel.
 */
@Composable
fun OnlyImmersiveScreen(modifier: Modifier = Modifier) {
    MockStage(modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PlaybackToggleBar(
                showCameraMap = true,
                cameraMapSelected = true,
            )
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
            PlaybackControlsPanel(
                showVolumeSlider = false,
                languages = listOf("en", "es", "it"),
                selectedLanguage = "en",
            )
            // Camera-map popup sits below the control window (Figma node 122:12367).
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
            CameraMapPopup(
                pins = listOf(
                    CameraMapPin(0, label = "AUTO", x = 0.16f, y = 0.12f),
                    CameraMapPin(1, x = 0.46f, y = 0.06f),
                    CameraMapPin(2, selected = true, x = 0.76f, y = 0.06f),
                ),
                onSelect = {},
            )
        }
    }
}

/** Only Multiview variant: control-room layout with just the immersive control panel. */
@Composable
fun OnlyMultiviewScreen(modifier: Modifier = Modifier) {
    MockStage(
        modifier = modifier,
        background = { ControlRoomBackground() },
    ) {
        PlaybackControlsPanel(showVolumeSlider = false)
    }
}

/** The control-room backdrop: a large main screen with two miniscreens on each side. */
@Composable
private fun BoxScope.ControlRoomBackground() {
    // Main screen.
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .padding(top = 24.dp)
            .fillMaxWidth(0.44f)
            .aspectRatio(824f / 448f)
            .clip(RoundedCornerShape(16.dp))
            .background(PlaceholderColor)
    )
    // Left miniscreens.
    Column(
        modifier = Modifier
            .align(Alignment.CenterStart)
            .padding(start = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MiniScreen(); MiniScreen()
    }
    // Right miniscreens.
    Column(
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .padding(end = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MiniScreen(); MiniScreen()
    }
}

@Composable
private fun MiniScreen() {
    Box(
        Modifier
            .width(150.dp)
            .aspectRatio(356f / 194f)
            .clip(RoundedCornerShape(10.dp))
            .background(PlaceholderColor)
    )
}

// ─── Previews ────────────────────────────────────────────────────────────────

@Preview(name = "Panel only", widthDp = 680, backgroundColor = 0xFF14100E, showBackground = true)
@Composable
private fun PreviewPanel() {
    Box(Modifier.padding(20.dp)) { PlaybackControlsPanel() }
}

@Preview(name = "Panel — live, no timeshift", widthDp = 680, backgroundColor = 0xFF14100E, showBackground = true)
@Composable
private fun PreviewPanelLiveEdgeOnly() {
    Box(Modifier.padding(20.dp)) {
        PlaybackControlsPanel(showVolumeSlider = false, isPlaying = true, isLive = true)
    }
}

@Preview(name = "Panel — live, timeshift, behind the edge", widthDp = 680, backgroundColor = 0xFF14100E, showBackground = true)
@Composable
private fun PreviewPanelLiveTimeshift() {
    Box(Modifier.padding(20.dp)) {
        PlaybackControlsPanel(
            showVolumeSlider = false, isPlaying = true, currentTime = "12:23", progress = 0.8f,
            isLive = true, timeshiftAllowed = true, atLiveEdge = false,
        )
    }
}

@Preview(name = "Panel — continuous live, timeshift", widthDp = 680, backgroundColor = 0xFF14100E, showBackground = true)
@Composable
private fun PreviewPanelContinuousLive() {
    Box(Modifier.padding(20.dp)) {
        PlaybackControlsPanel(
            showVolumeSlider = false, isPlaying = true, progress = 0.999f,
            isLive = true, timeshiftAllowed = true, isContinuousLive = true,
        )
    }
}

@Preview(name = "Toggle bar", widthDp = 680, backgroundColor = 0xFF14100E, showBackground = true)
@Composable
private fun PreviewToggleBar() {
    Box(Modifier.padding(20.dp)) { PlaybackToggleBar() }
}

@Preview(name = "Camera map", widthDp = 400, backgroundColor = 0xFF14100E, showBackground = true)
@Composable
private fun PreviewCameraMap() {
    Box(Modifier.padding(20.dp)) { CameraMapPopup(
                pins = listOf(
                    CameraMapPin(0, label = "AUTO", x = 0.16f, y = 0.12f),
                    CameraMapPin(1, x = 0.46f, y = 0.06f),
                    CameraMapPin(2, selected = true, x = 0.76f, y = 0.06f),
                ),
                onSelect = {},
            ) }
}

@Preview(name = "Multiview + Immersive", widthDp = 960)
@Composable
private fun PreviewMultiviewImmersive() {
    MultiviewImmersiveScreen()
}

@Preview(name = "Only Immersive", widthDp = 960)
@Composable
private fun PreviewOnlyImmersive() {
    OnlyImmersiveScreen()
}

@Preview(name = "Only Multiview", widthDp = 960)
@Composable
private fun PreviewOnlyMultiview() {
    OnlyMultiviewScreen()
}
