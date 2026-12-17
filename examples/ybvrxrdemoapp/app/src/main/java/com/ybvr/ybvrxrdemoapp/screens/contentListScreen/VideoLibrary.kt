package com.ybvr.ybvrxrdemoapp.screens.contentListScreen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ybvr.ybvrxrdemoapp.R
import com.ybvr.ybvrxrdemoapp.data.Video
import com.ybvr.ybvrxrdemoapp.screens.playbackControls.PbcTokens
import com.ybvr.ybvrxrdemoapp.ui.theme.Montserrat
import com.ybvr.ybvrxrdemoapp.ui.theme.Roboto

// Montserrat/Display/Display Bold, at the 50sp the library title overrides it to.
private val LibraryTitle = TextStyle(
    fontFamily = Montserrat, fontWeight = FontWeight.ExtraBold,
    fontSize = 50.sp, lineHeight = 56.sp, letterSpacing = 2.sp,
)
private val LibrarySubtitle = TextStyle(
    fontFamily = Montserrat, fontWeight = FontWeight.SemiBold,
    fontSize = 27.5.sp, lineHeight = 36.7.sp, letterSpacing = 0.825.sp,
)
// M3 headline/large (card title) and headline/small-emphasized (LIVE NOW tag).
private val HeadlineLarge = TextStyle(
    fontFamily = Roboto, fontWeight = FontWeight.Normal,
    fontSize = 32.sp, lineHeight = 40.sp,
)
private val HeadlineSmallEmphasized = TextStyle(
    fontFamily = Roboto, fontWeight = FontWeight.Medium,
    fontSize = 24.sp, lineHeight = 32.sp,
)

// Video card state layers (Figma 537:4833 / 537:4834): white over the lvl-2 card background.
private const val CARD_HOVER_ALPHA = 0.12f
private const val CARD_PRESSED_ALPHA = 0.32f

private const val GRID_GAP = 24f
private const val SCROLL_GRADIENT_H = 65f

/**
 * The video library (Figma 537:4913): a heading over a two-column grid of [videos], with a
 * gradient at the bottom edge hinting that the grid scrolls. Tapping a card calls [onSelect].
 */
@Composable
fun VideoLibrary(
    videos: List<Video>,
    onSelect: (Video) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PbcTokens.SurfaceContainerLow),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // The heading sits 34dp further in than the grid, as in the design.
            Column(
                modifier = Modifier.padding(start = 66.dp, end = 66.dp, top = 56.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Text("Experience Showcase", style = LibraryTitle, color = PbcTokens.OnSurface)
                Text(
                    "Tap any video to explore different viewing modes",
                    style = LibrarySubtitle,
                    color = PbcTokens.OnSurface,
                    modifier = Modifier.alpha(0.7f),
                )
            }
            // Two-column grid built from rows rather than a LazyVerticalGrid so both cards in a
            // row stretch to the taller one (a live card next to an on-demand one), as designed.
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                // Bottom padding lets the last row scroll clear of the gradient.
                contentPadding = PaddingValues(start = 32.dp, end = 32.dp, bottom = (SCROLL_GRADIENT_H + GRID_GAP).dp),
                verticalArrangement = Arrangement.spacedBy(GRID_GAP.dp),
            ) {
                items(videos.chunked(2)) { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(GRID_GAP.dp),
                    ) {
                        row.forEach { video ->
                            VideoCard(
                                video = video,
                                onClick = { onSelect(video) },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                        // Odd count: keep the last card at column width.
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        Image(
            painter = painterResource(R.drawable.library_scroll_gradient),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(SCROLL_GRADIENT_H.dp),
        )
    }
}

/**
 * One library entry. An on-demand video shows the title alone (Figma 537:4832); a live one adds a
 * "LIVE NOW" tag above it (537:4835) and uses the design's tighter padding. Library tags were
 * dropped (UX-M12), so no card carries a content-type tag. Hover and press lighten the card with
 * a white layer.
 */
@Composable
private fun VideoCard(video: Video, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val stateAlpha = when {
        pressed -> CARD_PRESSED_ALPHA
        hovered -> CARD_HOVER_ALPHA
        else -> 0f
    }
    val live = video.isLive == true
    Column(
        modifier = modifier
            .heightIn(min = if (live) 272.dp else 220.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(PbcTokens.SurfaceContainerHigh)
            .background(Color.White.copy(alpha = stateAlpha))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .then(
                if (live) Modifier.padding(start = 24.dp, end = 16.dp, top = 24.dp, bottom = 24.dp)
                else Modifier.padding(start = 32.dp, end = 24.dp, top = 32.dp, bottom = 32.dp)
            ),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (live) LiveTag()
        Text(
            text = video.name ?: "",
            style = HeadlineLarge,
            color = PbcTokens.OnSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/** The "LIVE NOW" tag (Figma I537:4835;2041:6748): red dot and dark label on a light chip. */
@Composable
private fun LiveTag() {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(PbcTokens.OnSurface)
            .padding(horizontal = 15.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_live_dot),
            contentDescription = null,
            modifier = Modifier.size(21.4.dp),
        )
        Text("LIVE NOW", style = HeadlineSmallEmphasized, color = PbcTokens.SurfaceContainerLow)
    }
}
