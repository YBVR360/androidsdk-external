package com.ybvr.ybvrquestdemoapp.screens

import android.app.Activity
import android.content.Context
import android.util.Log
import android.view.MotionEvent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.ybvr.android.exoplr2avp.ui.AspectRatioFrameLayout
import com.ybvr.sdk.common.Camera
import com.ybvr.sdk.common.Geometry
import com.ybvr.sdk.common.PlayerHandle
import com.ybvr.sdk.common.PlayerState
import com.ybvr.sdk.common.VideoFormatInfo
import com.ybvr.sdk.common.YbResult
import com.ybvr.sdk.common.setVolume
import com.ybvr.sdk.core.YbVideo
import com.ybvr.sdk.core.YbVideoView
import com.ybvr.sdk.core.rendering.ImmersiveCamera
import com.ybvr.ybvrquestdemoapp.hybrid.Handoff
import com.ybvr.ybvrquestdemoapp.hybrid.launchImmersive
import com.ybvr.ybvrquestdemoapp.data.STAMP_CROP_SCALE
import com.ybvr.ybvrquestdemoapp.input.ImmersiveTouchController
import com.ybvr.ybvrquestdemoapp.screens.controlRoom.ControlRoomDrawer
import com.ybvr.ybvrquestdemoapp.screens.controlRoom.DRAWER_EXPANDED_W
import com.ybvr.ybvrquestdemoapp.screens.controlRoom.RAIL_W
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.ModeSwitch
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcIcon
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcTokens
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PlaybackControlsStack
import com.ybvr.ybvrquestdemoapp.viewmodels.ActiveRenderer
import com.ybvr.ybvrquestdemoapp.viewmodels.VideoContentViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val TAG = "VideoPlayerScreen"

// Inset of the control cluster from the screen edges.
private val CONTROLS_SIDE_INSET = 28.dp
private val CONTROLS_BOTTOM_INSET = 16.dp

// Fling inertia is mirrored a frame at a time while it decays; between flings the loop just
// idles cheaply rather than spinning at frame rate.
private const val INERTIA_FRAME_MS = 16L
private const val INERTIA_IDLE_MS = 100L

