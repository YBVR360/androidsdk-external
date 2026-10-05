package com.ybvr.ybvrquestdemoapp.immersive.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.platform.ComposeView
import com.meta.spatial.compose.ComposeViewPanelRegistration
import com.meta.spatial.runtime.PanelShapeLayerBlendType
import com.meta.spatial.toolkit.DpPerMeterDisplayOptions
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.PanelRenderMode
import com.meta.spatial.toolkit.PanelStyleOptions
import com.meta.spatial.toolkit.QuadShapeOptions
import com.meta.spatial.toolkit.UIPanelRenderOptions
import com.meta.spatial.toolkit.UIPanelSettings
import com.ybvr.ybvrquestdemoapp.R
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcTokens

/**
 * The hover / pressed / selected cue drawn over a control-room miniscreen.
 *
 * A miniscreen is a media layer, and a media layer only ever shows the frames its producer writes
 * — there is nothing to draw a cue into. So the cue is a UI panel of its own, laid over the tile:
 * compositor layers stack by zIndex, and a UI panel's default 0 is above the video layers' -1. It
 * is drawn with `ALPHA_BLEND`, because the hover and pressed tints are translucent and the default
 * `MASKED` blend keeps or discards each pixel whole.
 *
 * The cue panel takes no input — its entity is created with `MeshCollision.NoCollision` — so the
 * controller ray passes through it to the miniscreen underneath, whose `InputListener` reports the
 * hover and press states this draws.
 *
 * What it draws:
 *  - **hover / pressed** — the design's white 12% / 32% state overlay, over exactly the video;
 *  - **selected** (the camera on the main screen) — a `PrimaryActive` frame *around* the video.
 *    The frame's outer corners are rounded and its inner edge hugs the tile, because the video
 *    layer itself is square: an outline drawn over the tile with rounded corners would leave the
 *    video's corners showing past the curve. The panel is therefore larger than the tile by the
 *    frame's width on every side.
 */
object TileCuePanel {

    private const val DP_PER_METER = 1000f

    /** Frame thickness, as a fraction of the tile width — the 2D drawer's 2dp on 192dp. */
    private const val OUTLINE_FRACTION = 2f / 192f

    /**
     * Outer corner radius, in frame thicknesses. The square inner corner stays covered while the
     * radius is under t / (1 − 1/√2) ≈ 3.4t; 3 leaves a little margin.
     */
    private const val CORNER_RADIUS_IN_OUTLINES = 3f

    /** Width of the selected frame for a tile [tileWidthM] wide, in meters. */
    fun outlineM(tileWidthM: Float): Float = tileWidthM * OUTLINE_FRACTION

    /**
     * @param tileWidthM / tileHeightM the miniscreen's size; the panel is that plus the frame.
     * @param hovered / pressed / selected read on every composition — back them with Compose state.
     */
    fun registration(
        panelId: Int,
        tileWidthM: Float,
        tileHeightM: Float,
        hovered: () -> Boolean,
        pressed: () -> Boolean,
        selected: () -> Boolean,
    ): PanelRegistration {
        val outline = outlineM(tileWidthM)
        val widthM = tileWidthM + 2 * outline
        val heightM = tileHeightM + 2 * outline
        return ComposeViewPanelRegistration(
            panelId,
            { _, context ->
                ComposeView(context).apply {
                    setContent {
                        Cue(
                            outlineFraction = outline / widthM,
                            hovered = hovered(),
                            pressed = pressed(),
                            selected = selected(),
                        )
                    }
                }
            },
            {
                UIPanelSettings(
                    shape = QuadShapeOptions(width = widthM, height = heightM),
                    display = DpPerMeterDisplayOptions(dpPerMeter = DP_PER_METER),
                    rendering = UIPanelRenderOptions(
                        PanelRenderMode.Layer(layerBlendType = PanelShapeLayerBlendType.ALPHA_BLEND)
                    ),
                    style = PanelStyleOptions(themeResourceId = R.style.PanelAppThemeTransparent),
                )
            },
        )
    }

    /** @param outlineFraction the frame's width as a fraction of the panel's width. */
    @Composable
    private fun Cue(outlineFraction: Float, hovered: Boolean, pressed: Boolean, selected: Boolean) {
        val tint = when {
            pressed -> PbcTokens.StatePressed
            hovered -> PbcTokens.StateHover
            else -> Color.Transparent
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val outline = size.width * outlineFraction
            val video = Rect(outline, outline, size.width - outline, size.height - outline)
            if (tint != Color.Transparent) {
                drawRect(tint, topLeft = video.topLeft, size = Size(video.width, video.height))
            }
            if (selected) {
                // Rounded outside, square inside: the even-odd fill leaves the video rect empty.
                val frame = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRoundRect(
                        RoundRect(
                            left = 0f,
                            top = 0f,
                            right = size.width,
                            bottom = size.height,
                            cornerRadius = CornerRadius(outline * CORNER_RADIUS_IN_OUTLINES),
                        )
                    )
                    addRect(video)
                }
                drawPath(frame, PbcTokens.PrimaryActive)
            }
        }
    }
}
