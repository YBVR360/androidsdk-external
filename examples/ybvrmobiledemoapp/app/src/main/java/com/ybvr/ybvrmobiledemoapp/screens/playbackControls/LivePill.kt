package com.ybvr.ybvrmobiledemoapp.screens.playbackControls

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * The live indicator, shown in place of the total-time label on a live stream.
 *
 * The dot is red while playback sits at the live edge and grey once it falls behind, which doubles
 * as the affordance: a grey pill is tappable and returns to the edge. On a stream without timeshift
 * there is nowhere else to be, so the pill is always red and inert.
 *
 * The dot is drawn rather than loaded from a drawable — it is a plain filled circle, so drawing it
 * costs nothing and lets the two states be a colour swap rather than two assets.
 *
 * @param atLiveEdge whether playback is currently at the live edge.
 * @param onGoLive invoked when a pill that is behind the edge is tapped. Only reachable when
 *   [canGoLive] is true.
 * @param canGoLive whether returning to the live edge is possible at all — false for a stream
 *   without timeshift, which makes the pill a status indicator rather than a control.
 */
@Composable
fun LivePill(
    atLiveEdge: Boolean,
    onGoLive: () -> Unit,
    modifier: Modifier = Modifier,
    canGoLive: Boolean = false,
) {
    val interactive = canGoLive && !atLiveEdge
    Row(
        modifier = modifier
            .height(PILL_HEIGHT)
            .clip(RoundedCornerShape(PILL_RADIUS))
            .let { if (interactive) it.clickable(onClick = onGoLive) else it }
            .padding(horizontal = PILL_PADDING_H, vertical = PILL_PADDING_V),
        horizontalArrangement = Arrangement.spacedBy(CONTENT_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(DOT_SIZE)
                .clip(CircleShape)
                .background(
                    if (atLiveEdge) PbcTokens.SemanticLive else PbcTokens.SemanticLiveOff
                )
        )
        Text("LIVE", style = PbcLabelLarge, color = PbcTokens.TitleOnBackground)
    }
}

// ── Layout constants ──────────────────────────────────────────────────────────

private val PILL_HEIGHT = 28.dp
private val PILL_RADIUS = 99.dp
private val PILL_PADDING_H = 10.dp
private val PILL_PADDING_V = 4.dp
private val CONTENT_GAP = 8.dp
private val DOT_SIZE = 14.dp

@Preview(name = "Live pill — at edge", showBackground = true, backgroundColor = 0xFF1D1B20)
@Composable
private fun LivePillAtEdgePreview() {
    Box(Modifier.padding(12.dp)) { LivePill(atLiveEdge = true, onGoLive = {}) }
}

@Preview(name = "Live pill — behind edge", showBackground = true, backgroundColor = 0xFF1D1B20)
@Composable
private fun LivePillBehindPreview() {
    Box(Modifier.padding(12.dp)) {
        LivePill(atLiveEdge = false, onGoLive = {}, canGoLive = true)
    }
}
