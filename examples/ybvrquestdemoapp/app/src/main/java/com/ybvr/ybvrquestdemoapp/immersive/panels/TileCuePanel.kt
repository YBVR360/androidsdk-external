package com.ybvr.ybvrquestdemoapp.immersive.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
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
import kotlin.math.min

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
 *  - **selected** (the camera on the main screen) — a white frame and a pin badge in the
 *    top-left corner, as the design's active miniscreen (Figma node 769:8816).
 *    The frame straddles the video's edge: half of it lies outside, with rounded outer corners,
 *    and half over the video, with rounded inner corners. The video layer is square, so a frame
 *    that only hugged it from outside left its square corners showing inside the curve; laid over
 *    the edge, the frame covers them. The panel is larger than the tile by the outer half on
 *    every side.
 */
object TileCuePanel {

    private const val DP_PER_METER = 1000f

    /**
     * Width of each half of the frame, as a fraction of the tile width: together they make the
     * design's 3dp on a 192dp miniscreen.
     */
    private const val OUTLINE_FRACTION = 1.5f / 192f

    /** Pin badge diameter, inset and glyph, as fractions of the tile width — 32 / 8 / 19.2dp on 192dp. */
    private const val PIN_BADGE_FRACTION = 32f / 192f
    private const val PIN_INSET_FRACTION = 8f / 192f
    private const val PIN_ICON_FRACTION = 19.2f / 192f

    /**
     * The badge never draws larger than half its size on the largest tile — what a layout of four
     * miniscreens or fewer uses ([maxTileWidthM] in [registration]). At the design's proportion it
     * dwarfs the tile in the headset.
     */
    private const val PIN_MAX_SCALE = 0.5f

    /** Outer corner radius, in half-frame widths. The inner corners are concentric with it. */
    private const val CORNER_RADIUS_IN_OUTLINES = 3f

    /** Width of the frame's outer half for a tile [tileWidthM] wide, in meters. */
    fun outlineM(tileWidthM: Float): Float = tileWidthM * OUTLINE_FRACTION

    /**
     * @param tileWidthM / tileHeightM the miniscreen's size; the panel is that plus the frame.
     * @param maxTileWidthM the widest a tile gets beside this main screen, which caps the badge.
     * @param hovered / pressed / selected read on every composition — back them with Compose state.
     */
    fun registration(
        panelId: Int,
        tileWidthM: Float,
        tileHeightM: Float,
        maxTileWidthM: Float,
        hovered: () -> Boolean,
        pressed: () -> Boolean,
        selected: () -> Boolean,
    ): PanelRegistration {
        val outline = outlineM(tileWidthM)
        val widthM = tileWidthM + 2 * outline
        val heightM = tileHeightM + 2 * outline
        val pinScale = min(1f, PIN_MAX_SCALE * maxTileWidthM / tileWidthM)
        return ComposeViewPanelRegistration(
            panelId,
            { _, context ->
                ComposeView(context).apply {
                    setContent {
                        Cue(
                            outlineFraction = outline / widthM,
                            pinScale = pinScale,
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

    /**
     * @param outlineFraction the frame's outer half as a fraction of the panel's width.
     * @param pinScale how much of the design's proportion the badge draws at, at most 1.
     */
    @Composable
    private fun Cue(
        outlineFraction: Float,
        pinScale: Float,
        hovered: Boolean,
        pressed: Boolean,
        selected: Boolean,
    ) {
        val tint = when {
            pressed -> PbcTokens.StatePressed
            hovered -> PbcTokens.StateHover
            else -> Color.Transparent
        }
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val outline = size.width * outlineFraction
                val video = Rect(outline, outline, size.width - outline, size.height - outline)
                if (tint != Color.Transparent) {
                    drawRect(tint, topLeft = video.topLeft, size = Size(video.width, video.height))
                }
                if (selected) {
                    // Outer half outside the video, inner half over it, both rounded and concentric;
                    // the even-odd fill leaves the inside empty and covers the video's corners.
                    val radius = outline * CORNER_RADIUS_IN_OUTLINES
                    val frame = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRoundRect(
                            RoundRect(
                                left = 0f,
                                top = 0f,
                                right = size.width,
                                bottom = size.height,
                                cornerRadius = CornerRadius(radius),
                            )
                        )
                        addRoundRect(
                            RoundRect(
                                rect = video.deflate(outline),
                                cornerRadius = CornerRadius(radius - 2 * outline),
                            )
                        )
                    }
                    drawPath(frame, Color.White)
                }
            }
            if (selected) {
                // Sized from the tile, not the panel, in the design's proportions, then capped.
                val outline = maxWidth * outlineFraction
                val tile = (maxWidth - outline * 2) * pinScale
                val inset = outline * 2 + tile * PIN_INSET_FRACTION
                Box(
                    modifier = Modifier
                        .offset(x = inset, y = inset)
                        .size(tile * PIN_BADGE_FRACTION)
                        .background(Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_pin),
                        contentDescription = "Active camera",
                        tint = Color.Black,
                        modifier = Modifier.size(tile * PIN_ICON_FRACTION),
                    )
                }
            }
        }
    }
}
