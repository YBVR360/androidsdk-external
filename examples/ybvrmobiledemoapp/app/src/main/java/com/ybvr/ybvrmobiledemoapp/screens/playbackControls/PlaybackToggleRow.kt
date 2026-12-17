package com.ybvr.ybvrmobiledemoapp.screens.playbackControls

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * The pill of mode toggles that sits above the control bar.
 *
 * Two toggles: **Camera Map**, which reveals the viewpoint map, and **Recenter**, which returns the
 * immersive view to centre. Each is hidden when the stream has nothing for it to do, and the row
 * disappears entirely when neither applies — a flat single-camera clip shows no pill at all.
 * Recenter is disabled while the view is already centred ([recenterEnabled]).
 */
@Composable
fun PlaybackToggleRow(
    modifier: Modifier = Modifier,
    showCameraMap: Boolean = false,
    cameraMapSelected: Boolean = false,
    onCameraMap: () -> Unit = {},
    showRecenter: Boolean = false,
    recenterEnabled: Boolean = true,
    onRecenter: () -> Unit = {},
) {
    if (!showCameraMap && !showRecenter) return

    Row(
        modifier = modifier
            .height(ROW_HEIGHT)
            .clip(RoundedCornerShape(ROW_RADIUS))
            .background(PbcTokens.BackgroundLvl1)
            .padding(ROW_PADDING),
        horizontalArrangement = Arrangement.spacedBy(TOGGLE_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showCameraMap) {
            Toggle(
                label = "Camera Map",
                icon = PbcIcon.CameraLocation,
                selected = cameraMapSelected,
                onClick = onCameraMap,
            )
        }
        if (showRecenter) {
            // Recenter is a momentary action, not a mode, so it never renders as selected.
            Toggle(
                label = "Recenter",
                icon = PbcIcon.Recenter,
                selected = false,
                enabled = recenterEnabled,
                onClick = onRecenter,
            )
        }
    }
}

/**
 * One toggle chip. Selected is a filled surface with dark text; unselected is an outline with
 * light text. Disabled dims the outline and content to [PbcTokens.StateDisabled] and stops taking
 * taps, as the bar's icon buttons do.
 */
@Composable
private fun Toggle(
    label: String,
    icon: PbcIcon,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(TOGGLE_RADIUS)
    Row(
        modifier = Modifier
            .height(TOGGLE_HEIGHT)
            .clip(shape)
            .then(
                if (selected) Modifier.background(PbcTokens.PrimaryActive)
                else Modifier.border(
                    BorderStroke(1.dp, if (enabled) PbcTokens.PrimaryStroke else PbcTokens.StateDisabled),
                    shape,
                )
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = TOGGLE_PADDING_H, vertical = TOGGLE_PADDING_V),
        horizontalArrangement = Arrangement.spacedBy(CONTENT_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val contentColor = when {
            !enabled -> PbcTokens.StateDisabled
            selected -> PbcTokens.TitleOnPrimary
            else -> PbcTokens.TitleOnBackground
        }
        PbcIconImage(icon, tint = contentColor)
        Text(label, style = PbcLabelLarge, color = contentColor)
    }
}

// ── Layout constants ──────────────────────────────────────────────────────────

private val ROW_HEIGHT = 44.dp
private val ROW_PADDING = 6.dp
private val ROW_RADIUS = 99.dp
private val TOGGLE_GAP = 8.dp
private val TOGGLE_HEIGHT = 32.dp
private val TOGGLE_RADIUS = 999.dp
private val TOGGLE_PADDING_H = 16.dp
private val TOGGLE_PADDING_V = 8.dp
private val CONTENT_GAP = 8.dp

@Preview(name = "Toggle row", showBackground = true, backgroundColor = 0xFF2F2A26)
@Composable
private fun PlaybackToggleRowPreview() {
    Box(Modifier.padding(16.dp)) {
        PlaybackToggleRow(
            showCameraMap = true,
            cameraMapSelected = true,
            showRecenter = true,
        )
    }
}

@Preview(name = "Toggle row — recenter only", showBackground = true, backgroundColor = 0xFF2F2A26)
@Composable
private fun PlaybackToggleRowRecenterOnlyPreview() {
    Box(Modifier.padding(16.dp)) {
        PlaybackToggleRow(showRecenter = true, recenterEnabled = false)
    }
}
