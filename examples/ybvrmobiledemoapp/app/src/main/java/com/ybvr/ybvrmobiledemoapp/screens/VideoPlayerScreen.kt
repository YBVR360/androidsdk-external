package com.ybvr.ybvrmobiledemoapp.screens

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.core.animateDpAsState
import com.ybvr.sdk.common.Camera
import com.ybvr.ybvrmobiledemoapp.screens.controlRoom.ControlRoomDrawer
import com.ybvr.ybvrmobiledemoapp.screens.controlRoom.DRAWER_EXPANDED_W
import com.ybvr.ybvrmobiledemoapp.screens.controlRoom.RAIL_W
import com.ybvr.sdk.common.MapPresentation
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.CameraMapMobile
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.CameraMapPin
import kotlin.math.cos
import kotlin.math.sin
import android.view.MotionEvent
import com.ybvr.sdk.core.rendering.ImmersiveCamera
import com.ybvr.ybvrmobiledemoapp.input.ImmersiveTouchController
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.PlaybackToggleRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import com.ybvr.sdk.common.CameraChangeState
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.LanguageMenu
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.PlaybackControlsBarMobile
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.PlayerTopBar
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.StepTurnButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.ybvr.android.exoplr2avp.ui.AspectRatioFrameLayout
import com.ybvr.sdk.common.Geometry
import com.ybvr.sdk.common.PlayerHandle
import com.ybvr.sdk.common.PlayerState
import com.ybvr.sdk.common.StampCrop
import com.ybvr.sdk.common.TrackSelectionState
import com.ybvr.sdk.common.VideoFormatInfo
import com.ybvr.sdk.common.YbResult
import com.ybvr.sdk.common.getCurrentPosition
import com.ybvr.sdk.common.getDuration
import com.ybvr.sdk.common.getPlayerState
import com.ybvr.sdk.common.getVolume
import com.ybvr.sdk.common.seek
import com.ybvr.sdk.common.setVolume
import com.ybvr.sdk.common.togglePlayPause
import com.ybvr.sdk.core.YbVideo
import com.ybvr.sdk.core.YbVideoView
import com.ybvr.ybvrmobiledemoapp.navigation.AppScreens
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.PbcTokens
import com.ybvr.ybvrmobiledemoapp.utils.LocalToastController
import com.ybvr.ybvrmobiledemoapp.utils.DeviceType
import com.ybvr.ybvrmobiledemoapp.utils.RequestScreenOrientation
import com.ybvr.ybvrmobiledemoapp.utils.isAwaitingOrientation
import com.ybvr.ybvrmobiledemoapp.utils.isPhoneForOrientation
import com.ybvr.ybvrmobiledemoapp.utils.getDeviceType
import com.ybvr.ybvrmobiledemoapp.viewmodels.ActiveRenderer
import com.ybvr.ybvrmobiledemoapp.viewmodels.VideoContentViewModel
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private const val TAG = "VideoPlayerScreen"
private const val SEEK_STEP_MS = 10_000L
private const val CONTROLS_IDLE_MS = 5_000L

/**
 * How close to the end of a live window still counts as "at the live edge".
 *
 * Needs slack: the position is polled rather than observed, and a live edge advances a segment at
 * a time, so an exact comparison would flicker between states. Tune against a real stream.
 */
private const val LIVE_EDGE_TOLERANCE_MS = 5_000L

// Inset of the control cluster from the screen edges.
private val CONTROLS_SIDE_INSET = 16.dp
private val CONTROLS_BOTTOM_INSET = 16.dp
private val CONTROLS_STACK_GAP = 8.dp

// Inset of the step-turn buttons from the side edges.
private val STEP_TURN_INSET = 40.dp

// A track menu floats just above the control bar and may grow to the top inset before its rows
// start scrolling. It sits on the right, so overlapping the top bar's scrim hides nothing.
// The bar's 56dp plus the 8dp gap the stack uses.
private val MENU_BOTTOM_OFFSET = 64.dp
private val MENU_TOP_INSET = 16.dp

// Fling inertia is mirrored a frame at a time while it decays; between flings the loop just
// idles cheaply rather than spinning at frame rate.
private const val INERTIA_FRAME_MS = 16L
private const val INERTIA_IDLE_MS = 100L

/** Which of the mutually exclusive overlay menus is open above the control bar. */
private enum class PlayerMenu { None, Audio, Subtitles }

/** Callbacks + display state a video stage needs, independent of how it hosts the surface. */
internal class PlaybackUi(
    val title: String,
    val currentTime: String,
    val duration: String,
    val progress: Float,
    /** Total length in ms — the bar needs it to label a scrub target. */
    val durationMs: Long,
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    /** Current level in [0,1]; the bar only reads it to pick the muted / unmuted glyph. */
    val volume: Float,
    val onBack: () -> Unit,
    val onPlayPause: () -> Unit,
    val onRewind: () -> Unit,
    val onForward: () -> Unit,
    val onSeek: (Float) -> Unit,
    val onToggleMute: () -> Unit,
    val audioLanguages: List<String>,
    val selectedAudio: String?,
    val onSelectAudio: (String) -> Unit,
    /** False when the stream offers no audio track worth choosing between. */
    val audioAvailable: Boolean,
    val subtitleLanguages: List<String>,
    /** False when the stream offers no subtitle track worth choosing between. */
    val subtitlesAvailable: Boolean,
    /** The active subtitle track, or null when subtitles are off — they are opt-in. */
    val selectedSubtitle: String?,
    /** Selects a subtitle track, or turns subtitles off when passed null. */
    val onSelectSubtitle: (String?) -> Unit,
    /** True for a live stream — the bar swaps its total-time label for the live indicator. */
    val isLive: Boolean,
    /** True when this live stream may be seeked within its DVR window. */
    val timeshiftAllowed: Boolean,
    /** Whether live playback is at the edge. */
    val atLiveEdge: Boolean,
    /** True when a live stream runs continuously rather than being a bounded event. */
    val isContinuousLive: Boolean,
    /** Returns live playback to the edge. */
    val onGoLive: () -> Unit,
)