/**
 * Plays the video the user selected in the content list, in the 2D window.
 *
 * Creates a player from [VideoContentViewModel.playbackConfig], opens it, and presents it through
 * the SDK's drop-in [YbVideoView] — which hosts whichever renderer the pipeline selected
 * (`DirectRenderer` for flat content, `ImmersiveRenderer` for the immersive projections).
 *
 * The overlay is the Meta Quest [PlaybackControlsStack] — toggle row, control panel (which carries
 * the back button, title and active camera name) and the camera map — gated on the shared
 * auto-hide state. What it shows comes from [rememberPlaybackState], which the immersive scene's
 * controls panel uses too.
 *
 * For immersive projections the renderer's camera is driven by [ImmersiveTouchController] — a
 * controller-ray drag pans and flings, the thumbstick zooms — with Recenter in the toggle row.
 *
 * Multicamera streams: a control-room mosaic gets the [ControlRoomDrawer] of live miniscreens, and
 * the camera map lays out every other viewpoint, with the control room as its Multiview pin when
 * the stream has one.
 *
 * The toggle row's **Immersive** switch hands the video over to the immersive scene as it is —
 * position, camera, paused or playing, volume (see hybrid/HybridMode.kt). A handoff the other way
 * arrives through [VideoContentViewModel]'s `start*` fields.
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
    val config = viewModel.playbackConfig
    val title = viewModel.selectedVideo?.name ?: "Video"
    // No orientation lock, unlike ybvrmobiledemoapp: a Horizon OS window has no orientation.

    var handle by remember { mutableStateOf<PlayerHandle?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    // A handoff from the immersive scene, read once the player is open (see 1 and 1b).
    var playOnAttach by remember { mutableStateOf(true) }
    var handoffCameraId by remember { mutableStateOf<Int?>(null) }
    var pauseOnceSettled by remember { mutableStateOf(false) }

    // 1. Create + open the player for the selected content.
    LaunchedEffect(config) {
        if (config == null) {
            errorText = "No video selected"
            return@LaunchedEffect
        }
        val (result, h) = YbVideo.createPlayer(config)
        if (result != YbResult.SUCCESS) {
            Log.e(TAG, "createPlayer failed: $result")
            errorText = "Could not open video ($result)"
            return@LaunchedEffect
        }
        val open = YbVideo.openContent(h)
        if (open != YbResult.SUCCESS) {
            Log.e(TAG, "openContent failed: $open")
            YbVideo.destroyPlayer(h)
            errorText = "Could not open video ($open)"
            return@LaunchedEffect
        }
        // Resume as the immersive side left off, once — a later reopen starts fresh. The volume
        // goes on before the handle is published, so the controls read it back as their start.
        viewModel.startPositionMs.takeIf { it > 0L }?.let { YbVideo.Seek(h, it) }
        viewModel.startVolume?.let { h.setVolume(it) }
        // A camera switch only commits on a rendered frame, so a paused handoff that also names a
        // camera plays until the switch has settled, and pauses then (1b).
        val paused = viewModel.startPaused
        handoffCameraId = viewModel.startCameraId
        playOnAttach = !paused || handoffCameraId != null
        pauseOnceSettled = paused && handoffCameraId != null
        viewModel.startCameraId = null
        viewModel.startPositionMs = 0L
        viewModel.startVolume = null
        viewModel.startPaused = false
        handle = h
    }

    // 1b. A handoff from the immersive scene names the camera it was on: ask for it once the player
    // is open. Asked for rather than staged — the 2D pipeline re-selects its renderer itself when
    // the switch commits — and only after opening, because a switch on an OTT stream commits only
    // while the rotation feed (started with the video view below) is running.
    LaunchedEffect(handle) {
        val h = handle ?: return@LaunchedEffect
        val cameraId = handoffCameraId ?: return@LaunchedEffect
        handoffCameraId = null
        if (YbVideo.GetActiveCamera(h)?.id != cameraId) {
            // Suspends until the switch is confirmed or cancelled.
            val result = YbVideo.SwitchCamera(h, cameraId)
            if (result != YbResult.SUCCESS) Log.w(TAG, "handoff SwitchCamera($cameraId): $result")
        }
        if (pauseOnceSettled) {
            pauseOnceSettled = false
            YbVideo.Pause(h)
        }
    }

    // 2. Destroy the player on leave.
    DisposableEffect(Unit) {
        onDispose { handle?.let { YbVideo.destroyPlayer(it) } }
    }

    // 3. Park the output surface while backgrounded. If the surface's consumer stops acquiring
    // buffers the BufferQueue fills within two or three frames, and the renderer's next
    // eglSwapBuffers blocks its GL thread, freezing all rendering (usage guide §9.2).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, handle) {
        val h = handle
        val observer = LifecycleEventObserver { _, event ->
            if (h == null) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> YbVideo.setOutputSurfaceEnabled(h, false)
                Lifecycle.Event.ON_RESUME -> YbVideo.setOutputSurfaceEnabled(h, true)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Everything the controls show — shared with the immersive scene's controls panel.
    val state = rememberPlaybackState(handle, viewModel.selectedVideo, viewModel.usesSignaling)

    // Re-read on every format change: a committed camera switch updates the pipeline's active
    // renderer and fires a format change, so this tracks a switch between a flat and a 360 camera.
    val activeRenderer = remember(handle, state.format, state.playerState) {
        viewModel.activeRenderer()
    }

    // A control-room stream is a server-composited mosaic: one decoded frame carrying the main
    // programme plus every camera. Its miniscreens live in the drawer.
    val isControlRoom = activeRenderer == ActiveRenderer.ControlRoom
    // Re-read as the player settles: signaling is parsed during openContent, but keying this only
    // on isControlRoom would cache whatever the first composition saw.
    val controlRoomCameras = remember(handle, isControlRoom, state.playerState) {
        val h = handle
        if (isControlRoom && h != null) YbVideo.GetCameras(h) else emptyList()
    }

    val controls = remember { ControlsVisibility() }
    LaunchedEffect(controls.visible) { controls.runAutoHide() }

    val h = handle
    val ui = h?.let {
        state.toUi(
            handle = it,
            title = title,
            onBack = { navController.popBackStack() },
            onSwitchMode = {
                // launchImmersive finishes this activity, which disposes the player screen and
                // destroys this player before the immersive side has opened its own.
                (context as? Activity)?.launchImmersive(
                    Handoff.of(
                        video = viewModel.selectedVideo,
                        positionMs = state.positionMs,
                        cameraId = state.activeCamera?.id,
                        paused = state.playerState is PlayerState.Paused,
                        volume = state.volume,
                    )
                )
            },
            keepAlive = controls::keepAlive,
        )
    }

    when {
        errorText != null -> StatusScreen { Text(errorText!!, color = PbcTokens.OnSurface) }
        h == null || ui == null -> StatusScreen { CircularProgressIndicator(color = PbcTokens.Primary) }
        else -> VideoStage(
            context = context,
            handle = h,
            format = state.format,
            ui = ui,
            state = state,
            camera = viewModel.activeImmersiveRenderer?.camera,
            activeRenderer = activeRenderer,
            isStamped = viewModel.isStamped,
            controlRoomCameras = controlRoomCameras,
            controls = controls,
            playOnAttach = playOnAttach,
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
 *   content. Drag / fling / thumbstick move it; for flat streams the same touch handler still runs
 *   but only forwards taps.
 */
