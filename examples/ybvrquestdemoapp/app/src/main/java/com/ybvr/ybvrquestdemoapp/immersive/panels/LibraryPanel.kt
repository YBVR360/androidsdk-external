package com.ybvr.ybvrquestdemoapp.immersive.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcLabelLarge
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcTokens

/**
 * The library as a spatial panel: the [VideoLibrary] at the design's own 1120dp square.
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

    fun registration(viewModel: ImmersiveViewModel): PanelRegistration =
        ComposeViewPanelRegistration(
            R.id.LibraryPanel,
            { _, context ->
                ComposeView(context).apply {
                    setContent { Library(viewModel) }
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
    private fun Library(viewModel: ImmersiveViewModel) {
        Box(Modifier.fillMaxSize()) {
            VideoLibrary(
                videos = viewModel.videos,
                onSelect = viewModel::play,
                columns = 2,
                // The panel's transparent theme lets passthrough show through the rounded corners.
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(CORNER_RADIUS)),
            )
            // Why the video the viewer picked closed.
            viewModel.notice?.let { Notice(it, Modifier.align(Alignment.BottomCenter)) }
        }
    }

    @Composable
    private fun Notice(text: String, modifier: Modifier) {
        Text(
            text,
            style = PbcLabelLarge,
            color = PbcTokens.OnSurface,
            modifier = modifier
                .padding(bottom = 48.dp)
                .background(PbcTokens.ToastBackground, RoundedCornerShape(8.dp))
                .padding(horizontal = 24.dp, vertical = 16.dp),
        )
    }
}