/**
 * Plays the video the user selected in the content list.
 *
 * Creates a player from [VideoContentViewModel.buildPlaybackConfig], opens it, and presents it through
 * the SDK's drop-in [YbVideoView] — which hosts whichever renderer the pipeline selected
 * (`DirectRenderer` for flat content, `ImmersiveRenderer` for the immersive projections).
 *
 * The overlay is the [PlayerTopBar] (back, title, active camera name) and the
 * [PlaybackControlsBarMobile], both gated on the shared auto-hide state.
 *
 * For immersive projections the renderer's camera is driven by [ImmersiveTouchController] — drag,
 * fling and pinch — with Recenter in the toggle row.
 *
 * Multicamera streams get the [CameraMapMobile] viewpoint map behind the Camera Map toggle, and a
 * control room gets the [ControlRoomDrawer] of live miniscreens. A stream that has both — ordinary
 * cameras plus a control room — keeps the map while in the control room: it is the way back out.
 *
 * Audio and subtitle tracks are selected for real through the SDK's track API; `YbVideoView`
 * renders the cues itself once a text track is active, so there is no subtitle drawing here.
 */
@Composable
fun VideoPlayerScreen(
    navController: NavController,
    context: Context,
    viewModel: VideoContentViewModel,
) {
    // A fresh configuration, and with it a fresh renderer pipeline, for each player: destroying a
    // player releases its pipeline's renderers, so a configuration reused by a second player (the
    // screen rebuilt after a configuration change) would hand it dead renderers: a black picture
    // and no Recenter (APP-11). Remembered, so recompositions keep the one this player opened with.
    val config = remember { viewModel.buildPlaybackConfig() }
    val title = viewModel.selectedVideo?.name ?: "Video"

    // The player is landscape on phones: the control bar is laid out against the long edge, and
    // immersive content has far more to show across it. Tablets keep the sensor default.
    // Requested as the screen enters, so the rotation is under way before anything is drawn, and
    // black until it is done; see RequestScreenOrientation and isAwaitingOrientation.
    val orientation =
        if (isPhoneForOrientation(LocalConfiguration.current)) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_SENSOR
    RequestScreenOrientation(orientation, immediate = true)
    val awaitingLandscape = isAwaitingOrientation(orientation)

    var handle by remember { mutableStateOf<PlayerHandle?>(null) }

    // A video that cannot be loaded closes, back to the library, with a notice there; the same on
    // every platform. Covers a failure to open (an unreachable manifest or signaling file, say)
    // and a fatal playback error afterwards. Pops this screen by route, so a second failure
    // arriving before the first has left cannot pop the library too.
    val toastController = LocalToastController.current
    fun closeWithError(reason: String) {
        Log.e(TAG, "closing the player: $reason")
        toastController?.showVideoLoadError()
        navController.popBackStack(AppScreens.VideoPlayerScreen.route, inclusive = true)
    }

    // 1. Create + open the player for the selected content.
    LaunchedEffect(config) {
        if (config == null) {
            closeWithError("no video selected")
            return@LaunchedEffect
        }
        val (result, h) = YbVideo.createPlayer(config)
        if (result != YbResult.SUCCESS) {
            closeWithError("createPlayer failed: $result")
            return@LaunchedEffect
        }
        val open = YbVideo.openContent(h)
        if (open != YbResult.SUCCESS) {
            YbVideo.destroyPlayer(h)
            closeWithError("openContent failed: $open")
            return@LaunchedEffect
        }
        handle = h
    }

    // 2. Destroy the player on leave.
    DisposableEffect(Unit) {
        onDispose { handle?.let { YbVideo.destroyPlayer(it) } }
    }

    // 3. Park the output surface while backgrounded. If the surface's consumer stops acquiring
    // buffers the BufferQueue fills within two or three frames, and the renderer's next
    // eglSwapBuffers blocks its GL thread, freezing all rendering.
    //
    // 4. Pause while the app is not visible (home, app switcher, screen lock) and resume on return
    // if it was playing. Otherwise the audio carries on for seconds after leaving (APP-8), and a
    // locked phone keeps playing (APP-10).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, handle) {
        val h = handle
        var resumeOnStart = false
        val observer = LifecycleEventObserver { _, event ->
            if (h == null) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> YbVideo.setOutputSurfaceEnabled(h, false)
                Lifecycle.Event.ON_RESUME -> YbVideo.setOutputSurfaceEnabled(h, true)
                Lifecycle.Event.ON_STOP -> {
                    // Play intent, not IsPlaying: buffering reads as not playing, so a video still
                    // loading went unpaused and its audio started once the buffer filled.
                    resumeOnStart = YbVideo.GetPlayWhenReady(h)
                    YbVideo.Pause(h)
                }
                Lifecycle.Event.ON_START -> if (resumeOnStart) {
                    resumeOnStart = false
                    YbVideo.Play(h)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Live playback state.
    val playerState by produceState<PlayerState?>(initialValue = null, handle) {
        val flow = handle?.getPlayerState()
        if (flow != null) flow.collect { value = it } else value = null
    }
    // Keep the screen awake while the video plays (APP-9); paused, it can sleep as usual. Set on the
    // hosting view, so it lapses by itself when the player screen goes away.
    val hostView = LocalView.current
    val isPlaying = playerState is PlayerState.Playing
    DisposableEffect(hostView, isPlaying) {
        hostView.keepScreenOn = isPlaying
        onDispose { hostView.keepScreenOn = false }
    }

    // The OS status bar is hidden for as long as the player is on screen, so the video has the
    // whole display; a swipe from the top edge brings it back for a moment. Shown again on leaving,
    // for the library.
    DisposableEffect(context, hostView) {
        val window = (context as? Activity)?.window
        val insets = window?.let { WindowCompat.getInsetsController(it, hostView) }
        insets?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose { insets?.show(WindowInsetsCompat.Type.statusBars()) }
    }

    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    LaunchedEffect(handle) {
        val h = handle ?: return@LaunchedEffect
        while (isActive) {
            positionMs = h.getCurrentPosition().coerceAtLeast(0L)
            durationMs = h.getDuration().coerceAtLeast(0L)
            delay(500)
        }
    }

    // The decoded video format (geometry / stereo / size / active camera) — the SDK's contract for
    // what the pixels mean. Emits on camera, geometry, and stereo changes.
    val format by produceState<VideoFormatInfo?>(initialValue = null, handle) {
        val h = handle ?: return@produceState
        val flow = YbVideo.GetVideoFormatState(h)
        if (flow != null) flow.collect { value = it } else value = YbVideo.GetVideoFormat(h)
    }

    // Camera-change lifecycle — the SDK's purpose-built signal for switch feedback. It emits
    // Pending(incoming) immediately on tap, then Confirmed / Cancelled. Driving the camera name
    // from this rather than from `format` makes it update the instant a switch is requested: the
    // format flow only carries the active camera and can lag a viewport-based switch.
    val cameraChange by produceState<CameraChangeState>(CameraChangeState.Idle, handle) {
        val h = handle ?: return@produceState
        val flow = YbVideo.GetCameraChangeState(h) ?: return@produceState
        flow.collect { value = it }
    }
    val activeCamera = remember(handle, format, cameraChange) {
        val h = handle
        when (val c = cameraChange) {
            is CameraChangeState.Pending -> c.incoming
            is CameraChangeState.Confirmed -> c.camera
            is CameraChangeState.Cancelled -> c.restoredCamera
            CameraChangeState.Idle ->
                format?.activeCamera ?: h?.let { YbVideo.GetActiveCamera(it) }
        }
    }
    val cameraName = activeCamera?.name?.takeIf { it.isNotBlank() }

    // Re-read on every format change: a committed camera switch updates the pipeline's active
    // renderer and fires a format change, so this tracks a switch between a flat and a 360 camera.
    val activeRenderer = remember(handle, format, playerState) { viewModel.activeRenderer() }
    val immersiveActive = activeRenderer == ActiveRenderer.Immersive

    // Camera map from signaling: one pin per Point-of-View at its real (normalized) position, over
    // the MapPresentation poster when the stream publishes one.
    //
    // Viewpoints that belong to a control room are not placed on the field: as in the Quest app,
    // the room gets a Multiview field of its own with a single pin, and its cameras are picked from
    // the miniscreens once it is on screen. Membership is read from ControlRoom.cameraIds, not
    // PointOfView.controlRoomId — V4 stamps one stream-level id onto every viewpoint, so that field
    // cannot tell a control-room camera from a standalone one.
    val mapPresentation = remember(handle) { handle?.let { YbVideo.GetMapPresentation(it) } }
    val controlRoom = remember(handle, playerState) {
        handle?.let { YbVideo.GetControlRooms(it).firstOrNull { room -> room.cameraIds.isNotEmpty() } }
    }
    val multiviewPin = remember(controlRoom, activeCamera) {
        controlRoom?.let { room ->
            CameraMapPin(
                // Enter on the room's declared default when it names one of its cameras.
                id = room.cameraIds.firstOrNull { it == room.defaultCameraId } ?: room.cameraIds.first(),
                selected = activeCamera?.id in room.cameraIds,
            )
        }
    }
    val cameraPins = remember(handle, activeCamera, mapPresentation, controlRoom) {
        val h = handle ?: return@remember emptyList()
        val roomCameras = controlRoom?.cameraIds.orEmpty().toSet()
        val povs = YbVideo.GetPointsOfView(h)
            .filter { it.isEnabled && it.cameraId !in roomCameras }
            .sortedBy { it.sortingIndex }
        val map = mapPresentation?.takeIf { it.isEnabled }
        // Place each POV on the field. With a MapPresentation, use its offset/scale/rotation
        // transform; otherwise fall back to normalizing the POVs to their own bounding box.
        val place: (Triple<Float, Float, Float>) -> Pair<Float, Float> = if (map != null) {
            { projectOntoMap(it, map) }
        } else {
            val xs = povs.map { it.position.first }
            val zs = povs.map { it.position.third }
            val minX = xs.minOrNull() ?: 0f; val maxX = xs.maxOrNull() ?: 1f
            val minZ = zs.minOrNull() ?: 0f; val maxZ = zs.maxOrNull() ?: 1f
            { normalize(it.first, minX, maxX) to normalize(it.third, minZ, maxZ) }
        }
        povs.map { pov ->
            val (px, py) = place(pov.position)
            CameraMapPin(
                id = pov.cameraId,
                label = pov.iconText.ifBlank { null },
                selected = pov.cameraId == activeCamera?.id,
                x = px.coerceIn(0f, 1f),
                y = py.coerceIn(0f, 1f),
            )
        }
    }
    val mapPosterUrl = mapPresentation
        ?.let { it.mobilePosterUrl.ifBlank { null } ?: it.posterUrl.ifBlank { null } }
    // A single viewpoint offers no choice to make — a control-room-only stream collapses to its one
    // Multiview pin and switches via its miniscreens instead — so the map is suppressed.
    val hasCameraMap = cameraPins.size + (if (multiviewPin != null) 1 else 0) > 1

    // A control room is a server-composited mosaic: one decoded frame carrying the main programme
    // plus a miniscreen per camera of the room. It gets the miniscreen drawer. A control-room-only
    // stream has a single Point-of-View, so it shows no map; a stream that also has ordinary
    // cameras keeps its map, which is how the user leaves the control room.
    val isControlRoom = activeRenderer == ActiveRenderer.ControlRoom
    // Re-read as the player settles: signaling is parsed during openContent, but keying this only
    // on isControlRoom would cache whatever the first composition saw.
    val controlRoomCameras = remember(handle, isControlRoom, playerState) {
        val h = handle
        if (isControlRoom && h != null) YbVideo.GetControlRoomCameras(h) else emptyList()
    }

    // Audio volume [0,1], seeded from the player's current value. lastNonZeroVolume is the level
    // restored when unmuting.
    var volume by remember { mutableStateOf(1f) }
    var lastNonZeroVolume by remember { mutableStateOf(1f) }
    LaunchedEffect(handle) {
        handle?.let {
            volume = it.getVolume().coerceIn(0f, 1f)
            if (volume > 0f) lastNonZeroVolume = volume
        }
    }

    // Live state. `isLive` is the SDK echoing back what ContentConfig was opened with; timeshift
    // has no SDK equivalent, so the catalogue declares it (see Video.allowsTimeshift).
    val isLive = format?.isLive == true
    val timeshiftAllowed = isLive && viewModel.selectedVideo?.allowsTimeshift == true
    // A continuous stream has no start to count from, so the elapsed label is dropped. Absent in
    // the catalogue means a bounded event, which is the commoner case.
    val isContinuousLive = isLive && viewModel.selectedVideo?.isContinuousLive == true
    // With no timeshift there is only one position, so playback is always at the edge. Otherwise
    // compare against the end of the DVR window; a window of unknown length (-1) reads as the edge.
    val atLiveEdge = !timeshiftAllowed ||
        durationMs <= 0L ||
        (durationMs - positionMs) <= LIVE_EDGE_TOLERANCE_MS

    // A finished video closes, back to the library: decided in sync, rather than replaying (APP-2).
    LaunchedEffect(playerState, isLive) {
        if (playerState is PlayerState.Ended && !isLive) navController.popBackStack()
    }
    LaunchedEffect(playerState) {
        (playerState as? PlayerState.Error)?.let { closeWithError("playback error: ${it.message}") }
    }

    // Audio and subtitle tracks come from one source or the other, never a mix of both.
    //
    // A signalled stream's tracks are a declaration by the content author. If signaling names none,
    // there are none to offer — falling back to whatever the manifest happens to carry would
    // surface tracks the author did not publish. This also covers v2 signaling, which has no
    // audio/subtitle fields at all (only the V4 parser populates Camera.audioChannels/subtitles),
    // so a v2 stream correctly reports nothing rather than borrowing the manifest's.
    //
    // A stream opened with no signaling has no such declaration, so ExoPlayer's manifest detection
    // is the only source. Those lists stay empty until STATE_READY, hence the re-derive on every
    // player-state change.
    val usesSignaling = viewModel.usesSignaling
    val audioLanguages = remember(handle, playerState, activeCamera, usesSignaling) {
        val h = handle ?: return@remember emptyList()
        if (usesSignaling) {
            activeCamera?.audioChannels?.map { it.language }?.filter { it.isNotBlank() }
                .orEmpty().distinct()
        } else {
            YbVideo.GetAudioTracks(h).distinct()
        }
    }
    val subtitleLanguages = remember(handle, playerState, activeCamera, usesSignaling) {
        val h = handle ?: return@remember emptyList()
        if (usesSignaling) {
            activeCamera?.subtitles?.map { it.language }?.filter { it.isNotBlank() }
                .orEmpty().distinct()
        } else {
            YbVideo.GetSubtitleTracks(h).distinct()
        }
    }

    // When is the button worth offering?
    //
    //  - Audio: only with more than one language to choose between, signalled or not. A single
    //    declared track is what the stream plays anyway, and offering it showed an audio button on
    //    single-audio streams (CRv2, 180, 180x2), unlike the Apple SDK (APP-1).
    //  - Subtitles, signalled: any declared track counts, since even one is a choice: on or off.
    //  - Subtitles, unsignalled: a detected list needs more than one entry.
    val audioAvailable = audioLanguages.size > 1
    val subtitlesAvailable =
        if (usesSignaling) subtitleLanguages.isNotEmpty() else subtitleLanguages.size > 1

    // What the player actually settled on, which is not always what was asked for: ExoPlayer
    // falls back to the manifest default when no preference matches, and selects no text track at
    // all when a subtitle preference is unavailable.
    //
    // Observed rather than read back after a request. A preference is applied asynchronously and
    // how long it takes depends on whether the track is already buffered, so any fixed read-back
    // delay is either too short to be correct or too long to feel immediate.
    val trackSelection by produceState(TrackSelectionState(), handle) {
        val h = handle ?: return@produceState
        val flow = YbVideo.GetTrackSelectionState(h) ?: return@produceState
        flow.collect { value = it }
    }

    // Controls visibility with auto-hide: once shown, the panel stays up until there has been no
    // interaction for CONTROLS_IDLE_MS. [keepAlive] refreshes the last-interaction timestamp; the
    // loop hides only when the idle gap is actually reached. lastInteraction is a plain holder (not
    // Compose state) so refreshing it on every pointer move doesn't recompose the player subtree.
    var controlsVisible by remember { mutableStateOf(true) }
    val lastInteraction = remember { longArrayOf(SystemClock.uptimeMillis()) }
    val keepAlive: () -> Unit = { lastInteraction[0] = SystemClock.uptimeMillis() }
    // The open audio or subtitles menu. It stays open through any number of selections; it closes
    // on its own button, on the other menu's (which opens instead), on any other control, on a touch
    // outside the controls, and on Back.
    //
    // A track menu left open when the controls hide would become invisible state: the next tap on
    // its button would toggle it shut with nothing to see. So it closes with the controls.
    val menuState = remember { mutableStateOf(PlayerMenu.None) }
    var openMenu by menuState
    val menuOpen = openMenu != PlayerMenu.None
    // Auto-hide waits while a menu is open, and starts over from the full CONTROLS_IDLE_MS when it
    // closes rather than resuming the time left.
    LaunchedEffect(controlsVisible, menuOpen) {
        if (!controlsVisible) openMenu = PlayerMenu.None
        if (!controlsVisible || menuOpen) return@LaunchedEffect
        keepAlive()
        while (isActive) {
            val idle = SystemClock.uptimeMillis() - lastInteraction[0]
            if (idle >= CONTROLS_IDLE_MS) { controlsVisible = false; break }
            delay(CONTROLS_IDLE_MS - idle)
        }
    }
    // A tap on the video with a menu open closes only the menu; the next one hides the controls.
    val onToggleControls: () -> Unit = {
        if (openMenu != PlayerMenu.None) openMenu = PlayerMenu.None
        else controlsVisible = !controlsVisible
    }
    BackHandler(enabled = menuOpen) { openMenu = PlayerMenu.None }
    // Backgrounded, the menu closes, and on return the controls come back in their default state:
    // shown, no menu, with a full idle period.
    val resumed = lifecycleOwner.lifecycle.currentStateAsState().value
        .isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(resumed) {
        if (!resumed) {
            openMenu = PlayerMenu.None
        } else {
            keepAlive()
            controlsVisible = true
        }
    }

    val h = handle
    val ui = h?.let {
        PlaybackUi(
            title = title,
            currentTime = formatTime(positionMs),
            duration = formatTime(durationMs),
            progress = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
            durationMs = durationMs,
            isPlaying = playerState is PlayerState.Playing,
            isBuffering = playerState is PlayerState.Buffering,
            volume = volume,
            onBack = { navController.popBackStack() },
            onPlayPause = { keepAlive(); it.togglePlayPause() },
            onRewind = { keepAlive(); it.seek((positionMs - SEEK_STEP_MS).coerceAtLeast(0L)) },
            onForward = {
                keepAlive()
                val target = positionMs + SEEK_STEP_MS
                it.seek(if (durationMs > 0) target.coerceAtMost(durationMs) else target)
            },
            onSeek = { fraction ->
                keepAlive()
                if (durationMs > 0) it.seek((fraction * durationMs).toLong().coerceIn(0L, durationMs))
            },
            onToggleMute = {
                keepAlive()
                if (volume > 0f) {
                    lastNonZeroVolume = volume
                    volume = 0f
                    it.setVolume(0f)
                } else {
                    val restored = lastNonZeroVolume.takeIf { l -> l > 0f } ?: 1f
                    volume = restored
                    it.setVolume(restored)
                }
            },
            audioLanguages = audioLanguages,
            audioAvailable = audioAvailable,
            selectedAudio = trackSelection.audioLanguage,
            onSelectAudio = { tag ->
                keepAlive()
                val result = YbVideo.SetPreferredAudioLanguages(it, tag)
                if (result != YbResult.SUCCESS) Log.w(TAG, "SetPreferredAudioLanguages: $result")
            },
            subtitleLanguages = subtitleLanguages,
            subtitlesAvailable = subtitlesAvailable,
            selectedSubtitle = trackSelection.subtitleLanguage,
            isLive = isLive,
            timeshiftAllowed = timeshiftAllowed,
            atLiveEdge = atLiveEdge,
            isContinuousLive = isContinuousLive,
            onGoLive = {
                keepAlive()
                // The SDK has no seek-to-live-edge call; seeking to the end of the reported window
                // is the closest approximation. Unverified against a real live stream.
                if (durationMs > 0L) it.seek(durationMs)
            },
            onSelectSubtitle = { tag ->
                keepAlive()
                // No languages turns subtitles off entirely; a tag selects that text track.
                val result = if (tag == null) YbVideo.SetPreferredSubtitleLanguages(it)
                             else YbVideo.SetPreferredSubtitleLanguages(it, tag)
                if (result != YbResult.SUCCESS) Log.w(TAG, "SetPreferredSubtitleLanguages: $result")
            },
        )
    }

    when {
        awaitingLandscape -> StatusScreen {}
        h == null || ui == null -> StatusScreen { CircularProgressIndicator(color = PbcTokens.Primary) }
        else -> VideoStage(
            context = context,
            handle = h,
            format = format,
            ui = ui,
            cameraName = cameraName,
            camera = viewModel.activeImmersiveRenderer?.camera,
            activeRenderer = activeRenderer,
            isStamped = viewModel.isStamped,
            cameraPins = cameraPins,
            multiviewPin = multiviewPin,
            mapPosterUrl = mapPosterUrl,
            hasCameraMap = hasCameraMap,
            controlRoomCameras = controlRoomCameras,
            activeCameraId = activeCamera?.id,
            controlsVisible = controlsVisible,
            onToggleControls = onToggleControls,
            onInteract = keepAlive,
            menu = menuState,
        )
    }
}

/**
 * The SDK's drop-in [YbVideoView], filling the screen, with the overlay controls above it.
 *
 * [YbVideoView] owns the `SurfaceHolder` callbacks and registers the surface under
 * `MAIN_SURFACE` — which is what both `DirectRenderer` and `ImmersiveRenderer` accept, so the
 * same host works for flat and immersive content.
 *
 * @param camera the immersive renderer's camera when the pipeline selected one, `null` for flat
 *   content. Drag / fling / pinch move it; for flat streams the same touch handler still runs but
 *   only forwards taps.
 */
@Composable
private fun VideoStage(
    context: Context,
    handle: PlayerHandle,
    format: VideoFormatInfo?,
    ui: PlaybackUi,
    cameraName: String?,
    camera: ImmersiveCamera?,
    /** Which renderer the SDK has bound — see [VideoContentViewModel.activeRenderer]. */
    activeRenderer: ActiveRenderer,
    /** Whether the stream carries stamp pixels — see [VideoContentViewModel.isStamped]. */
    isStamped: Boolean,
    cameraPins: List<CameraMapPin>,
    multiviewPin: CameraMapPin?,
    mapPosterUrl: String?,
    hasCameraMap: Boolean,
    controlRoomCameras: List<Camera>,
    activeCameraId: Int?,
    controlsVisible: Boolean,
    onToggleControls: () -> Unit,
    onInteract: () -> Unit,
    /**
     * The open track menu. The holder itself, not its value: the root's press handler, which closes
     * the menu, must read it as it is at the release, after a tapped button has changed it.
     */
    menu: MutableState<PlayerMenu>,
) {
    val scope = rememberCoroutineScope()
    val videoView = remember { YbVideoView(context) }
    val openMenu = menu.value

    // The pipeline carries an ImmersiveRenderer for every signalled stream, but it is only the
    // *active* one when the current camera's projection is immersive — a flat or control-room
    // camera in a signalled stream is drawn by a different renderer. So `camera` alone is the
    // wrong gate: it would offer Recenter and drag on content neither of them affects.
    val immersiveCamera = camera.takeIf { activeRenderer == ActiveRenderer.Immersive }
    var drawerExpanded by remember { mutableStateOf(false) }
    val controlsEndInset by animateDpAsState(
        targetValue = when {
            controlRoomCameras.isEmpty() -> 0.dp
            drawerExpanded -> DRAWER_EXPANDED_W
            else -> RAIL_W
        },
        label = "controlsEndInset",
    )
    // The Camera Map does not close with the controls, as the track menus do: it hides with them and
    // comes back with them (APP-6, STREAM-13969). Its toggle is drawn selected whenever the map is,
    // so its state stays visible.
    var cameraMapVisible by remember { mutableStateOf(false) }

    // Where the root and the open menu sit on screen, so a press on the menu can be told apart.
    var rootBounds by remember { mutableStateOf<Rect?>(null) }
    var menuBounds by remember { mutableStateOf<Rect?>(null) }

    // Touch -> camera, and camera angles -> the SDK's viewport reporter. Installed for every
    // stream so tap-to-toggle works uniformly; it no-ops the pan gestures when there is no camera.
    val touch = remember(handle, immersiveCamera) {
        ImmersiveTouchController(context, immersiveCamera, handle, onTap = onToggleControls)
    }
    DisposableEffect(videoView, touch) {
        videoView.setOnTouchListener { v, event ->
            val handled = touch.onTouchEvent(event)
            if (!handled && event.action == MotionEvent.ACTION_UP) v.performClick()
            handled
        }
        onDispose { videoView.setOnTouchListener(null) }
    }

    // The rotation feed. It runs for the whole playback, not just while something is moving:
    // the SDK wants a report every frame, and a camera switch on an OTT stream is only confirmed
    // while reports keep arriving. A flat camera never produces one from a gesture, so the idle
    // beat is what keeps a switch away from it from timing out. See the controller's docs.
    //
    // A fling keeps the camera moving after the finger leaves, so report every frame until it
    // settles — otherwise the viewport the server optimises for lags behind the view by the whole
    // coasting distance. See ImmersiveTouchController.tickInertia.
    LaunchedEffect(touch) {
        while (isActive) {
            if (touch.isSettling) {
                touch.tickInertia()
                delay(INERTIA_FRAME_MS)
            } else {
                touch.reportRotation()
                delay(INERTIA_IDLE_MS)
            }
        }
    }

    // 180 content can only be looked at across a 180-degree arc; mirror that clamp in the reported
    // angle. ImmersiveRenderer.onVideoFormatChanged applies it to the camera from the *first*
    // geometry and only for the three Equirectangular180 variants — matched exactly here, because
    // a mirror that clamped on a different set would report angles the camera never reaches.
    LaunchedEffect(touch, format) {
        touch.setIs180(format?.geometries?.firstOrNull()?.isHalfSphere == true)
    }

    LaunchedEffect(handle) {
        videoView.attach(handle)
        YbVideo.Play(handle)
    }
    // detach() before the player is destroyed, so the surface removal isn't racing the renderer's
    // teardown task on the same HandlerThread.
    DisposableEffect(Unit) { onDispose { videoView.detach() } }

    // The stamp border is measured in pixels, so its crop follows every ABR rendition, which
    // `format` does not report.
    val stampCrop by produceState(StampCrop.NONE, handle) {
        YbVideo.GetStampCropState(handle)?.collect { value = it }
    }

    // How the decoded frame maps onto the screen, and whether any of it has to be cropped away.
    LaunchedEffect(format, activeRenderer, isStamped, stampCrop) {
        val flat = activeRenderer == ActiveRenderer.Direct
        // Only on the flat path is the decoded frame the picture, so only there does its aspect
        // ratio mean anything. ZOOM honours it and fills the screen, cropping the overflow rather
        // than letterboxing to it. The immersive renderer reprojects into the whole surface and
        // the control-room renderer crops a region out of a mosaic; for both, the decoded aspect
        // ratio describes something the viewer never sees, so the surface simply fills.
        videoView.setResizeMode(
            if (flat) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            else AspectRatioFrameLayout.RESIZE_MODE_FILL
        )
        // A stamped frame carries its border of data pixels into the flat path untouched — the
        // pass-through renderer has no shader in which to sample past it. Oversizing the surface
        // view per axis pushes exactly the border's pixels outside the frame that clips it. The
        // other renderers already draw inside the stamp. A phone shows a stereo frame packed, both
        // eyes on screen, so the crop is measured on the whole frame.
        val crop = if (flat && isStamped) stampCrop.wholeFrame() else StampCrop.NONE
        videoView.surfaceView.scaleX = crop.scaleX
        videoView.surfaceView.scaleY = crop.scaleY
    }

    // No clickable here: the video view's touch listener owns the gestures, taps included, so the
    // pan and pinch handling and the tap-to-toggle cannot fight over the same events.
    //
    // Interaction keeps the controls up, watched here once for the whole screen. It used to be a
    // pointer-input modifier on the top bar, the control column and the menu, each spanning its
    // whole bounds, and Compose stops at the first sibling a touch hits even when nothing consumes
    // it. So those regions swallowed touches meant for what lay beneath: Back behind the open map
    // (APP-5), the drawer's first miniscreen behind the top bar, taps and drags on the empty space
    // around the controls (APP-7). Observed from the parent, nothing is in anything's way.
    //
    // Closing the open menu on a press anywhere but the menu is watched here too, for the same
    // reason: on a control, the control still does its job in that same tap.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onGloballyPositioned { rootBounds = it.boundsInRoot() }
            .keepControlsAlive(onInteract)
            .closeMenuOnPress(
                menu = { menu.value },
                close = { menu.value = PlayerMenu.None },
                isInMenu = { position ->
                    val origin = rootBounds?.topLeft
                    val bounds = menuBounds
                    origin != null && bounds != null && bounds.contains(position + origin)
                },
            )
    ) {
        AndroidView(factory = { videoView }, modifier = Modifier.fillMaxSize())

        // The drawer overlays the video rather than resizing it, and stays up independently of the
        // auto-hiding controls — it is navigation, not a transport control.
        if (controlRoomCameras.isNotEmpty()) {
            ControlRoomDrawer(
                handle = handle,
                cameras = controlRoomCameras,
                activeCameraId = activeCameraId,
                expanded = drawerExpanded,
                onToggle = {
                    onInteract()
                    drawerExpanded = !drawerExpanded
                },
                onSelect = { cameraId ->
                    onInteract()
                    scope.launch { YbVideo.SwitchCamera(handle, cameraId) }
                },
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }

        if (controlsVisible) {
            // Ends where the drawer begins, as the bar below does: its scrim no longer darkens
            // the miniscreens, and a long title ends in "…" before it rather than running
            // underneath (UX-M4).
            PlayerTopBar(
                title = ui.title,
                cameraName = cameraName,
                onBack = ui.onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(end = controlsEndInset),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = CONTROLS_SIDE_INSET, vertical = CONTROLS_BOTTOM_INSET)
                    // Keep the bar clear of the drawer instead of running underneath it.
                    // Insetting by the drawer's own width holds on any screen size.
                    .padding(end = controlsEndInset),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(CONTROLS_STACK_GAP),
            ) {
                // The map sits above the toggle row, which sits above the bar.
                if (hasCameraMap && cameraMapVisible) {
                    CameraMapMobile(
                        pins = cameraPins,
                        posterUrl = mapPosterUrl,
                        multiviewPin = multiviewPin,
                        onSelect = { cameraId ->
                            onInteract()
                            // SwitchCamera suspends: on an OTT stream it updates the viewport
                            // selection and only commits once the decoder confirms, which is why
                            // the rotation feed from ImmersiveTouchController has to keep running.
                            scope.launch { YbVideo.SwitchCamera(handle, cameraId) }
                        },
                    )
                }

                // Recenter only means something when there is a camera to recentre; the map button
                // only when there is more than one viewpoint to choose between.
                PlaybackToggleRow(
                    showCameraMap = hasCameraMap,
                    cameraMapSelected = cameraMapVisible,
                    onCameraMap = {
                        onInteract()
                        cameraMapVisible = !cameraMapVisible
                    },
                    showRecenter = immersiveCamera != null,
                    recenterEnabled = !touch.isCentered,
                    onRecenter = {
                        onInteract()
                        touch.recenter()
                    },
                )

                PlaybackControlsBarMobile(
                    currentTime = ui.currentTime,
                    duration = ui.duration,
                    progress = ui.progress,
                    durationMs = ui.durationMs,
                    isPlaying = ui.isPlaying,
                    isBuffering = ui.isBuffering,
                    isMuted = ui.volume <= 0f,
                    onPlayPause = ui.onPlayPause,
                    onRewind = ui.onRewind,
                    onForward = ui.onForward,
                    onSeek = ui.onSeek,
                    onToggleMute = ui.onToggleMute,
                    captionsEnabled = ui.selectedSubtitle != null,
                    subtitlesAvailable = ui.subtitlesAvailable,
                    audioAvailable = ui.audioAvailable,
                    captionsMenuOpen = openMenu == PlayerMenu.Subtitles,
                    languageMenuOpen = openMenu == PlayerMenu.Audio,
                    isLive = ui.isLive,
                    timeshiftAllowed = ui.timeshiftAllowed,
                    atLiveEdge = ui.atLiveEdge,
                    isContinuousLive = ui.isContinuousLive,
                    onGoLive = ui.onGoLive,
                    onCaptions = {
                        onInteract()
                        // A single track needs no menu: the button is the on/off switch. The
                        // button is inert when nothing is available, so no empty-list case here.
                        if (ui.subtitleLanguages.size == 1) {
                            ui.onSelectSubtitle(
                                if (ui.selectedSubtitle != null) null
                                else ui.subtitleLanguages.first()
                            )
                        } else {
                            menu.value =
                                if (openMenu == PlayerMenu.Subtitles) PlayerMenu.None
                                else PlayerMenu.Subtitles
                        }
                    },
                    onLanguage = {
                        onInteract()
                        menu.value =
                            if (openMenu == PlayerMenu.Audio) PlayerMenu.None else PlayerMenu.Audio
                    },
                )
            }
        }

        // Step-turn buttons (UX-M9), on the side edges, vertically centred, while the controls are
        // up on an immersive camera. After the control column so it cannot take their taps, and
        // before the menus, which stay last.
        if (controlsVisible && immersiveCamera != null) {
            StepTurnButton(
                right = false,
                onClick = {
                    onInteract()
                    scope.launch { touch.stepTurn(right = false) }
                },
                modifier = Modifier.align(Alignment.CenterStart).padding(start = STEP_TURN_INSET),
                enabled = touch.canTurnLeft,
            )
            StepTurnButton(
                right = true,
                onClick = {
                    onInteract()
                    scope.launch { touch.stepTurn(right = true) }
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = STEP_TURN_INSET + controlsEndInset),
                enabled = touch.canTurnRight,
            )
        }

        // The track menus float rather than sitting in the bar's own column: stacked there, a menu
        // with only a few entries already exceeds the height a landscape phone has left, and it
        // pushed the bar off the bottom of the screen. As an overlay it grows into the room
        // available and scrolls beyond that, while the bar never moves.
        //
        // They stay the LAST children of this Box. Compose hit-tests overlapping siblings in reverse
        // order and stops at the first one hit, so a menu declared ahead of the control column
        // would lose taps wherever the bar's buttons overlap it.
        if (controlsVisible && openMenu != PlayerMenu.None) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        top = MENU_TOP_INSET,
                        end = CONTROLS_SIDE_INSET + controlsEndInset,
                        bottom = CONTROLS_BOTTOM_INSET + MENU_BOTTOM_OFFSET,
                    ),
            ) {
                // Selecting leaves the menu open, so several tracks can be tried in a row.
                val menuModifier = Modifier.onGloballyPositioned { menuBounds = it.boundsInRoot() }
                when (openMenu) {
                    PlayerMenu.Audio -> LanguageMenu(
                        languages = ui.audioLanguages,
                        selected = ui.selectedAudio,
                        onSelect = { tag -> ui.onSelectAudio(tag) },
                        modifier = menuModifier,
                        title = "Audio",
                    )

                    PlayerMenu.Subtitles -> LanguageMenu(
                        languages = ui.subtitleLanguages,
                        selected = ui.selectedSubtitle,
                        onSelect = { tag -> ui.onSelectSubtitle(tag) },
                        modifier = menuModifier,
                        title = "Subtitles",
                        offLabel = "Off",
                        onSelectOff = { ui.onSelectSubtitle(null) },
                    )

                    PlayerMenu.None -> Unit
                }
            }
        }
    }
}

