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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meta.spatial.compose.ComposeViewPanelRegistration
import com.meta.spatial.toolkit.DpPerMeterDisplayOptions
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.PanelStyleOptions
import com.meta.spatial.toolkit.QuadShapeOptions
import com.meta.spatial.toolkit.UIPanelSettings
import com.ybvr.ybvrquestdemoapp.R
import com.ybvr.ybvrquestdemoapp.immersive.ImmersiveViewModel
import com.ybvr.ybvrquestdemoapp.ui.theme.Roboto

/**
 * Subtitles for the immersive scene.
 *
 * In the 2D window `YbVideoView` draws cues itself; a compositor layer has no such overlay, so the
 * cue text comes from `YbVideo.addSubtitleListener` (see [ImmersiveViewModel.captionText]) and is
 * drawn here, on its own panel so it stays up while the controls hide. Not in the design: plain
 * white text on a translucent black box, the conventional subtitle treatment.
 */
object CaptionPanel {

    private const val WIDTH_DP = 1400f
    private const val HEIGHT_DP = 300f
    private const val DP_PER_METER = LibraryPanel.DP_PER_METER

    /**
     * Physical height of the panel. The text is drawn at its bottom edge, so the host places the
     * panel by where that edge should be.
     */
    const val HEIGHT_M = HEIGHT_DP / DP_PER_METER

    fun registration(viewModel: ImmersiveViewModel): PanelRegistration =
        ComposeViewPanelRegistration(
            R.id.CaptionPanel,
            { _, context ->
                ComposeView(context).apply { setContent { Caption(viewModel.captionText) } }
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
    private fun Caption(text: String) {
        if (text.isEmpty()) return
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Text(
                text = text,
                style = CaptionStyle,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            )
        }
    }

    /** Sized to read at ~2m: 44dp at 1000dp/m is a 44mm cap-to-descender line, about 1.3°. */
    private val CaptionStyle = TextStyle(
        fontFamily = Roboto,
        fontWeight = FontWeight.Medium,
        fontSize = 44.sp,
        lineHeight = 56.sp,
    )
}
