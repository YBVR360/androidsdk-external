package com.ybvr.ybvrquestdemoapp.screens.contentListScreen

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import com.ybvr.ybvrquestdemoapp.hybrid.launchImmersive
import com.ybvr.ybvrquestdemoapp.navigation.AppScreens
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.ModeSwitch
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcIcon
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PlaybackToggleRow
import com.ybvr.ybvrquestdemoapp.viewmodels.VideoContentViewModel

/**
 * The 2D library, wired to this window: selecting a card records it on [viewModel] and navigates
 * to the player, and the corner switch leaves for the immersive scene on its home menu.
 *
 * Shared by the per-form-factor entry points, which differ only in [columns].
 */
@Composable
fun LibraryContent(
    navController: NavController,
    context: Context,
    viewModel: VideoContentViewModel,
    columns: Int,
) {
    VideoLibrary(
        videos = viewModel.listOfVideos,
        onSelect = { video ->
            viewModel.setVideoContent(video)
            navController.navigate(AppScreens.VideoPlayerScreen.route)
        },
        columns = columns,
        overlay = { modifier ->
            PlaybackToggleRow(
                modifier = modifier,
                modeSwitch = ModeSwitch("Immersive", PbcIcon.Immersive) {
                    (context as? Activity)?.launchImmersive()
                },
            )
        },
    )
}