/**
 * Keeps the controls from auto-hiding while the user is touching the screen.
 *
 * Observes pointer events on the [PointerEventPass.Initial] pass without consuming them, so the
 * buttons, the timeline and the video still receive the same gestures. Applied to the root only:
 * on a child it would also block hit-testing of the siblings beneath it.
 */
private fun Modifier.keepControlsAlive(onInteract: () -> Unit): Modifier =
    this.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                onInteract()
            }
        }
    }

/**
 * Closes the open track menu when a press outside it is released, so a tap on another control
 * closes the menu and does its own job at once. A touch on the video closes it too.
 *
 * Observes without consuming, and only from the root, like [keepControlsAlive]. Closes only if the
 * menu is still the one open at the press: a tap on the menu's own button has toggled it shut
 * already, and one on the other menu's button has swapped it, and neither must be undone. Ported
 * from the Quest sample.
 */
private fun Modifier.closeMenuOnPress(
    menu: () -> PlayerMenu,
    close: () -> Unit,
    isInMenu: (Offset) -> Boolean,
): Modifier =
    this.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val press = awaitPointerEvent(PointerEventPass.Initial)
                if (press.type != PointerEventType.Press) continue
                val openAtPress = menu()
                if (openAtPress == PlayerMenu.None) continue
                if (isInMenu(press.changes.first().position)) continue
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                } while (event.changes.any { it.pressed })
                if (menu() == openAtPress) close()
            }
        }
    }

