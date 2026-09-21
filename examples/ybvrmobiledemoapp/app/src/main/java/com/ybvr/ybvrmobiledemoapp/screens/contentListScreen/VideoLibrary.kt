package com.ybvr.ybvrmobiledemoapp.screens.contentListScreen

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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.ybvr.ybvrmobiledemoapp.data.Video
import com.ybvr.ybvrmobiledemoapp.navigation.AppScreens
import com.ybvr.ybvrmobiledemoapp.screens.contentListScreen.contentListScreenPhone.TopBar
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.PbcTokens
import com.ybvr.ybvrmobiledemoapp.ui.theme.Generic700
import com.ybvr.ybvrmobiledemoapp.ui.theme.Roboto
import com.ybvr.ybvrmobiledemoapp.viewmodels.VideoContentViewModel

/**
 * The content selector: a titled grid of [VideoCard]s.
 *
 * The three form-factor entry points differ only in how many columns they ask for, so the layout
 * lives here rather than being repeated in each.
 *
 * @param columns how many cards sit side by side. One on a phone, two on a tablet.
 */
@Composable
fun VideoLibrary(
    navController: NavController,
    viewModel: VideoContentViewModel,
    columns: Int,
    modifier: Modifier = Modifier,
) {
    val videos: List<Video> = viewModel.listOfVideos

    Scaffold(topBar = { TopBar(navController, 1, 0, AppScreens.ContentListScreen.route) }) { padding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Generic700)
                .padding(top = padding.calculateTopPadding()),
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(
                    start = GRID_INSET,
                    end = GRID_INSET,
                    top = GRID_INSET,
                    // Room for the fade to sit over empty space rather than over a card edge.
                    bottom = GRID_INSET + FADE_HEIGHT,
                ),
                horizontalArrangement = Arrangement.spacedBy(GRID_GAP),
                verticalArrangement = Arrangement.spacedBy(GRID_GAP),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) { LibraryHeader() }

                items(videos) { video ->
                    VideoCard(
                        video = video,
                        onClick = {
                            viewModel.setVideoContent(video)
                            navController.navigate(AppScreens.VideoPlayerScreen.route)
                        },
                    )
                }
            }

            // Fades the last row into the background so a scrolled list does not end on a hard cut.
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(FADE_HEIGHT)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Generic700)))
            )
        }
    }
}

/** Title and strapline, spanning the full width above the grid. */
@Composable
private fun LibraryHeader() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = HEADER_BOTTOM_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(HEADER_GAP),
    ) {
        Text(
            text = "Video Library",
            style = LibraryTitle,
            color = PbcTokens.TitleOnBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Select an experience to watch",
            style = LibrarySubtitle,
            color = PbcTokens.BodyOnBackground,
            textAlign = TextAlign.Center,
        )
    }
}

// ── Layout constants ──────────────────────────────────────────────────────────

private val GRID_INSET = 16.dp
private val GRID_GAP = 16.dp
private val FADE_HEIGHT = 48.dp
private val HEADER_GAP = 4.dp
private val HEADER_BOTTOM_PADDING = 8.dp

/** Roboto Bold 28/36 — stepped down from the design's 40sp library title. */
private val LibraryTitle = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Bold,
    fontSize = 28.sp,
    lineHeight = 36.sp,
)

private val LibrarySubtitle = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.1.sp,
)
