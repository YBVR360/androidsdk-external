package com.ybvr.ybvrmobiledemoapp.utils

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/**
 * Requests [orientation] (an `ActivityInfo.SCREEN_ORIENTATION_*` value) while the calling screen
 * is the one in front.
 *
 * Applied on `ON_RESUME` of the screen's lifecycle — under Navigation Compose, its back-stack
 * entry — and not from composition. During a navigation transition both screens are composed, but
 * only the one that ends up in front is resumed, and only once the transition is over. Requested
 * from composition instead, the two screens overrode each other: the leaving one could win, and
 * each rotation recomposed the other and set off another request, so the screen turned several
 * times before settling.
 *
 * [immediate] also requests it once as the screen enters, without waiting for the transition to
 * end: the player uses it so the rotation starts on tap, not after the player has been shown in
 * the old orientation. Safe only while [orientation] stays constant for the screen's lifetime:
 * a changed key re-applies it, even from a screen that is leaving.
 */
@Composable
fun RequestScreenOrientation(orientation: Int, immediate: Boolean = false) {
    val activity = LocalContext.current as? Activity ?: return
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, orientation) {
        val apply = { activity.requestedOrientation = orientation }
        if (immediate) apply()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) apply()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

/**
 * True while a fixed portrait or landscape [orientation] has been requested but the screen has not
 * turned yet. A screen shows nothing in the meantime, so it is never drawn in the wrong
 * orientation and then rotated. False for orientations that follow the sensor, and in
 * multi-window, where the request is ignored.
 */
@Composable
fun isAwaitingOrientation(orientation: Int): Boolean {
    val configuration = LocalConfiguration.current
    val activity = LocalContext.current as? Activity ?: return false
    if (activity.isInMultiWindowMode) return false
    val wanted = when (orientation) {
        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
        ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
        ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE -> Configuration.ORIENTATION_LANDSCAPE
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
        ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT,
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT,
        ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT -> Configuration.ORIENTATION_PORTRAIT
        else -> return false
    }
    return configuration.orientation != wanted
}

/**
 * Phone or tablet for the purpose of locking orientation, decided by the shortest side so the
 * answer is the same in either orientation. [getDeviceType] goes by the current width, so a large
 * phone turned to landscape can read as a tablet, and a screen keyed on it would then request a
 * different orientation mid-rotation.
 */
fun isPhoneForOrientation(configuration: Configuration): Boolean =
    configuration.smallestScreenWidthDp <= Constants.MAX_SCREEN_WIDTH_VALUE_TO_BE_DETECTED_AS_A_MOBILE_PHONE
