package com.ybvr.ybvrmobiledemoapp.screens.playbackControls

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import coil.compose.AsyncImage
import com.ybvr.ybvrmobiledemoapp.R

/**
 * One pin on the camera map, derived from a signaling Point-of-View.
 *
 * @param id the `Camera.id` to switch to when tapped.
 * @param label optional icon text from signaling (e.g. "AUTO"); when null the camera glyph is used.
 * @param x normalized position across the map field, `0` left to `1` right.
 * @param y normalized position down the map field, `0` top to `1` bottom.
 */
data class CameraMapPin(
    val id: Int,
    val label: String? = null,
    val selected: Boolean = false,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
)

/**
 * The camera map: the stream's viewpoints laid out on their real positions.
 *
 * A rounded card holding the map field and one pin per viewpoint, placed at its real signaling
 * position. When the stream has a control room, a Multiview field beside it holds one pin that
 * enters the room, as in the Quest app. Tapping a pin invokes [onSelect] with that camera's id.
 *
 * The map field shows the [posterUrl] from the stream's `MapPresentation` when there is one, over
 * a drawn grid that stays as the fallback if the poster is absent or fails to load. The grid is
 * drawn rather than imported: it is plain ruled lines, and drawing them scales cleanly to any
 * field size instead of pinning the card to one raster's dimensions.
 *
 * @param multiviewPin the control room's entry point, or `null` when the stream has none — the
 *   card is then the narrower single-field variant.
 */
@Composable
fun CameraMapMobile(
    pins: List<CameraMapPin>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    posterUrl: String? = null,
    multiviewPin: CameraMapPin? = null,
) {
    val cardWidth = if (multiviewPin != null) CARD_W_WITH_MULTIVIEW else CARD_W
    Box(
        modifier = modifier
            .size(width = cardWidth.dp, height = CARD_H.dp)
            .clip(RoundedCornerShape(CARD_RADIUS))
            .background(PbcTokens.BackgroundLvl1),
    ) {
        // Immersive views field.
        MapField(
            widthDp = FIELD_W,
            modifier = Modifier.offset(x = FIELD_LEFT.dp, y = FIELD_TOP.dp),
        ) {
            if (posterUrl != null) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Caption("IMMERSIVE VIEWS", x = FIELD_LEFT, width = FIELD_W)

        // Pins, positioned so the head of the marker sits on the point. The offset is clamped so
        // an edge viewpoint still draws whole inside the field rather than being cut by the
        // card's corner — signaling regularly puts a camera right at the boundary.
        pins.forEach { pin ->
            val px = FIELD_LEFT + pin.x.coerceIn(0f, 1f) * FIELD_W
            val py = FIELD_TOP + pin.y.coerceIn(0f, 1f) * FIELD_H
            val ox = (px - PIN_HEAD_CX).coerceIn(0f, FIELD_LEFT + FIELD_W - PIN_W)
            val oy = (py - PIN_HEAD_CY).coerceIn(0f, CARD_H - PIN_H)
            CameraPin(
                selected = pin.selected,
                icon = PbcIcon.Camera,
                label = pin.label,
                onClick = { onSelect(pin.id) },
                modifier = Modifier.offset(x = ox.dp, y = oy.dp),
            )
        }

        if (multiviewPin != null) {
            MapField(
                widthDp = MULTIVIEW_W,
                modifier = Modifier.offset(x = MULTIVIEW_LEFT.dp, y = FIELD_TOP.dp),
            )
            Caption("MULTIVIEW", x = MULTIVIEW_LEFT, width = MULTIVIEW_W)
            // A control room has no place on the field; its one pin sits in the middle.
            CameraPin(
                selected = multiviewPin.selected,
                icon = PbcIcon.Multiview,
                label = null,
                onClick = { onSelect(multiviewPin.id) },
                modifier = Modifier.offset(
                    x = (MULTIVIEW_LEFT + MULTIVIEW_W / 2f - PIN_HEAD_CX).dp,
                    y = (FIELD_TOP + FIELD_H / 2f - PIN_HEAD_CY).dp,
                ),
            )
        }
    }
}

/** A map field: the drawn grid inside a stroked, rounded frame, with optional [content] above. */
@Composable
private fun MapField(
    widthDp: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {},
) {
    val shape = RoundedCornerShape(FIELD_RADIUS)
    Box(
        modifier = modifier
            .size(width = widthDp.dp, height = FIELD_H.dp)
            .clip(shape)
            .border(1.dp, PbcTokens.PrimaryStroke, shape),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val step = GRID_STEP.dp.toPx()
            val stroke = 1.dp.toPx()
            val lineColor = PbcTokens.PrimaryStroke.copy(alpha = GRID_ALPHA)
            var x = step
            while (x < size.width) {
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), stroke)
                x += step
            }
            var y = step
            while (y < size.height) {
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), stroke)
                y += step
            }
        }
        content()
    }
}