@Composable
private fun VideoStage(
    context: Context,
    handle: PlayerHandle,
    format: VideoFormatInfo?,
    ui: PlaybackUi,
    state: PlaybackState,
    camera: ImmersiveCamera?,
    /** Which renderer the SDK has bound — see [VideoContentViewModel.activeRenderer]. */
    activeRenderer: ActiveRenderer,
    /** Whether the stream carries stamp pixels — see [VideoContentViewModel.isStamped]. */
    isStamped: Boolean,
    controlRoomCameras: List<Camera>,
    controls: ControlsVisibility,
    /** Whether to start playback once attached — false for a handoff of a paused video. */
    playOnAttach: Boolean,
) {
    val scope = rememberCoroutineScope()
    val videoView = remember { YbVideoView(context) }
    val onInteract: () -> Unit = controls::keepAlive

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

    // Touch -> camera, and camera angles -> the SDK's viewport reporter. Installed for every
    // stream so tap-to-toggle works uniformly; it no-ops the pan gestures when there is no camera.
    val touch = remember(handle, immersiveCamera) {
        ImmersiveTouchController(context, immersiveCamera, handle, onTap = controls::toggle)
    }
    DisposableEffect(videoView, touch) {
        videoView.setOnTouchListener { v, event ->
            val handled = touch.onTouchEvent(event)
            if (!handled && event.action == MotionEvent.ACTION_UP) v.performClick()
            handled
        }
        // Quest: the controller thumbstick reaches a 2D window as scroll, and is the zoom there.
        videoView.setOnGenericMotionListener { _, event -> touch.onGenericMotionEvent(event) }
        onDispose {
            videoView.setOnTouchListener(null)
            videoView.setOnGenericMotionListener(null)
        }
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
        touch.setIs180(isHalfSphere(format?.geometries?.firstOrNull()))
    }

    LaunchedEffect(handle) {
        videoView.attach(handle)
        if (playOnAttach) YbVideo.Play(handle)
    }
    // detach() before the player is destroyed, so the surface removal isn't racing the renderer's
    // teardown task on the same HandlerThread (immersive-renderer guide §11).
    DisposableEffect(Unit) { onDispose { videoView.detach() } }

    // How the decoded frame maps onto the screen, and whether any of it has to be cropped away.
    LaunchedEffect(format, activeRenderer, isStamped) {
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
    }

    // A stamped frame carries its border of data pixels into the flat path untouched — the
    // pass-through renderer has no shader in which to sample past it — so the video view is laid
    // out STAMP_CROP_SCALE larger than the stage and centred, and the window edge clips the band.
    // Done in layout rather than with the SurfaceView's scaleX/scaleY (ybvrmobiledemoapp's way):
    // a SurfaceView is composited as a layer of its own, and in a Horizon OS window its view
    // transform does not reach that layer, so the band stayed on screen. The other renderers
    // already draw inside the stamp.
    val videoScale =
        if (activeRenderer == ActiveRenderer.Direct && isStamped) STAMP_CROP_SCALE else 1f

    // No clickable here: the video view's touch listener owns the gestures, taps included, so the
    // pan and zoom handling and the tap-to-toggle cannot fight over the same events.
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { videoView },
            modifier = Modifier.fillMaxSize().layout { measurable, constraints ->
                val width = (constraints.maxWidth * videoScale).roundToInt()
                val height = (constraints.maxHeight * videoScale).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(
                        (constraints.maxWidth - width) / 2,
                        (constraints.maxHeight - height) / 2,
                    )
                }
            },
        )

        // The drawer overlays the video rather than resizing it, and stays up independently of the
        // auto-hiding controls — it is navigation, not a transport control.
        if (controlRoomCameras.isNotEmpty()) {
            ControlRoomDrawer(
                handle = handle,
                cameras = controlRoomCameras,
                activeCameraId = state.activeCamera?.id,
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

        // Declared last so its menus win hit-testing over everything beneath (see the stack).
        if (controls.visible) {
            PlaybackControlsStack(
                ui = ui,
                cameraPins = state.cameraPins,
                multiviewPin = state.multiviewPin,
                mapPosterUrl = state.mapPosterUrl,
                // Unlike mobile, the map stays available inside a control room: its Multiview field
                // is how the design marks the room, and its immersive pins are the way back out.
                hasCameraMap = state.hasCameraMap,
                showRecenter = immersiveCamera != null,
                onRecenter = touch::recenter,
                modeSwitch = ModeSwitch("Immersive", PbcIcon.Immersive, ui.onSwitchMode),
                onSelectCamera = { cameraId ->
                    // SwitchCamera suspends: on an OTT stream it updates the viewport selection and
                    // only commits once the decoder confirms, which is why the rotation feed from
                    // ImmersiveTouchController has to keep running.
                    scope.launch { YbVideo.SwitchCamera(handle, cameraId) }
                },
                onInteract = onInteract,
                stackAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = CONTROLS_SIDE_INSET, vertical = CONTROLS_BOTTOM_INSET)
                    // Keep the stack clear of the drawer instead of running underneath it.
                    // Insetting by the drawer's own width holds on any screen size.
                    .padding(end = controlsEndInset),
            )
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
 * Whether [geometry] is one of the three projections the immersive renderer clamps yaw for.
 *
 * Kept deliberately narrow to match `ImmersiveRenderer.onVideoFormatChanged`: dome, fisheye and
 * the cube-map variants are *not* in its set, even though some are visually hemispherical.
 */
private fun isHalfSphere(geometry: Geometry?): Boolean =
    geometry is Geometry.Equirectangular180Mono ||
        geometry is Geometry.Equirectangular180StereoTopBottom ||
        geometry is Geometry.Equirectangular180StereoLeftRight
