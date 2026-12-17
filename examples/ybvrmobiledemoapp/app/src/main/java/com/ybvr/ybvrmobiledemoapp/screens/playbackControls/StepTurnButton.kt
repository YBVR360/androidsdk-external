package com.ybvr.ybvrmobiledemoapp.screens.playbackControls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ybvr.ybvrmobiledemoapp.R

/**
 * One of the immersive view's step-turn buttons (Figma node 893:8830 / 893:8833, UX-M9): a
 * translucent pill on the screen edge with a chevron pointing the way the view turns. Disabled,
 * at the edge of a 180° video, the chevron dims to [PbcTokens.StateDisabled] and the button takes
 * no taps, as the bar's disabled buttons do.
 *
 * @param right `true` for the button that turns the view right, on the right edge.
 */
@Composable
fun StepTurnButton(
    right: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(width = BUTTON_W, height = BUTTON_H)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = BG_ALPHA))
            .border(BORDER_W, Color.White.copy(alpha = BORDER_ALPHA), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(
                if (right) R.drawable.ic_chevron_right else R.drawable.ic_chevron_left
            ),
            contentDescription = if (right) "Turn right" else "Turn left",
            tint = if (enabled) Color.White else PbcTokens.StateDisabled,
            modifier = Modifier.size(ICON_SIZE),
        )
    }
}

// ── Layout constants ──────────────────────────────────────────────────────────

private val BUTTON_W = 56.dp
private val BUTTON_H = 120.dp
private val BORDER_W = 2.dp
private val ICON_SIZE = 40.dp
private const val BG_ALPHA = 0.33f
private const val BORDER_ALPHA = 0.12f

@Preview(name = "Step-turn buttons", showBackground = true, backgroundColor = 0xFF4A3B33)
@Composable
private fun StepTurnButtonPreview() {
    Row(Modifier.padding(16.dp)) {
        StepTurnButton(right = false, onClick = {})
        StepTurnButton(
            right = true,
            onClick = {},
            modifier = Modifier.padding(start = 16.dp),
            enabled = false,
        )
    }
}
