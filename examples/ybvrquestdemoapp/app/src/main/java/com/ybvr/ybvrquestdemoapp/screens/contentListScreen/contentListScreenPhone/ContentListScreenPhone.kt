package com.ybvr.ybvrquestdemoapp.screens.contentListScreen.contentListScreenPhone

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import com.ybvr.ybvrquestdemoapp.screens.contentListScreen.LibraryContent
import com.ybvr.ybvrquestdemoapp.viewmodels.VideoContentViewModel

/**
 * The content selector for phone devices — on Quest, a 2D window sized like one.
 *
 * One column. The layout itself is [LibraryContent]; this exists as the per-form-factor seam, so a
 * customer can diverge one device class without touching the others.
 *
 * @param navController navigation controller used to open the player.
 * @param context the activity, which the switch to the immersive scene launches from.
 * @param viewModel supplies the catalogue and records the selection.
 */
@Composable
fun ContentListPhoneContent(
    navController: NavController,
    context: Context,
    viewModel: VideoContentViewModel
) {
    LibraryContent(navController = navController, context = context, viewModel = viewModel, columns = 1)
}
