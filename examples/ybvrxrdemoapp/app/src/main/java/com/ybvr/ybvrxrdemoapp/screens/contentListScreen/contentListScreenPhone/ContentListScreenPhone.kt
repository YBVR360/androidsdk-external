package com.ybvr.ybvrxrdemoapp.screens.contentListScreen.contentListScreenPhone

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.ybvr.ybvrxrdemoapp.R
import com.ybvr.ybvrxrdemoapp.navigation.AppScreens
import com.ybvr.ybvrxrdemoapp.ui.theme.*
import com.ybvr.ybvrxrdemoapp.utils.*
import com.ybvr.ybvrxrdemoapp.viewmodels.VideoContentViewModel

/**
 * This Composable function is responsible for displaying the video content list specifically for phone devices.
 * It receives a [VideoContentViewModel] [viewModel] that manages the logic behind the screen.
 * The [viewModel] fetches the videos and once they're ready, it updates the LiveData across the application.
 *
 * @param navController The Navigation Controller used to manage the screens of the application.
 * This allows the function to bring another screen into the MainActivity content focus or modify the BackStack among other things.
 * @param context The application context, passed as an input parameter from the activity in order to be able to use actions that may need the app context/permission.
 * @param viewModel This [VideoContentViewModel] manages the Content List Data, fetching the Config and loading the videos.
 */

@Composable
fun ContentListPhoneContent(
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

@SuppressLint("RestrictedApi")
@Composable
fun TopBar(navController: NavController, elevation: Int, deviceType: Int, screen: String) {

    TopAppBar(
        contentColor = White, backgroundColor = Generic700, elevation = elevation.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painterResource(id = R.drawable.company_logo_small),
                contentDescription = "Small company Logo",
                tint = White, modifier = Modifier.padding(start = 19.dp)
            )
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed = interactionSource.collectIsPressedAsState()
            Text(
                text = "XR Demo APP", modifier = Modifier.padding(4.dp),
                style = MaterialTheme.typography.h6, color = White
            )
        }
    }
}