/** A field's caption, in the band beneath it. */
@Composable
private fun Caption(text: String, x: Float, width: Float) {
    Text(
        text = text,
        style = PbcMapCaption,
        color = PbcTokens.BodyOnBackground,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .offset(x = x.dp, y = (FIELD_TOP + FIELD_H).dp)
            .width(width.dp)
            .height(CAPTION_H.dp)
            .padding(top = CAPTION_PADDING_TOP.dp),
    )
}

/**
 * A single map pin: the teardrop marker with a circular glyph well punched through it.
 *
 * Both states share one drawable — the exported marker is a single even-odd ring, so selection is
 * a tint change rather than a second asset. A selected camera pin also swaps its glyph for the
 * live variant, which carries its own red record dot and so must not be tinted.
 *
 * A press lays the design's 32% white state overlay on the marker itself, as the Figma
 * `Camera PIN` pressing state does, instead of the default ripple's square (UX-M11).
 */
@Composable
private fun CameraPin(
    selected: Boolean,
    icon: PbcIcon,
    label: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    Box(
        modifier = modifier
            .size(width = PIN_W.dp, height = PIN_H.dp)
            .clickable(interactionSource = interactions, indication = null, onClick = onClick),
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_camera_pin),
            contentDescription = null,
            tint = if (selected) PbcTokens.PrimaryActive else PbcTokens.BackgroundLvl3,
            modifier = Modifier.fillMaxSize(),
        )
        if (pressed) {
            Icon(
                painter = painterResource(id = R.drawable.ic_camera_pin),
                contentDescription = null,
                tint = PbcTokens.StatePressed,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .offset(x = WELL_INSET.dp, y = WELL_INSET.dp)
                .size(WELL_SIZE.dp)
                .clip(CircleShape)
                .background(PbcTokens.BackgroundLvl1),
            contentAlignment = Alignment.Center,
        ) {
            if (label != null) {
                Text(
                    text = label,
                    color = PbcTokens.TitleOnBackground,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            } else {
                PbcIconImage(
                    icon = if (selected && icon == PbcIcon.Camera) PbcIcon.CameraLive else icon,
                    tint = PbcTokens.TitleOnBackground,
                )
            }
        }
    }
}

// ── Layout constants ──────────────────────────────────────────────────────────

private const val CARD_W = 320f
private const val CARD_W_WITH_MULTIVIEW = 470f
private const val CARD_H = 198f
private val CARD_RADIUS = 32.dp
private const val FIELD_W = 280f
private const val FIELD_H = 138f
private const val FIELD_LEFT = 20f
private const val FIELD_TOP = 20f
private val FIELD_RADIUS = 16.dp
private const val CAPTION_H = 40f
private const val CAPTION_PADDING_TOP = 10f

// The Multiview field, as in the Quest app's map: 130dp wide, 20dp right of the immersive one.
private const val MULTIVIEW_LEFT = 320f
private const val MULTIVIEW_W = 130f

// Pin marker, from the exported asset's own dimensions.
private const val PIN_W = 46.3156f
private const val PIN_H = 59.8908f
/** Centre of the marker's circular head — where the point actually is. */
private const val PIN_HEAD_CX = 23.1578f
private const val PIN_HEAD_CY = 23.0073f
/** The glyph well punched through the marker head. */
private const val WELL_INSET = 3.99f
private const val WELL_SIZE = 38.33f

// Fallback grid drawn behind the MapPresentation poster.
private const val GRID_STEP = 26f
private const val GRID_ALPHA = 0.45f

@Preview(name = "Camera map", showBackground = true, backgroundColor = 0xFF2F2A26)
@Composable
private fun CameraMapMobilePreview() {
    Box(Modifier.padding(16.dp)) {
        CameraMapMobile(
            pins = listOf(
                CameraMapPin(id = 1, x = 0.17f, y = 0.10f),
                CameraMapPin(id = 2, x = 0.50f, y = 0.62f),
                CameraMapPin(id = 3, x = 0.83f, y = 0.32f, selected = true),
            ),
            onSelect = {},
        )
    }
}

@Preview(name = "Camera map — labels and edges", showBackground = true, backgroundColor = 0xFF2F2A26)
@Composable
private fun CameraMapMobileEdgePreview() {
    Box(Modifier.padding(16.dp)) {
        CameraMapMobile(
            pins = listOf(
                CameraMapPin(id = 1, label = "AUTO", x = 0f, y = 0f),
                CameraMapPin(id = 2, x = 1f, y = 1f),
                CameraMapPin(id = 3, label = "360", x = 0.5f, y = 0.5f, selected = true),
            ),
            onSelect = {},
        )
    }
}
