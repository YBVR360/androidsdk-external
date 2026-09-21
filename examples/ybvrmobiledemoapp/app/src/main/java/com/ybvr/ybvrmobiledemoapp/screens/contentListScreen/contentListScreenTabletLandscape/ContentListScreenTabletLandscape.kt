package com.ybvr.ybvrmobiledemoapp.screens.contentListScreen.contentListScreenTabletLandscape

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import com.ybvr.ybvrmobiledemoapp.screens.contentListScreen.VideoLibrary
import com.ybvr.ybvrmobiledemoapp.viewmodels.VideoContentViewModel

/**
 * The content selector for tablet (landscape) devices.
 *
 * Two columns, as the design lays them out. The layout itself is [VideoLibrary]; this exists as the per-form-factor seam, so a
 * customer can diverge one device class without touching the others.
 *
 * @param navController navigation controller used to open the player.
 * @param context application context, unused here but kept for parity with the other variants.
 * @param viewModel supplies the catalogue and records the selection.
 */
@Composable
fun ContentListTabletLandscapeContent(
    navController: NavController,
    context: Context,
    viewModel: VideoContentViewModel
) {
    VideoLibrary(navController = navController, viewModel = viewModel, columns = 2)
}
