package com.ybvr.ybvrmobiledemoapp.utils

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.MutableLiveData
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.PbcTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The `ToastController` class is responsible for managing and controlling toast messages within the application.
 * It encapsulates the logic for displaying toasts with customizable messages, background colors, and durations.
 * This class operates within a specified [CoroutineScope], allowing asynchronous behavior for handling toast visibility and dismissal.
 *
 * @param scope The [CoroutineScope] in which the toast-related asynchronous operations will be executed.
 */
class ToastController constructor(private val scope: CoroutineScope) {
    val _show = mutableStateOf(false)
    val show: State<Boolean> get() = _show

    private val _message = mutableStateOf("")
    val message: State<String> get() = _message

    private val _positionInScreen = mutableIntStateOf(5)
    val positionInScreen: State<Int> get() = _positionInScreen

    private val _widthPercentageOfToast = mutableFloatStateOf(1f)
    val widthPercentageOfToast: State<Float> get() = _widthPercentageOfToast

    private val _backgroundColor = mutableStateOf(Color.Green)
    val backgroundColor: State<Color> get() = _backgroundColor


    /**
     * Displays a toast with the specified message, background color, and duration.
     *
     * @param message The text content of the toast message.
     * @param backgroundColor The background color of the toast, enhancing visual distinction.
     * @param duration The duration in milliseconds for which the toast remains visible before automatically dismissing.
     */
    fun showToast(
        message: String,
        backgroundColor: Color,
        positionInScreen: Int = 5,
        duration: Long,
        widthPercentageOfToast: Float,
        _showCustomToast: MutableLiveData<Boolean>? = null
    ) {
        // Set the toast message, background color, and make the toast visible
        _message.value = message
        _backgroundColor.value = backgroundColor
        _show.value = true
        _positionInScreen.value = positionInScreen
        _widthPercentageOfToast.value = widthPercentageOfToast

        // Automatically dismiss the toast after the specified duration
        scope.launch {
            delay(duration)
            _show.value = false
            if (_showCustomToast != null) {
                _showCustomToast.value = false
            }
        }
    }

    /** The notice shown over the library when a video could not be loaded and its player closed. */
    fun showVideoLoadError() = showToast(
        message = "The video could not be loaded.",
        backgroundColor = PbcTokens.ToastBackground,
        positionInScreen = 4, // bottom centre
        duration = 3000L,
        widthPercentageOfToast = 0.9f,
    )
}

/**
 * A `CompositionLocal` holding an instance of [ToastController] that can be accessed by composables within the composition hierarchy.
 * This local allows composables to interact with the [ToastController] and display toast messages within their respective scopes.
 * It provides a way for composables to access and use the shared instance of [ToastController] in a type-safe manner.
 * If no [ToastController] is found in the local composition, it defaults to `null`.
 */
val LocalToastController = staticCompositionLocalOf<ToastController?> { null }