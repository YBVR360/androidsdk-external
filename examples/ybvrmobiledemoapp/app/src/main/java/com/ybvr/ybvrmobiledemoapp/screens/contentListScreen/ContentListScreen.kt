package com.ybvr.ybvrmobiledemoapp.screens

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.navigation.NavController
import coil.compose.AsyncImagePainter
import com.ybvr.ybvrmobiledemoapp.MainActivity
import com.ybvr.ybvrmobiledemoapp.navigation.AppScreens
import com.ybvr.ybvrmobiledemoapp.screens.contentListScreen.contentListScreenPhone.ContentListPhoneContent
import com.ybvr.ybvrmobiledemoapp.screens.contentListScreen.contentListScreenTabletLandscape.ContentListTabletLandscapeContent
import com.ybvr.ybvrmobiledemoapp.screens.contentListScreen.contentListScreenTabletPortrait.ContentListTabletPortraitContent
import com.ybvr.ybvrmobiledemoapp.ui.theme.*
import com.ybvr.ybvrmobiledemoapp.utils.*
import com.ybvr.ybvrmobiledemoapp.viewmodels.VideoContentViewModel
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

/**
 * This Composable screen is the one in charge of displaying all the videos in the lazyCollum Composable Item
 * this screen receives a VideoContentViewModel [viewModel] that will manage the logic behind the screen.
 * The [viewModel] will fetch the videos and once they´re ready it will update the config Livedata across all the application
 *@param navController the Navigation Controller used to manage the screens of the application.
 * Allowing this screen to bring another screen into the MainActivity content Focus or modify the BackStack among other things.
 * @param context the application context, passed as input parameter from the activity in order to be able to use actions that may need the app context/permission
 * @param viewModel This [VideoContentViewModel] manages the Content List Data, fetching the Config and loading the videos.
 */
@Composable
fun ContentListScreen(
    navController: NavController,
    context: Context,
    viewModel: VideoContentViewModel,
) {

    val activity = context as MainActivity
    val errorCode by activity.errorCode!!.observeAsState(initial = 0)
    //activity.ChangeStatusBarColor(Generic700)
    SystemBarColor.value = Generic700
    activity.ToggleStatusBar(isStatusBarShown = true)
    viewModel.initialize(context, 0)
    val isConfigDownloaded by viewModel.isConfigDownloaded.observeAsState(
        initial = false
    )


    // Requested as the screen enters (back from the landscape player, say), and black until the
    // screen has turned, so the library is never drawn in landscape on a phone; see
    // RequestScreenOrientation and isAwaitingOrientation.
    val orientation =
        if (isPhoneForOrientation(LocalConfiguration.current)) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        else ActivityInfo.SCREEN_ORIENTATION_SENSOR
    RequestScreenOrientation(orientation, immediate = true)
    SharedPref.restartValuesFromVideoContentState()

    if (isAwaitingOrientation(orientation)) {
        Box(Modifier.fillMaxSize().background(Color.Black))
    } else if (isConfigDownloaded) {
        val configuration = LocalConfiguration.current
        when (getDeviceType(configuration)) {
            DeviceType.Phone -> {
                ContentListPhoneContent(
                    navController = navController,
                    context = context,
                    viewModel = viewModel
                )
            }

            DeviceType.TabletPortrait -> {
                ContentListTabletPortraitContent(
                    navController = navController,
                    context = context,
                    viewModel = viewModel
                )
            }

            DeviceType.TabletLandscape
            -> {
                ContentListTabletLandscapeContent(
                    navController = navController,
                    context = context,
                    viewModel = viewModel
                )
            }

            else -> {}
        }
    }

    when (errorCode) {
        2 -> {
        }
    }
}


fun imageHashGeneration(success: AsyncImagePainter.State.Success) {

    val drawable = success.result.drawable
    if (drawable is BitmapDrawable) {
        val bitmap = drawable.bitmap

        val bytes: ByteArray
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        bytes = stream.toByteArray()

        val md = MessageDigest.getInstance("SHA-256")
        val hash: ByteArray = md.digest(bytes)

        val hexString = StringBuffer()
        for (i in 0 until hash.size) {
            val hex = Integer.toHexString(0xff and hash[i].toInt())
            if (hex != null) {
                if (hex.length == 1) {
                    hexString.append('0')
                }
            }
            hexString.append(hex)
        }
        SharedPref.addTimeOfLastAccessOfImageInCache(hexString.toString())
        Log.i("ContenlistPhoneScreen", "The Image Hash is: $hexString")
    }
}
