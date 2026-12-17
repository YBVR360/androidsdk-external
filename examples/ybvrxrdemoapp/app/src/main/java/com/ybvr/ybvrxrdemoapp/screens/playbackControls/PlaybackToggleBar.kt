package com.ybvr.ybvrxrdemoapp.screens.playbackControls

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ybvr.ybvrxrdemoapp.R

/**
 * The toggle bar shown above the [PlaybackControlsPanel] (Figma node 84:7952).
 *
 * A fully-rounded pill container holding the Camera-Map button, shown when the stream publishes
 * Points-of-View.
 */
@Composable
fun PlaybackToggleBar(
    modifier: Modifier = Modifier,
    showCameraMap: Boolean = true,
    cameraMapSelected: Boolean = false,
    onCameraMap: () -> Unit = {},
) {
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(PbcTokens.SurfaceContainerLow)
            // A tap between or around the chips must not hide the controls.
            .absorbTaps()
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showCameraMap) {
            ToggleChip(
                label = "Camera Map",
                iconRes = R.drawable.ic_map_pin,
                selected = cameraMapSelected,
                onClick = onCameraMap,
            )
        }
    }
}

/** A single pill button in the toggle bar (Button_Toggle). Filled when selected, outlined otherwise. */
@Composable
private fun ToggleChip(
    label: String,
    iconRes: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val shape = RoundedCornerShape(999.dp)
    val content = if (selected) PbcTokens.OnPrimary else PbcTokens.OnSurface
    val base = modifier
        .height(40.dp)
        .clip(shape)
        .background(if (selected) PbcTokens.Primary else Color.Transparent)
    val bordered =
        if (selected) base
        else base.border(BorderStroke(1.dp, PbcTokens.InversePrimary), shape)

    Row(
        modifier = bordered
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(24.dp),
        )
        Text(text = label, style = PbcLabelLarge, color = content)
    }
}
