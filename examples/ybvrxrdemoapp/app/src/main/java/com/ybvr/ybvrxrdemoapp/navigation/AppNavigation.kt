package com.ybvr.ybvrxrdemoapp.navigation

import android.content.Context
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ybvr.ybvrxrdemoapp.screens.ContentListScreen
import com.ybvr.ybvrxrdemoapp.screens.VideoPlayerScreen
import com.ybvr.ybvrxrdemoapp.utils.CustomToastMessage
import com.ybvr.ybvrxrdemoapp.utils.LocalToastController
import com.ybvr.ybvrxrdemoapp.viewmodels.VideoContentViewModel

@Composable
fun AppNavigation(context: Context): NavController {
    val videoContentViewModel = viewModel<VideoContentViewModel>(
        factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return VideoContentViewModel(context) as T
            }
        })
    val toastController = LocalToastController.current

    val navController = rememberNavController()

    /**
     * Composable components of all the screens of the application.
     *
     * No cross-fade between screens. During one, the screen being left stays composed: the player's
     * spatial panels linger beside the library, and its popups (the track menus off XR) do not fade
     * with it, so they sat fully drawn over the library until it was gone.
     */
    NavHost(
        navController = navController,
        startDestination = AppScreens.ContentListScreen.route,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
    ) {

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
