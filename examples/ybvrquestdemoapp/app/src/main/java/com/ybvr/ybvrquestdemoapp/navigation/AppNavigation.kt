package com.ybvr.ybvrquestdemoapp.navigation

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ybvr.ybvrquestdemoapp.hybrid.Handoff
import com.ybvr.ybvrquestdemoapp.screens.ContentListScreen
import com.ybvr.ybvrquestdemoapp.screens.VideoPlayerScreen
import com.ybvr.ybvrquestdemoapp.utils.CustomToastMessage
import com.ybvr.ybvrquestdemoapp.utils.LocalToastController
import com.ybvr.ybvrquestdemoapp.viewmodels.VideoContentViewModel

/**
 * The 2D window's navigation: the content list, and the player it opens.
 *
 * @param handoff a video handed over from the immersive scene. The window then opens straight on
 *   the player in the handed-over state (position, camera, paused, volume), with the list
 *   beneath it so Back still leads there.
 */
@Composable
fun AppNavigation(context: Context, handoff: Handoff? = null): NavController {
    val videoContentViewModel = viewModel<VideoContentViewModel>(
        factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return VideoContentViewModel(context) as T
            }
        })
    val toastController = LocalToastController.current

    val navController = rememberNavController()

    LaunchedEffect(handoff) {
        val (url, positionMs, cameraId, paused, volume) = handoff ?: return@LaunchedEffect
        if (videoContentViewModel.listOfVideos.isEmpty()) videoContentViewModel.loadVideos()
        val video = videoContentViewModel.listOfVideos.firstOrNull { it.url == url }
            ?: return@LaunchedEffect
        videoContentViewModel.setVideoContent(video)
        videoContentViewModel.startPositionMs = positionMs
        videoContentViewModel.startCameraId = cameraId
        videoContentViewModel.startPaused = paused
        videoContentViewModel.startVolume = volume
        navController.navigate(AppScreens.VideoPlayerScreen.route)
    }

    /**
     * Composable components of all the screens of the application
     */
    NavHost(navController = navController, startDestination = AppScreens.ContentListScreen.route) {

        composable(route = AppScreens.ContentListScreen.route) {
            ContentListScreen(navController, context, videoContentViewModel)
        }
        composable(route = AppScreens.VideoPlayerScreen.route) {
            VideoPlayerScreen(navController, context, videoContentViewModel)
        }
    }
    if (toastController?.show?.value == true) {
        CustomToastMessage(
            show = toastController._show,
            message = toastController.message.value,
            backgroundColor = toastController.backgroundColor.value,
            duration = 3000L, // duration in milliseconds
            positionInScreen = toastController.positionInScreen.value,
            widthPercentageOfToast = toastController.widthPercentageOfToast.value,
            onDismissRequest = { toastController._show.value = false }
        )
    }
    return navController

}
