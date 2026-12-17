package com.ybvr.ybvrmobiledemoapp.screens.playbackControls

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ybvr.ybvrmobiledemoapp.R

/**
 * The YBVR playback-control icon set, committed as 24dp vector drawables.
 *
 * Every glyph is authored white on a transparent 24x24 viewport, so [Icon]'s `tint` recolours it —
 * except [CameraLive], whose record dot is a fixed `#FF1405` and must be drawn untinted (pass
 * `tint = Color.Unspecified`). [isMultiColor] says which.
 *
 * The drawables are generated; do not hand-edit them. Regenerate with `tools/svg2vd.py`.
 */
enum class PbcIcon(@param:DrawableRes val res: Int) {
    Back(R.drawable.ic_back),
    Play(R.drawable.ic_play),
    Pause(R.drawable.ic_pause),
    Backward10(R.drawable.ic_backward_10),
    Forward10(R.drawable.ic_forward_10),
    VolumeOn(R.drawable.ic_volume_on),
    VolumeOff(R.drawable.ic_volume_off),
    ClosedCaptions(R.drawable.ic_closed_captions),
    ClosedCaptionsFilled(R.drawable.ic_closed_captions_filled),
    Globe(R.drawable.ic_globe),
    Multiview(R.drawable.ic_multiview),
    SidePanelOpen(R.drawable.ic_side_panel_open),
    SidePanelClose(R.drawable.ic_side_panel_close),
    Immersive(R.drawable.ic_immersive),
    Screen(R.drawable.ic_screen),
    Location(R.drawable.ic_location),
    CameraLocation(R.drawable.ic_camera_location),
    Check(R.drawable.ic_check),
    Camera(R.drawable.ic_camera),
    CameraLive(R.drawable.ic_camera_live),
    Recenter(R.drawable.ic_recenter),
    Loading(R.drawable.ic_loading);

    /** `true` when the glyph carries a colour of its own that a tint would destroy. */
    val isMultiColor: Boolean get() = this == CameraLive
}

/**
 * Draws [icon] at its natural 24dp size, tinted [tint] unless the glyph is multi-colour.
 */
@Composable
fun PbcIconImage(
    icon: PbcIcon,
    modifier: Modifier = Modifier,
    tint: Color = PbcTokens.TitleOnBackground,
) {
    Icon(
        painter = painterResource(id = icon.res),
        contentDescription = icon.name,
        tint = if (icon.isMultiColor) Color.Unspecified else tint,
        modifier = modifier.size(24.dp),
    )
}

/**
 * Preview grid of the whole set. Every glyph renders at 24dp, and `CameraLive` keeps its red
 * record dot while the rest take the tint.
 */
@Preview(name = "Icon atlas", showBackground = true, backgroundColor = 0xFF1D1B20, widthDp = 380)
@Composable
private fun PbcIconGalleryPreview() {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 84.dp),
        modifier = Modifier.background(PbcTokens.BackgroundLvl1).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(PbcIcon.entries) { icon ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PbcIconImage(icon)
                Text(
                    text = icon.name,
                    style = PbcLabelLarge,
                    color = PbcTokens.BodyOnBackground,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
