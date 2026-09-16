package com.ybvr.ybvrxrdemoapp.screens.contentListScreen.contentListScreenTabletLandscape

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.ybvr.ybvrxrdemoapp.navigation.AppScreens
import com.ybvr.ybvrxrdemoapp.screens.contentListScreen.contentListScreenPhone.TopBar
import com.ybvr.ybvrxrdemoapp.ui.theme.*
import com.ybvr.ybvrxrdemoapp.utils.*
import com.ybvr.ybvrxrdemoapp.viewmodels.VideoContentViewModel

/**
 * This Composable function is responsible for displaying the video content list specifically for tablet (landscape) devices.
 * It receives a [VideoContentViewModel] [viewModel] that manages the logic behind the screen.
 *
 * @param navController The Navigation Controller used to manage the screens of the application.
 * @param context The application context.
 * @param viewModel This [VideoContentViewModel] manages the Content List Data, fetching the Config and loading the videos.
 */

@Composable
fun ContentListTabletLandscapeContent(
    navController: NavController,
    context: Context,
    viewModel: VideoContentViewModel
) {
    val videos =
        viewModel.listOfVideos // Assuming videos is a list of video objects with a 'name' property
    val toastController = LocalToastController.current
    Scaffold(topBar = {
        TopBar(
            navController,
            1,
            0,
            AppScreens.ContentListScreen.route
        )
    }) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(color = Generic700)
                .padding(top = paddingValues.calculateTopPadding())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                videos.forEach { video ->
                    Card(
                        backgroundColor = Generic600,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                            .clickable {
                                viewModel.setVideoContent(video)
                                navController.navigate(AppScreens.VideoPlayerScreen.route)
                            }
                    ) {
                        Text(
                            text = video.name ?: "",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.h6, color = White
                        )
                    }
                }
            }
        }
    }


}