/** Full-bleed black background with a centered status indicator (loading / error). */
@Composable
private fun StatusScreen(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * Normalizes a coordinate into `[0,1]` across `[min,max]`; centres it if the range is degenerate.
 */
private fun normalize(v: Float, min: Float, max: Float): Float =
    if (max > min) (v - min) / (max - min) else 0.5f

/**
 * Projects a Point-of-View world position onto the camera-map field using the MapPresentation
 * transform. The poster is placed in the world centred at [MapPresentation.positionOffset],
 * rotated by [MapPresentation.rotationOffset] and sized by [MapPresentation.scale]; a POV is
 * projected by inverting that placement in the top-down x/z plane. Returns normalized `(x, y)` in
 * `[0,1]`, where `(0,0)` is the field's top-left and +z maps toward the top.
 *
 * Assumes `scale` is the map's full extent (map-local coords span `[-0.5, 0.5]`) and
 * `rotationOffset` is degrees about the vertical (y) axis. Carried over from the XR sample and
 * still unverified against a live multicam stream — if pins come out mirrored or rotated, the
 * axis/sign fix belongs here and in the XR copy together.
 */
private fun projectOntoMap(
    pos: Triple<Float, Float, Float>,
    map: MapPresentation,
): Pair<Float, Float> {
    val sx = map.scale.first.takeIf { it != 0f } ?: 1f
    val sz = map.scale.third.takeIf { it != 0f } ?: 1f
    val lx = (pos.first - map.positionOffset.first) / sx
    val lz = (pos.third - map.positionOffset.third) / sz
    val theta = Math.toRadians(-map.rotationOffset.second.toDouble())
    val c = cos(theta); val sn = sin(theta)
    val rx = (lx * c - lz * sn).toFloat()
    val rz = (lx * sn + lz * c).toFloat()
    return (rx + 0.5f) to (0.5f - rz)
}

/** Formats a millisecond position as m:ss (or h:mm:ss for long content). */
internal fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%02d:%02d".format(minutes, seconds)
}
