package com.ybvr.ybvrquestdemoapp.screens.contentListScreen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ybvr.ybvrquestdemoapp.data.Video
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcDisplay
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcDisplaySubtitle
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcTokens

/**
 * The content selector (Figma `Video Library`, Meta Quest section): a titled grid of [VideoCard]s.
 *
 * Takes the list and a selection callback rather than a `NavController`, so the same composable
 * serves the 2D window — where selecting navigates to the player — and the immersive library
 * panel, where it opens a compositor stage instead.
 *
 * @param columns how many cards sit side by side.
 * @param overlay drawn over the top-right corner of the library; the 2D side puts its switch to
 *   the immersive scene there.
 */
@Composable
fun VideoLibrary(
    videos: List<Video>,
    onSelect: (Video) -> Unit,
    columns: Int,
    modifier: Modifier = Modifier,
    overlay: @Composable (Modifier) -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PbcTokens.BackgroundLvl1),
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(
                start = GRID_INSET,
                end = GRID_INSET,
                // Room for the fade to sit over empty space rather than over a card edge.
                bottom = GRID_INSET + FADE_HEIGHT,
            ),
            horizontalArrangement = Arrangement.spacedBy(GRID_GAP),
            verticalArrangement = Arrangement.spacedBy(GRID_GAP),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { LibraryHeader() }

            items(videos) { video ->
                VideoCard(video = video, onClick = { onSelect(video) })
            }
        }

        // The design's scroll gradient: fades the last row out so a scrolled list does not end on
        // a hard cut.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(FADE_HEIGHT)
                .background(Brush.verticalGradient(listOf(Color.Transparent, FADE_COLOR)))
        )

        overlay(Modifier.align(Alignment.TopEnd).padding(OVERLAY_INSET))
    }
}

/** Title and strapline, spanning the full width above the grid. */
@Composable
private fun LibraryHeader() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = HEADER_TOP_PADDING, bottom = HEADER_BOTTOM_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(HEADER_GAP),
    ) {
        Text(
            text = "Video Library",
            style = PbcDisplay,
            color = PbcTokens.TitleOnBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Select an experience to watch",
            style = PbcDisplaySubtitle,
            color = PbcTokens.TitleOnBackground,
            textAlign = TextAlign.Center,
        )
    }
}

// ── Layout constants (Figma Video Library, Meta Quest) ────────────────────────

/** Natural width of the library panel in the design. */
val LIBRARY_WIDTH = 1120.dp
private val GRID_INSET = 32.dp
private val GRID_GAP = 24.dp
private val OVERLAY_INSET = 24.dp
private val FADE_HEIGHT = 65.dp
/** Black at the gradient's 80% opacity, cut off where the 65dp band ends its 88dp ramp. */
private val FADE_COLOR = Color.Black.copy(alpha = 0.8f * 65f / 88.36f)
// Title centred 68dp down, strapline 121.5dp down, grid starting at 179dp — as designed.
private val HEADER_TOP_PADDING = 40.dp
private val HEADER_GAP = 4.dp
private val HEADER_BOTTOM_PADDING = 15.dp
