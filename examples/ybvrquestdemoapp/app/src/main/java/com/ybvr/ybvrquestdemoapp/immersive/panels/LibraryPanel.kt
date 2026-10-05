package com.ybvr.ybvrquestdemoapp.immersive.panels

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import com.meta.spatial.compose.ComposeViewPanelRegistration
import com.meta.spatial.toolkit.DpPerMeterDisplayOptions
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.PanelStyleOptions
import com.meta.spatial.toolkit.QuadShapeOptions
import com.meta.spatial.toolkit.UIPanelSettings
import com.ybvr.ybvrquestdemoapp.R
import com.ybvr.ybvrquestdemoapp.immersive.ImmersiveViewModel
import com.ybvr.ybvrquestdemoapp.screens.contentListScreen.LIBRARY_WIDTH
import com.ybvr.ybvrquestdemoapp.screens.contentListScreen.VideoLibrary
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.ModeSwitch
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcIcon
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PlaybackToggleRow

/**
 * The library as a spatial panel: the same [VideoLibrary] the 2D window shows, at the design's
 * own 1120dp square.
 *
 * An in-process Compose panel ([ComposeViewPanelRegistration]): it runs in the activity's own
 * process and reads [ImmersiveViewModel]'s Compose state directly, with no IPC.
 */
object LibraryPanel {

    /** The design's Video Library frame is 1120×1120dp. */
    private val SIZE_DP = LIBRARY_WIDTH.value
    /** Panel density, as in PremiumMediaSample: the library comes out 1.12m across. */
    const val DP_PER_METER = 1000f
    private val CORNER_RADIUS = 32.dp

    fun registration(
        viewModel: ImmersiveViewModel,
        onViewIn2D: () -> Unit,
    ): PanelRegistration =
        ComposeViewPanelRegistration(
            R.id.LibraryPanel,
            { _, context ->
                ComposeView(context).apply {
                    setContent { Library(viewModel, onViewIn2D) }
                }
            },
            {
                UIPanelSettings(
                    shape = QuadShapeOptions(
                        width = SIZE_DP / DP_PER_METER,
                        height = SIZE_DP / DP_PER_METER,
                    ),
                    display = DpPerMeterDisplayOptions(dpPerMeter = DP_PER_METER),
                    style = PanelStyleOptions(themeResourceId = R.style.PanelAppThemeTransparent),
                )
            },
        )

    @Composable
    private fun Library(viewModel: ImmersiveViewModel, onViewIn2D: () -> Unit) {
        VideoLibrary(
            videos = viewModel.videos,
            onSelect = viewModel::play,
            columns = 2,
            // The panel's transparent theme lets passthrough show through the rounded corners.
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(CORNER_RADIUS)),
            // The mirror of the 2D library's switch: back to the 2D window, on its library.
            overlay = { modifier ->
                PlaybackToggleRow(
                    modifier = modifier,
                    modeSwitch = ModeSwitch("2D", PbcIcon.Screen, onViewIn2D),
                )
            },
        )
    }
}
