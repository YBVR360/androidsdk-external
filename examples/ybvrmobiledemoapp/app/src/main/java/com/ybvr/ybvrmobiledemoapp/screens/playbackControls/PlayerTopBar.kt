package com.ybvr.ybvrmobiledemoapp.screens.playbackControls

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Icon
import com.ybvr.ybvrmobiledemoapp.R

/**
 * The player's top overlay: a gradient scrim carrying the back control and the titles.
 *
 * A back affordance, the video title, and the **active camera name** beneath it. The scrim keeps
 * the text legible against arbitrary video.
 *
 * @param cameraName the active camera's name, e.g. "Flat Camera" / "360 camera". Hidden when null
 *   — a stream with no signaling has no camera to name.
 */
@Composable
fun PlayerTopBar(
    title: String,
    cameraName: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(SCRIM_HEIGHT)
            .background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.72f),
                    0.6f to Color.Black.copy(alpha = 0.32f),
                    1f to Color.Transparent,
                )
            ),
    ) {
        Row(
            modifier = Modifier.padding(CONTENT_INSET),
            horizontalArrangement = Arrangement.spacedBy(CONTENT_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(BACK_SIZE)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                // Drawn larger than the 24dp icon default so it reads at arm's length; the 64dp
                // box remains the tap target.
                Icon(
                    painter = painterResource(id = R.drawable.ic_back),
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(BACK_GLYPH),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(TEXT_GAP)) {
                Text(
                    text = title,
                    style = PbcTitleLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (cameraName != null) {
                    Text(
                        text = cameraName,
                        style = PbcTitleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// ── Layout constants ──────────────────────────────────────────────────────────

private val SCRIM_HEIGHT = 168.dp
private val CONTENT_INSET = 28.dp
private val CONTENT_GAP = 8.dp
private val BACK_SIZE = 64.dp
private val BACK_GLYPH = 32.dp
private val TEXT_GAP = 6.dp

@Preview(name = "Top bar", showBackground = true, backgroundColor = 0xFF4A3B33, widthDp = 1024, heightDp = 200)
@Composable
private fun PlayerTopBarPreview() {
    PlayerTopBar(title = "Video Title", cameraName = "Flat Camera", onBack = {})
}

@Preview(name = "Top bar — no camera", showBackground = true, backgroundColor = 0xFF4A3B33, widthDp = 1024, heightDp = 200)
@Composable
private fun PlayerTopBarNoCameraPreview() {
    PlayerTopBar(title = "BBB flat NS", cameraName = null, onBack = {})
}
