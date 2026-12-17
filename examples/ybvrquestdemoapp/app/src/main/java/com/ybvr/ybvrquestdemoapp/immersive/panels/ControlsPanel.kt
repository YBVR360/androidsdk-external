package com.ybvr.ybvrquestdemoapp.immersive.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import com.meta.spatial.compose.ComposeViewPanelRegistration
import com.meta.spatial.core.Vector2
import com.meta.spatial.toolkit.DpPerMeterDisplayOptions
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.PanelStyleOptions
import com.meta.spatial.toolkit.QuadShapeOptions
import com.meta.spatial.toolkit.UIPanelSettings
import com.ybvr.ybvrquestdemoapp.R
import com.ybvr.ybvrquestdemoapp.immersive.ImmersiveViewModel
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.MENU_WIDTH
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PANEL_WIDTH
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcIcon
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcLabelLarge
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcTokens
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.ToggleAction
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.keepControlsAlive
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PlaybackToggleRow
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PlaybackControlsStack
import com.ybvr.ybvrquestdemoapp.screens.rememberPlaybackState
import com.ybvr.ybvrquestdemoapp.screens.toUi

/**
 * The playback controls: the [PlaybackControlsStack] on a spatial panel below the video, reading
 * [rememberPlaybackState].
 *
 * The panel is sized for the stack at its fullest — the language menu out to the right, the camera
 * map below. The stack's top edge is pinned [STACK_TOP_DP] below the panel's, so opening the map or
 * the volume popover grows it downward only and the toggle row and control panel never move.
 * Nothing is drawn in the rest of the panel; the transparent theme lets passthrough and the video
 * show through.
 */
object ControlsPanel {

    /** Room for the panel with a menu either side of it (the stack stays centred). */
    private val WIDTH_DP = PANEL_WIDTH.value + 2 * (MENU_WIDTH.value + 8f)
    /** Toggle row + panel + volume popover + camera map, with a little slack. */
    private const val HEIGHT_DP = 600f
    const val DP_PER_METER = LibraryPanel.DP_PER_METER

    /** Physical size of the panel, for placing it. */
    val HEIGHT_M = HEIGHT_DP / DP_PER_METER

    /**
     * Where the stack's top edge sits, below the panel's. Fixed, so the stack only ever grows
     * downward: toggle row, panel, then the camera map (56 + 8 + 208 + 12 + 198dp) fit below it.
     */
    private const val STACK_TOP_DP = 16f

    /** [STACK_TOP_DP] in metres: what the host offsets the panel by to put the stack's top edge. */
    const val STACK_TOP_M = STACK_TOP_DP / DP_PER_METER

    /**
     * Where on the panel, in dp from its top-left corner, a ray hit at [uv] — the hit's texture
     * coordinate, which the Spatial SDK maps to panel pixels the same way (top-left origin).
     */
    fun pointDp(uv: Vector2): Offset = Offset(uv.x * WIDTH_DP, uv.y * HEIGHT_DP)

    private fun Rect.toDp(density: Float) =
        Rect(left / density, top / density, right / density, bottom / density)

    fun registration(viewModel: ImmersiveViewModel): PanelRegistration =
        ComposeViewPanelRegistration(
            R.id.ControlsPanel,
            { _, context ->
                ComposeView(context).apply { setContent { Controls(viewModel) } }
            },
            {
                UIPanelSettings(
                    shape = QuadShapeOptions(
                        width = WIDTH_DP / DP_PER_METER,
                        height = HEIGHT_DP / DP_PER_METER,
                    ),
                    display = DpPerMeterDisplayOptions(dpPerMeter = DP_PER_METER),
                    style = PanelStyleOptions(themeResourceId = R.style.PanelAppThemeTransparent),
                )
            },
        )

    @Composable
    private fun Controls(viewModel: ImmersiveViewModel) {
        val video = viewModel.nowPlaying
        // Observed whether or not the controls are showing, so they come back up current.
        val state = rememberPlaybackState(viewModel.handle, video, viewModel.usesSignaling)
        if (!viewModel.controls.visible) return
        val handle = viewModel.handle
        if (handle == null) {
            // Opening, or failed to: say which, and offer the way back.
            OpeningStatus(viewModel.status, onBack = viewModel::stop)
            return
        }

        val density = LocalDensity.current.density
        val ui = state.toUi(
            handle = handle,
            title = video?.name ?: "Video",
            onBack = viewModel::stop,
            keepAlive = viewModel.controls::keepAlive,
        )
        PlaybackControlsStack(
            ui = ui,
            cameraPins = state.cameraPins,
            multiviewPin = state.multiviewPin,
            mapPosterUrl = state.mapPosterUrl,
            // Available inside a control room too: its Multiview field marks the room, and its
            // immersive pins are the way back out of it.
            hasCameraMap = state.hasCameraMap,
            cameraMapOpen = viewModel.controls.cameraMapOpen,
            onCameraMapOpenChange = { viewModel.controls.cameraMapOpen = it },
            onSelectCamera = viewModel::switchToCamera,
            onInteract = viewModel.controls::keepAlive,
            stackAlignment = Alignment.TopCenter,
            // The panel holds nothing but the stack, so its whole area is the root to watch.
            modifier = Modifier
                .fillMaxSize()
                .keepControlsAlive(viewModel.controls::keepAlive)
                .padding(top = STACK_TOP_DP.dp),
            // In dp on the panel: the captions stay above the stack, and a ray on neither the stack
            // nor a menu is off the controls.
            onStackPlaced = { bounds -> viewModel.onControlsStackPlaced(bounds.toDp(density)) },
            onMenuPlaced = { bounds -> viewModel.onControlsMenuPlaced(bounds?.toDp(density)) },
            menu = { viewModel.controls.openMenu },
            onMenuChange = { viewModel.controls.openMenu = it },
        )
    }

    /** A spinner — or the error, once there is one — above a Back switch, where the stack goes. */
    @Composable
    private fun OpeningStatus(status: String?, onBack: () -> Unit) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(PbcTokens.BackgroundLvl1)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (status == null || status.startsWith("Opening")) {
                    CircularProgressIndicator(color = PbcTokens.PrimaryActive)
                }
                if (status != null) {
                    Text(status, style = PbcLabelLarge, color = PbcTokens.TitleOnBackground)
                }
                PlaybackToggleRow(action = ToggleAction("Back", PbcIcon.Back, onBack))
            }
        }
    }
}
