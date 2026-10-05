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
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import com.meta.spatial.compose.ComposeViewPanelRegistration
import com.meta.spatial.toolkit.DpPerMeterDisplayOptions
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.PanelStyleOptions
import com.meta.spatial.toolkit.QuadShapeOptions
import com.meta.spatial.toolkit.UIPanelSettings
import com.ybvr.ybvrquestdemoapp.R
import com.ybvr.ybvrquestdemoapp.immersive.ImmersiveViewModel
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.MENU_WIDTH
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.ModeSwitch
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PANEL_WIDTH
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcIcon
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcLabelLarge
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcTokens
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PlaybackToggleRow
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PlaybackControlsStack
import com.ybvr.ybvrquestdemoapp.screens.rememberPlaybackState
import com.ybvr.ybvrquestdemoapp.screens.toUi

/**
 * The immersive playback controls: the same [PlaybackControlsStack] the 2D player draws over its
 * video, on a spatial panel below it, reading the same [rememberPlaybackState].
 *
 * The panel is sized for the stack at its fullest — the language menu out to the right, the camera
 * map below — with the stack centred in it, so that opening the map or the volume popover grows
 * the stack evenly up and down and the controls stay centred where they were. Nothing is drawn in
 * the rest of the panel; the transparent theme lets passthrough and the video show through.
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
     * Height of the stack at rest — the toggle row (56dp) above the panel (208dp), 8dp apart. The
     * stack is centred in the panel, so this is what the host offsets the panel by to put the
     * resting stack's top edge where it wants it.
     */
    val RESTING_STACK_HEIGHT_M = (56f + 8f + 208f) / DP_PER_METER

    fun registration(viewModel: ImmersiveViewModel, onViewIn2D: () -> Unit): PanelRegistration =
        ComposeViewPanelRegistration(
            R.id.ControlsPanel,
            { _, context ->
                ComposeView(context).apply { setContent { Controls(viewModel, onViewIn2D) } }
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
    private fun Controls(viewModel: ImmersiveViewModel, onViewIn2D: () -> Unit) {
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
            onSwitchMode = onViewIn2D,
            keepAlive = viewModel.controls::keepAlive,
        )
        PlaybackControlsStack(
            ui = ui,
            cameraPins = state.cameraPins,
            multiviewPin = state.multiviewPin,
            mapPosterUrl = state.mapPosterUrl,
            // Available inside a control room too, as in the 2D player: its Multiview field marks
            // the room, and its immersive pins are the way back out of it.
            hasCameraMap = state.hasCameraMap,
            // Every immersive staging can be re-placed in front of the viewer.
            showRecenter = true,
            onRecenter = viewModel::recenter,
            modeSwitch = ModeSwitch("2D", PbcIcon.Screen, ui.onSwitchMode),
            onSelectCamera = viewModel::switchToCamera,
            onInteract = viewModel.controls::keepAlive,
            stackAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize(),
            // The stack's top edge, in dp below the panel's — the immersive captions stay above it.
            onStackPlaced = { bounds -> viewModel.onControlsStackTop(bounds.top / density) },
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
                PlaybackToggleRow(modeSwitch = ModeSwitch("Back", PbcIcon.Back, onBack))
            }
        }
    }
}
