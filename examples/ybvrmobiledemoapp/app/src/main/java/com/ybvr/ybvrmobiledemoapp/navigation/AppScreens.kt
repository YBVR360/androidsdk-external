package com.ybvr.ybvrmobiledemoapp.navigation


/**
 * Sealed class that has an object (constant) of every composable screen in the app
 */
sealed class AppScreens(val route: String) {

    object ContentListScreen : AppScreens("Content_List_Screen")
    object VideoPlayerScreen : AppScreens("Video_Player_Screen")


}
