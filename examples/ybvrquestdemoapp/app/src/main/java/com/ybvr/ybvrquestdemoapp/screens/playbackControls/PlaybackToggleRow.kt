package com.ybvr.ybvrquestdemoapp.screens.playbackControls

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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

/** A momentary toggle-row entry beside Camera Map, such as the opening screen's Back. */
data class ToggleAction(val label: String, val icon: PbcIcon, val onClick: () -> Unit)

/**
 * The pill of toggles that sits above the control panel (Figma `Action Bar`).
 *
 * **Camera Map** reveals the viewpoint map, and is hidden when the stream has only one viewpoint.
 * [action], when given, follows it. The row disappears when neither applies. There is no Recenter
 * chip: the controller's system recenter re-places the scene.
 */
@Composable
fun PlaybackToggleRow(
    modifier: Modifier = Modifier,
    showCameraMap: Boolean = false,
    cameraMapSelected: Boolean = false,
    onCameraMap: () -> Unit = {},
    action: ToggleAction? = null,
) {
    if (!showCameraMap && action == null) return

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
        if (action != null) {
            Toggle(
                label = action.label,
                icon = action.icon,
                selected = false,
                onClick = action.onClick,
            )
        }
    }
}

/**
 * One toggle chip. Selected is a filled surface with dark text; unselected is an outline with
 * light text — the only two states, plus the hover/pressed overlays on top.
 */
@Composable
private fun Toggle(
    label: String,
    icon: PbcIcon,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(TOGGLE_RADIUS)
    Row(
        modifier = Modifier
            .height(TOGGLE_HEIGHT)
            .clip(shape)
            .then(
                if (selected) Modifier.background(PbcTokens.PrimaryActive)
                else Modifier.border(BorderStroke(1.dp, PbcTokens.PrimaryStroke), shape)
            )
            .pbcClickable(shape = shape, onClick = onClick)
            .padding(horizontal = TOGGLE_PADDING_H, vertical = TOGGLE_PADDING_V),
        horizontalArrangement = Arrangement.spacedBy(CONTENT_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val contentColor =
            if (selected) PbcTokens.TitleOnPrimary else PbcTokens.TitleOnBackground
        PbcIconImage(icon, tint = contentColor)
        Text(label, style = PbcLabelLarge, color = contentColor)
    }
}

// ── Layout constants (Figma Action Bar, Meta Quest) ───────────────────────────

private val ROW_PADDING = 8.dp
private val TOGGLE_HEIGHT = 40.dp
private val ROW_HEIGHT = TOGGLE_HEIGHT + ROW_PADDING * 2
private val ROW_RADIUS = 99.dp
private val TOGGLE_GAP = 8.dp
private val TOGGLE_RADIUS = 999.dp
private val TOGGLE_PADDING_H = 16.dp
private val TOGGLE_PADDING_V = 8.dp
private val CONTENT_GAP = 8.dp

@Preview(name = "Toggle row", showBackground = true, backgroundColor = 0xFF444444)
@Composable
private fun PlaybackToggleRowPreview() {
    Box(Modifier.padding(16.dp)) {
        PlaybackToggleRow(
            showCameraMap = true,
            cameraMapSelected = true,
        )
    }
}

@Preview(name = "Toggle row — unselected map", showBackground = true, backgroundColor = 0xFF444444)
@Composable
private fun PlaybackToggleRowUnselectedPreview() {
    Box(Modifier.padding(16.dp)) {
        PlaybackToggleRow(showCameraMap = true)
    }
}
