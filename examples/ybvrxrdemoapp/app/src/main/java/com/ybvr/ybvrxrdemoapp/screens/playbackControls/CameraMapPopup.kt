package com.ybvr.ybvrxrdemoapp.screens.playbackControls

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Teardrop map-pin outline: a circular head with a pointed tail. */
private val PinShape: Shape = GenericShape { size, _ ->
    val w = size.width
    val head = w // circular head diameter == width
    addOval(androidx.compose.ui.geometry.Rect(0f, 0f, head, head))
    moveTo(w * 0.22f, head * 0.82f)
    lineTo(w / 2f, size.height)
    lineTo(w * 0.78f, head * 0.82f)
    close()
}

/**
 * One pin on the camera map, from a signaling Point-of-View.
 * @param id cameraId to switch to. @param label icon text (e.g. "AUTO"); null → camera glyph.
 * @param x,y normalized position within the map field, in [0, 1].
 */
data class CameraMapPin(
    val id: Int,
    val label: String? = null,
    val selected: Boolean = false,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
)

// Card / field geometry (Figma node 122:12367).
private const val CARD_W = 320f
private const val CARD_H = 178f
private const val FIELD_W = 280f
private const val FIELD_H = 138f
private val FIELD_LEFT = (CARD_W - FIELD_W) / 2f  // 20
private val FIELD_TOP = (CARD_H - FIELD_H) / 2f   // 20

// Pin marker geometry: a PIN_HEAD-wide circular head at the top of a PIN_W×PIN_H box, tail below.
private const val PIN_W = 48f
private const val PIN_H = 62f
private const val PIN_HEAD = 44f

/**
 * The camera-map popup with pins (Figma node 122:12367).
 *
 * A rounded card with the signaling map field — the [posterUrl] backdrop from MapPresentation if
 * present, otherwise a drawn grid — and a pin per Point-of-View placed at its real normalized
 * position. The selected camera is highlighted (primary color + live/record dot). Tapping a pin
 * invokes [onSelect] with that camera's id.
 */
@Composable
fun CameraMapPopup(
    pins: List<CameraMapPin>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    posterUrl: String? = null,
) {
    // Outer container is NOT clipped, so an edge pin (e.g. a bottom-left camera) draws fully
    // instead of being cut by the card's rounded corner. The rounded surface is a separate
    // clipped layer beneath.
    Box(modifier = modifier.size(width = CARD_W.dp, height = CARD_H.dp)) {
        Box(
            Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(32.dp))
                .background(PbcTokens.SurfaceContainerLow)
        )
        // Map field (122:12387): a drawn grid, with the MapPresentation poster layered over it
        // when available (the grid remains a fallback if the poster can't load).
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(width = FIELD_W.dp, height = FIELD_H.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, PbcTokens.InversePrimary, RoundedCornerShape(16.dp)),
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val step = 26.dp.toPx()
                val stroke = 1.dp.toPx()
                val lineColor = PbcTokens.InversePrimary.copy(alpha = 0.45f)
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
            if (posterUrl != null) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = "Camera map",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Pins placed at their signaling positions (head centered on the point). The top-left
        // offset is clamped so the whole PIN_W×PIN_H marker stays inside the card rectangle —
        // otherwise an edge camera (e.g. the bottom-right 360°) renders partly off-card.
        pins.forEach { pin ->
            val px = FIELD_LEFT + pin.x.coerceIn(0f, 1f) * FIELD_W
            val py = FIELD_TOP + pin.y.coerceIn(0f, 1f) * FIELD_H
            val ox = (px - PIN_W / 2f).coerceIn(0f, CARD_W - PIN_W)
            val oy = (py - PIN_HEAD / 2f).coerceIn(0f, CARD_H - PIN_H)
            MapPin(
                selected = pin.selected,
                label = pin.label,
                onClick = { onSelect(pin.id) },
                modifier = Modifier.offset(x = ox.dp, y = oy.dp),
            )
        }
    }
}

/**
 * A single camera pin. Shows either an [label] (e.g. "AUTO") or a camera glyph; the selected pin
 * is highlighted in the primary color and carries a live/record dot.
 *
 * Hover and press tint the teardrop marker itself, as the mobile and Quest pins do. The default
 * ripple would fill the pin's whole rectangular box instead, showing a square around the pin.
 */
@Composable
private fun MapPin(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val markerColor = if (selected) PbcTokens.Primary else PbcTokens.SecondaryContainer
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val pressed by interactions.collectIsPressedAsState()
    val stateAlpha = when {
        pressed -> PRESSED_ALPHA
        hovered -> HOVER_ALPHA
        else -> 0f
    }
    Box(
        modifier = modifier
            .size(width = PIN_W.dp, height = PIN_H.dp)
            .clickable(interactionSource = interactions, indication = null, onClick = onClick),
    ) {
        // Teardrop marker, with the hover / press layer clipped to the same shape.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .size(PIN_HEAD.dp)
                .clip(PinShape)
                .background(markerColor)
                .background(PbcTokens.OnSurface.copy(alpha = stateAlpha))
        )
        // Inner icon frame.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = 5.dp)
                .size(34.dp)
                .clip(CircleShape)
                .background(PbcTokens.PinFrameBackground),
            contentAlignment = Alignment.Center,
        ) {
            if (label != null) {
                Text(
                    text = label,
                    color = PbcTokens.OnSurface,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Videocam,
                    contentDescription = "Camera",
                    tint = PbcTokens.OnSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        // Live/record dot on the selected pin.
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = 12.dp, y = 2.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(PbcTokens.RecordDot)
            )
        }
    }
}
