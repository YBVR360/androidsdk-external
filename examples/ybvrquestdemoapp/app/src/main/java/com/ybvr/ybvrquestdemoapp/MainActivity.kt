package com.ybvr.ybvrquestdemoapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.navigation.NavController
import com.ybvr.ybvrquestdemoapp.hybrid.consumeHandoff
import com.ybvr.ybvrquestdemoapp.navigation.AppNavigation
import com.ybvr.ybvrquestdemoapp.ui.theme.ColorAccent
import com.ybvr.ybvrquestdemoapp.ui.theme.ColorPrimary
import com.ybvr.ybvrquestdemoapp.ui.theme.SystemBarColor
import com.ybvr.ybvrquestdemoapp.ui.theme.YBVRAndroidSDKTheme
import com.ybvr.ybvrquestdemoapp.utils.LocalToastController
import com.ybvr.ybvrquestdemoapp.utils.SharedPref
import com.ybvr.ybvrquestdemoapp.utils.ToastController
import kotlinx.coroutines.Dispatchers

/**
 * Main activity of the Application. this activity gives the whole application context
 * and its the one accounted to display the multiple Screens
 *@author YBVR_2023
 */


class MainActivity : ComponentActivity() {

    var navController: NavController? = null
    val _errorCode = MutableLiveData<Int>(0)
    var errorCode : LiveData<Int> = _errorCode
    var _updatedFavorite = MutableLiveData<Boolean>()
    var updatedFavorite: LiveData<Boolean> = _updatedFavorite
    var _shouldDownloadConfig = MutableLiveData<Boolean>()
    var shouldDownloadConfig: LiveData<Boolean> = _shouldDownloadConfig

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d("MainActivity", "onCreate called")
        SharedPref.init(this)
        _updatedFavorite.value = false
        _shouldDownloadConfig.value = true
        SharedPref.initColorsSharedPref(this)
        SharedPref.initImagesAccessTimesSharedPref(this)
        //SharedPref.deleteColorsSharedPreferences(this)
        val colorSharedPreferences = this.getSharedPreferences("appColors", Context.MODE_PRIVATE)
        val exists = colorSharedPreferences.contains("customColors")
        if (exists) {
            SharedPref.retrieveColorsFromSharedPref()
        }

        // A video handed over from the immersive scene, read once — see onNewIntent.
        val handoff = intent.consumeHandoff()

        setContent {
            HideSystemBars()
            val coroutineScope = rememberCoroutineScope()
            val toastController = remember { ToastController(coroutineScope) }
            CompositionLocalProvider(LocalToastController provides toastController) {
                YBVRAndroidSDKTheme(darkTheme = true) {
                    navController = AppNavigation(this, handoff)
                }
            }
        }
    }

    /**
     * A second handoff arriving while this window is already up.
     *
     * The activity is `singleTask`, so a switch back from the immersive scene is delivered here
     * rather than through a fresh `onCreate`. Recreating is the honest way to reopen on the new
     * video: the navigation reads the handoff only when it is first composed.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    /**
     * UI Composable function that creates and displays a Greeting message for the Input Parameter String
     * @param name the name that will appear in the greeting message.
     */
    @Composable
    fun Greeting(name: String) {
        Text(
            text = "Hello $name!",
            fontSize = 16.sp,
            color = ColorAccent,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .background(ColorPrimary)
                .padding(10.dp)

        )

    }

    /**
     * This composable functions Hides the system bars to enhance the immersive experience of the application.
     * Once the User swipe in any of the place of the system bars(top or bottom of the screen).
     * The system bars shall appear again for a few seconds
     */
    @Composable
    fun HideSystemBars() {
        val windowInsetsController =
            WindowCompat.getInsetsController(window, window.decorView)
        // Configure the behavior of the hidden system bars.
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        windowInsetsController.hide(WindowInsetsCompat.Type.navigationBars())
        window.statusBarColor = SystemBarColor.value.toArgb()
    }

    @Composable
    fun ChangeStatusBarColor(colorPrimary: Color) {
        window.statusBarColor = colorPrimary.toArgb()
    }

    @Composable
    fun ToggleStatusBar(isStatusBarShown: Boolean) {
        val windowInsetsController =
            WindowCompat.getInsetsController(window, window.decorView)
        // Configure the behavior of the hidden system bars.
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isStatusBarShown) {
            windowInsetsController.show(WindowInsetsCompat.Type.statusBars())

        } else {
            windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    /**
     * UI Composable function that its called when the Screen cannot be seen.
     * It uses the "@preview" annotation in order to be shown
     */
    @Preview(showBackground = true)
    @Composable
    fun DefaultPreview() {
        YBVRAndroidSDKTheme {
            Greeting("YBVR")
        }
    }
    fun getCurrentEpochTime(): Long {

        return System.currentTimeMillis() / 1000
    }

}