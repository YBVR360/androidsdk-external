package com.ybvr.ybvrquestdemoapp.screens.playbackControls

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Makes an element clickable with the design's interaction states: a white 12% overlay while
 * hovered ([PbcTokens.StateHover]) and 32% while pressed ([PbcTokens.StatePressed]).
 *
 * On Quest the hover state carries real weight — the controller ray is a hovering pointer, so the
 * overlay is how the viewer sees what the ray is on before pulling the trigger. The ripple is
 * dropped in favour of these overlays, which is what the design specifies.
 *
 * The overlay is drawn over whatever fill the element already has, so apply this after the
 * element's own background and clip.
 */
fun Modifier.pbcClickable(
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    onClick: () -> Unit,
): Modifier = composed {
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val pressed by interactions.collectIsPressedAsState()
    val overlay = when {
        !enabled -> Color.Transparent
        pressed -> PbcTokens.StatePressed
        hovered -> PbcTokens.StateHover
        else -> Color.Transparent
    }
    this
        .clip(shape)
        .background(overlay, shape)
        .clickable(
            interactionSource = interactions,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
}

/**
 * The design's `Button_Icon`: a 40dp circular target holding a 24dp glyph.
 *
 * [selected] fills the circle with [PbcTokens.PrimaryActive] and darkens the glyph — the state a
 * button takes while the popover or menu it opens is showing. Disabled dims the glyph to
 * [PbcTokens.StateDisabled] and stops taking clicks; an icon button has no resting fill to dim, so
 * the dimming goes on the content.
 */
@Composable
fun PbcButtonIcon(
    icon: PbcIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
) {
    Box(
        modifier = modifier
            .size(BUTTON_SIZE)
            .clip(CircleShape)
            .background(if (selected) PbcTokens.PrimaryActive else Color.Transparent)
            .pbcClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        PbcIconImage(
            icon = icon,
            tint = when {
                !enabled -> PbcTokens.StateDisabled
                selected -> PbcTokens.TitleOnPrimary
                else -> PbcTokens.TitleOnBackground
            },
        )
    }
}

private val BUTTON_SIZE = 40.dp
