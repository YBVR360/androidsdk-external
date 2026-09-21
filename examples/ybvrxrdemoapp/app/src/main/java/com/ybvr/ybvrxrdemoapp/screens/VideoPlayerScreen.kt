package com.ybvr.ybvrxrdemoapp.screens

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.xr.arcore.ArDevice
import androidx.xr.runtime.Config
import androidx.xr.runtime.DeviceTrackingMode
import androidx.xr.runtime.math.Quaternion
import androidx.xr.compose.platform.LocalSession
import androidx.xr.compose.platform.requestFullSpace
import androidx.xr.compose.platform.requestHomeSpace
import kotlinx.coroutines.launch
import androidx.xr.compose.spatial.Subspace
import androidx.xr.compose.subspace.SpatialBox
import androidx.xr.compose.subspace.SpatialExternalSurface
import androidx.xr.compose.subspace.SpatialExternalSurfaceHemisphere
import androidx.xr.compose.subspace.SpatialExternalSurfaceSphere
import androidx.xr.compose.subspace.SpatialPanel
import androidx.xr.compose.subspace.StereoMode
import androidx.xr.compose.subspace.layout.SubspaceModifier
import androidx.xr.compose.subspace.layout.height
import androidx.xr.compose.subspace.layout.offset
import androidx.xr.compose.subspace.layout.width
import com.ybvr.sdk.common.Camera
import com.ybvr.sdk.common.CameraChangeState
import com.ybvr.sdk.common.Geometry
import com.ybvr.sdk.common.MapPresentation
import com.ybvr.sdk.common.PlayerHandle
import java.util.Locale
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import com.ybvr.sdk.common.PlayerState
import com.ybvr.sdk.common.StereoMode as SdkStereoMode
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
import com.ybvr.ybvrxrdemoapp.screens.playbackControls.CameraMapPin
import com.ybvr.ybvrxrdemoapp.screens.playbackControls.CameraMapPopup
import com.ybvr.ybvrxrdemoapp.screens.playbackControls.PbcLabelLarge
import com.ybvr.ybvrxrdemoapp.screens.playbackControls.PbcTokens
import com.ybvr.ybvrxrdemoapp.screens.playbackControls.PlaybackControlsPanel
import com.ybvr.ybvrxrdemoapp.screens.playbackControls.PlaybackToggleBar
import com.ybvr.ybvrxrdemoapp.viewmodels.VideoContentViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private const val TAG = "VideoPlayerScreen"
private const val SEEK_STEP_MS = 10_000L
private const val CONTROLS_IDLE_MS = 5_000L

/** Callbacks + display state a video stage needs, independent of how it hosts the surface. */
private class PlaybackUi(
    val title: String,
    val currentTime: String,
    val duration: String,
    val progress: Float,
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    val volume: Float,
    val onBack: () -> Unit,
    val onPlayPause: () -> Unit,
    val onRewind: () -> Unit,
    val onForward: () -> Unit,
    val onSeek: (Float) -> Unit,
    val onVolumeChange: (Float) -> Unit,
    val onToggleMute: () -> Unit,
    val languages: List<String>,
    val selectedLanguage: String?,
    val onSelectLanguage: (String) -> Unit,
)

/**
 * Plays the video the user selected in the content list.
 *
 * Creates a player from [VideoContentViewModel.playbackConfig] and opens it, then presents it
 * either as an **immersive XR surface** (when running in an XR session — a [Subspace] with a
 * [SpatialExternalSurface] the SDK draws into directly) or, on a phone/2D device, as the SDK's
 * drop-in [YbVideoView]. The [PlaybackControlsPanel] from the Figma mockups is wired to the
 * player's live state in both cases.
 */
@Composable
fun VideoPlayerScreen(
    navController: NavController,
    context: Context,
    viewModel: VideoContentViewModel,
) {
    val config = viewModel.playbackConfig
    val title = viewModel.selectedVideo?.name ?: "Video"
    val isXr = LocalSession.current != null
    val activity = context as? ComponentActivity

    // On XR, enter Full Space for the immersive surface, then return to Home Space on exit so the
    // content-list selector stays a 2D panel. (A top-level Subspace only renders in Full Space.)
    if (isXr && activity != null) {
        DisposableEffect(Unit) {
            activity.lifecycleScope.launch { activity.requestFullSpace() }
            onDispose { activity.lifecycleScope.launch { activity.requestHomeSpace() } }
        }
    }

    var handle by remember { mutableStateOf<PlayerHandle?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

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
        handle = h
    }

    // 2. Destroy the player on leave.
    DisposableEffect(Unit) {
        onDispose { handle?.let { YbVideo.destroyPlayer(it) } }
    }

    // Live playback state.
    val playerState by produceState<PlayerState?>(initialValue = null, handle) {
        val flow = handle?.getPlayerState()
        if (flow != null) flow.collect { value = it } else value = null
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

    // Available audio languages (BCP-47 tags) from the active camera's signaling audio channels.
    // Falls back to the device language so the menu is populated even for streams without track
    // metadata. NOTE: the SDK has no runtime audio-track switch API yet, so selecting a language
    // only updates the UI — see onSelectLanguage.
    val audioLanguages = remember(handle, playerState) {
        val hh = handle
        val tags = if (hh != null) {
            YbVideo.GetActiveCamera(hh)?.audioChannels
                ?.map { it.language }?.filter { it.isNotBlank() }?.distinct().orEmpty()
        } else emptyList()
        tags.ifEmpty { listOf(Locale.getDefault().language) }
    }
    var selectedLanguage by remember(handle) { mutableStateOf<String?>(null) }

    // Controls visibility with auto-hide: once shown, the panel stays up until there has been no
    // interaction for CONTROLS_IDLE_MS. [keepAlive] refreshes the last-interaction timestamp; the
    // loop hides only when the idle gap is actually reached. lastInteraction is a plain holder (not
    // Compose state) so refreshing it on every pointer move — via the controls' pointer observer —
    // doesn't recompose the whole player subtree.
    var controlsVisible by remember { mutableStateOf(true) }
    val lastInteraction = remember { longArrayOf(SystemClock.uptimeMillis()) }
    val keepAlive: () -> Unit = { lastInteraction[0] = SystemClock.uptimeMillis() }
    LaunchedEffect(controlsVisible) {
        if (!controlsVisible) return@LaunchedEffect
        keepAlive()
        while (isActive) {
            val idle = SystemClock.uptimeMillis() - lastInteraction[0]
            if (idle >= CONTROLS_IDLE_MS) { controlsVisible = false; break }
            delay(CONTROLS_IDLE_MS - idle)
        }
    }
    val onToggleControls: () -> Unit = { controlsVisible = !controlsVisible }

    val h = handle
    val ui = h?.let {
        PlaybackUi(
            title = title,
            currentTime = formatTime(positionMs),
            duration = formatTime(durationMs),
            progress = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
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
            onVolumeChange = { v ->
                keepAlive()
                val clamped = v.coerceIn(0f, 1f)
                volume = clamped
                if (clamped > 0f) lastNonZeroVolume = clamped
                it.setVolume(clamped)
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
            languages = audioLanguages,
            selectedLanguage = selectedLanguage ?: audioLanguages.firstOrNull(),
            onSelectLanguage = { tag ->
                keepAlive()
                selectedLanguage = tag
                // Placeholder: the SDK exposes no runtime audio-track switch yet, so this only
                // updates the UI. Wire to a SelectAudioLanguage(handle, tag) call once it exists.
                Log.i(TAG, "Language selected: $tag (UI only — no SDK runtime switch API yet)")
            },
        )
    }

    when {
        errorText != null -> StatusScreen { Text(errorText!!, color = PbcTokens.OnSurface) }
        h == null || ui == null -> StatusScreen { CircularProgressIndicator(color = PbcTokens.Primary) }
        isXr -> ImmersiveVideoStage(
            handle = h,
            ui = ui,
            controlsVisible = controlsVisible,
            onToggleControls = onToggleControls,
            onInteract = keepAlive,
        )
        else -> FlatVideoStage(
            context = context,
            handle = h,
            ui = ui,
            controlsVisible = controlsVisible,
            onToggleControls = onToggleControls,
            onInteract = keepAlive,
        )
    }
}

/**
 * Immersive path: the SDK draws directly into a spatial surface whose **shape is chosen from the
 * signaling-derived geometry** ([VideoFormatInfo.geometries]) — a flat quad, a 180° hemisphere,
 * or a 360° sphere — recreated via [key] when the projection changes. Cube-map / adaptive
 * projections are shown as unsupported (never faked as equirectangular). A transparent overlay
 * panel takes ray taps to toggle the controls and, for multicam streams, offers a camera switcher
 * wired to [YbVideo.SwitchCamera].
 */
@Composable
private fun ImmersiveVideoStage(
    handle: PlayerHandle,
    ui: PlaybackUi,
    controlsVisible: Boolean,
    onToggleControls: () -> Unit,
    onInteract: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val session = LocalSession.current

    // Head pose → UpdateRotation (XR guide §6). OTT/DASH streams are viewport-adaptive AND, more
    // importantly here, a camera switch only *commits* when the viewport-change reporter closes —
    // which is driven by this rotation feed. Without it, SwitchCamera stays pending and the SDK
    // cancels it after CAMERA_SWITCH_TIMEOUT_MS (~10s), reverting to the previous camera (e.g.
    // 180 → back to flat). Feeding rotation lets the switch confirm and stick.
    if (session != null) {
        LaunchedEffect(handle, session) {
            runCatching {
                session.configure(
                    Config.Builder(session.config)
                        .setDeviceTracking(DeviceTrackingMode.SPATIAL)
                        .build()
                )
            }
            ArDevice.getInstance(session).state.collect { state ->
                val (yaw, pitch, roll) = state.devicePose.rotation.toYawPitchRollDegrees()
                YbVideo.UpdateRotation(handle, yaw, pitch, roll)
            }
        }
    }

    // The decoded video format (geometry / stereo / size / active camera) — the SDK's contract for
    // what the pixels mean. Emits on camera, geometry, and stereo changes.
    val format by produceState<VideoFormatInfo?>(initialValue = null, handle) {
        val flow = YbVideo.GetVideoFormatState(handle)
        if (flow != null) flow.collect { value = it } else value = YbVideo.GetVideoFormat(handle)
    }
    val geometries = format?.geometries ?: emptyList()
    // Control-room streams (a server-composited main + miniscreens mosaic) get a dedicated
    // multi-surface stage; the SDK's ControlRoomRenderer crops each region to its own surface.
    val isControlRoom = Geometry.ControlRoom in geometries || Geometry.ControlRoomV2 in geometries
    val controlRoomCameras = remember(handle, format, isControlRoom) {
        if (isControlRoom) YbVideo.GetCameras(handle) else emptyList()
    }
    val shape = shapeFor(geometries)
    val stereo = stereoFor(format?.stereoMode ?: SdkStereoMode.Mono)
    val vw = format?.width?.takeIf { it > 0 } ?: 1920
    val vh = format?.height?.takeIf { it > 0 } ?: 1080

    // Camera-change lifecycle — the SDK's purpose-built signal for switch feedback. It emits
    // Pending(incoming) immediately on tap, then Confirmed / Cancelled. Drive the map/mini
    // highlight from this so it updates the instant a camera is selected: the format flow only
    // carries the active camera and can lag a viewport-based switch (video changes before the
    // format re-emits the new activeCamera), which left the highlight stuck on the old camera.
    val cameraChange by produceState<CameraChangeState>(CameraChangeState.Idle, handle) {
        val flow = YbVideo.GetCameraChangeState(handle) ?: return@produceState
        flow.collect { value = it }
    }
    val activeCameraId = remember(handle, format, cameraChange) {
        when (val c = cameraChange) {
            is CameraChangeState.Pending -> c.incoming.id
            is CameraChangeState.Confirmed -> c.camera.id
            is CameraChangeState.Cancelled -> c.restoredCamera.id
            CameraChangeState.Idle -> format?.activeCamera?.id ?: YbVideo.GetActiveCamera(handle)?.id
        }
    }
    // Camera map from signaling: one pin per Point-of-View at its real (normalized) position,
    // over the MapPresentation poster.
    val mapPresentation = remember(handle) { YbVideo.GetMapPresentation(handle) }
    val cameraPins = remember(handle, format, activeCameraId, mapPresentation) {
        val povs = YbVideo.GetPointsOfView(handle).filter { it.isEnabled }.sortedBy { it.sortingIndex }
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
                selected = pov.cameraId == activeCameraId,
                x = px.coerceIn(0f, 1f),
                y = py.coerceIn(0f, 1f),
            )
        }
    }
    val posterUrl = mapPresentation
        ?.let { it.mobilePosterUrl.ifBlank { null } ?: it.posterUrl.ifBlank { null } }
    // Camera-map button/popup shown only when there are 2+ viewpoints to choose between. A single
    // Point-of-View (e.g. a control-room stream whose one POV just points at the control room —
    // switching happens via the miniscreens) offers no choice, so the map is suppressed.
    val hasCameraMap = cameraPins.size > 1
    var cameraMapVisible by remember { mutableStateOf(false) }

    val onSurfaceReady: (android.view.Surface) -> Unit = { surface ->
        val r = YbVideo.setOutputSurface(handle, surface, vw, vh)
        if (r != YbResult.SUCCESS) Log.w(TAG, "setOutputSurface: $r")
        YbVideo.Play(handle)
    }

    Subspace {
        SpatialBox(modifier = SubspaceModifier.width(1280.dp).height(720.dp)) {
            if (isControlRoom) {
                // Control-room stage: main screen (crop slot 0) + one miniscreen per camera, each
                // hosted as a SurfaceView in a SpatialPanel (the presentation path that works on XR
                // — app-GL renders into a SurfaceView, unlike SurfaceEntity/SpatialExternalSurface).
                ControlRoomSurfaces(
                    handle = handle,
                    cameras = controlRoomCameras,
                    activeCameraId = activeCameraId,
                    onSelect = { id -> onInteract(); scope.launch { YbVideo.SwitchCamera(handle, id) } },
                )
            } else key(shape, stereo) {
                // Recreate the surface whenever the projection (shape or stereo split) changes.
                when (shape) {
                    SurfaceShape.Sphere -> SpatialExternalSurfaceSphere(stereoMode = stereo) {
                        onSurfaceCreated(onSurfaceReady)
                        onSurfaceDestroyed { YbVideo.removeOutputSurface(handle) }
                    }
                    SurfaceShape.Hemisphere -> SpatialExternalSurfaceHemisphere(stereoMode = stereo) {
                        onSurfaceCreated(onSurfaceReady)
                        onSurfaceDestroyed { YbVideo.removeOutputSurface(handle) }
                    }
                    SurfaceShape.Quad -> SpatialExternalSurface(
                        stereoMode = stereo,
                        modifier = SubspaceModifier.width(1280.dp).height(720.dp),
                    ) {
                        onSurfaceCreated(onSurfaceReady)
                        onSurfaceDestroyed { YbVideo.removeOutputSurface(handle) }
                    }
                    SurfaceShape.Unsupported -> Unit // no surface — projection has no XR shape
                }
            }

            // Transparent overlay: tap toggles controls; hosts the unsupported notice, an optional
            // camera switcher, and the control panel.
            SpatialPanel(modifier = SubspaceModifier.width(1280.dp).height(720.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onToggleControls() }
                        .padding(bottom = 70.dp),
                ) {
                    if (shape == SurfaceShape.Unsupported) {
                        Text(
                            text = "This camera's projection isn't supported in XR yet.",
                            color = PbcTokens.OnSurface,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                    if (controlsVisible) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                // Any tap/drag on the controls keeps them alive (Initial pass,
                                // non-consuming, so buttons/slider still work).
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitPointerEvent(PointerEventPass.Initial)
                                            onInteract()
                                        }
                                    }
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            // Toggle bar (Figma node 84:7952): the Camera-Map button, shown when the
                            // stream publishes Points-of-View. (The Multiview / Immersive-View mode
                            // toggle is not used.)
                            if (hasCameraMap) {
                                PlaybackToggleBar(
                                    showCameraMap = true,
                                    cameraMapSelected = cameraMapVisible,
                                    onCameraMap = { cameraMapVisible = !cameraMapVisible },
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            PlaybackControlsPanel(
                                title = ui.title,
                                currentTime = ui.currentTime,
                                duration = ui.duration,
                                progress = ui.progress,
                                isPlaying = ui.isPlaying,
                                isBuffering = ui.isBuffering,
                                volume = ui.volume,
                                showVolumeSlider = false,
                                onBack = ui.onBack,
                                onPlayPause = ui.onPlayPause,
                                onRewind = ui.onRewind,
                                onForward = ui.onForward,
                                onSeek = ui.onSeek,
                                onVolumeChange = ui.onVolumeChange,
                                onToggleMute = ui.onToggleMute,
                                languages = ui.languages,
                                selectedLanguage = ui.selectedLanguage,
                                onSelectLanguage = ui.onSelectLanguage,
                            )
                            // Camera-map popup sits below the control window (Figma node 122:12367).
                            if (hasCameraMap && cameraMapVisible) {
                                Spacer(Modifier.height(8.dp))
                                CameraMapPopup(
                                    pins = cameraPins,
                                    posterUrl = posterUrl,
                                    onSelect = { id -> onInteract(); scope.launch { YbVideo.SwitchCamera(handle, id) } },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─── Control room ────────────────────────────────────────────────────────────
// A control-room stream is one composite frame (server-tiled mosaic). The SDK's
// ControlRoomRenderer (supportsMultiSurface) crops each region to its own output surface: the
// main screen takes crop slot 0 (MAIN_SURFACE), and each miniscreen takes slots 1..N in the order
// surfaces are registered — which we register in signaling camera order. v1 vs v2 differ only in
// the composite's internal layout, which the renderer handles; the UI here is identical for both.

// Layout in dp, tuned to the Figma control-room frame (node 84:7968): main centered and lifted up,
// mini columns flanking it, controls below. Sizes are 16:9 (the video crops are 16:9). Each column
// stacks ceil(N/2) / floor(N/2) miniscreens.
private const val CR_MAIN_W = 900f
private const val CR_MAIN_H = 506f
private const val CR_MINI_W = 260f
private const val CR_MINI_H = 146f
private const val CR_MINI_GAP_Y = 16f
private const val CR_GAP_X = 28f
// Horizontal distance from center to a mini column center: half the main + gap + half a mini
// (≈608, matching the Figma left/right column offset from the frame center).
private const val CR_SIDE_X = CR_MAIN_W / 2f + CR_GAP_X + CR_MINI_W / 2f
// Lift the whole video cluster up so the (bottom-anchored) controls panel sits below it, as in Figma.
private const val CR_CLUSTER_Y = 150f
// Miniscreens sit slightly in front of the transparent controls overlay so their taps aren't
// intercepted by it (the overlay spans the full box and handles tap-to-toggle over the main).
private const val CR_MINI_Z = 4f
// Surface pixel dimensions passed to the renderer's glViewport (XR guide §7): the main crop is
// the atlas main region, each mini a 320×180 tile. Aspect matches the dp panels above.
private const val CR_MAIN_PX_W = 1952
private const val CR_MAIN_PX_H = 1098
private const val CR_MINI_PX_W = 320
private const val CR_MINI_PX_H = 180

/**
 * Emits the control-room windows inside a [SpatialBox]: a centered main screen plus one miniscreen
 * per camera, split into left (even index) and right (odd index) vertical columns flanking the
 * main screen — mirroring the reference client and the Figma control-room layout.
 *
 * Each window is a plain [android.view.SurfaceView] hosted in a [SpatialPanel] (via [AndroidView]),
 * NOT a [SpatialExternalSurface]. The `ControlRoomRenderer` GL-blits its crop into the SurfaceView's
 * surface, and the panel composites that into 3D — the presentation path that actually works on XR
 * (`SurfaceEntity`/`SpatialExternalSurface` only display decoder output, never app-GL). The main
 * surface uses the default MAIN key + drives playback; minis key by camera id (`cam-<id>`) → crop
 * slots 1..N. Once all register, [YbVideo.refreshVideoFormat] derives the crops. The panels also
 * host the tap targets that promote a mini to the main screen via [YbVideo.SwitchCamera].
 */
@Composable
private fun ControlRoomSurfaces(
    handle: PlayerHandle,
    cameras: List<Camera>,
    activeCameraId: Int?,
    onSelect: (Int) -> Unit,
) {
    // Re-derive crop rects once every surface (main + one per camera) has registered a slot.
    val expected = cameras.size + 1
    var registered by remember(handle, expected) { mutableStateOf(0) }
    LaunchedEffect(registered, expected, handle) {
        if (expected > 0 && registered >= expected) YbVideo.refreshVideoFormat(handle)
    }

    // Main screen — crop slot 0 (default MAIN key). This surface also drives playback.
    SpatialPanel(
        modifier = SubspaceModifier.width(CR_MAIN_W.dp).height(CR_MAIN_H.dp)
            .offset(y = CR_CLUSTER_Y.dp),
    ) {
        ControlRoomWindow(
            handle = handle,
            surfaceKey = null,
            pxW = CR_MAIN_PX_W, pxH = CR_MAIN_PX_H,
            play = true,
            onRegistered = { registered++ },
            onUnregistered = { registered-- },
        )
    }

    // One miniscreen per camera — crop slots 1..N in signaling order.
    cameras.forEachIndexed { i, cam ->
        val key = "cam-${cam.id}"
        val (offX, offY) = miniOffset(i, cameras.size)
        SpatialPanel(
            modifier = SubspaceModifier.width(CR_MINI_W.dp).height(CR_MINI_H.dp)
                .offset(x = offX, y = offY, z = CR_MINI_Z.dp),
        ) {
            ControlRoomWindow(
                handle = handle,
                surfaceKey = key,
                pxW = CR_MINI_PX_W, pxH = CR_MINI_PX_H,
                play = false,
                onRegistered = { registered++ },
                onUnregistered = { registered-- },
                label = cam.name,
                selected = cam.id == activeCameraId,
                onClick = { onSelect(cam.id) },
            )
        }
    }
}

/**
 * A single control-room window: a [SurfaceView] whose surface is handed to the SDK under [surfaceKey]
 * (null → default MAIN key), so the `ControlRoomRenderer` renders that crop into it. The surface is
 * pinned to [pxW]×[pxH] (matching the renderer's glViewport) via [android.view.SurfaceHolder.setFixedSize].
 * For a miniscreen ([label] non-null), a bottom scrim + name + tap target overlay the video.
 */
@Composable
private fun ControlRoomWindow(
    handle: PlayerHandle,
    surfaceKey: String?,
    pxW: Int,
    pxH: Int,
    play: Boolean,
    onRegistered: () -> Unit,
    onUnregistered: () -> Unit,
    label: String? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                android.view.SurfaceView(ctx).apply {
                    holder.setFixedSize(pxW, pxH)
                    holder.addCallback(object : android.view.SurfaceHolder.Callback {
                        override fun surfaceCreated(h: android.view.SurfaceHolder) {
                            val r = if (surfaceKey == null)
                                YbVideo.setOutputSurface(handle, h.surface, pxW, pxH)
                            else YbVideo.setOutputSurface(handle, h.surface, pxW, pxH, surfaceKey)
                            if (r != YbResult.SUCCESS) Log.w(TAG, "control-room ${surfaceKey ?: "main"} setOutputSurface: $r")
                            if (play) YbVideo.Play(handle)
                            onRegistered()
                        }
                        override fun surfaceChanged(h: android.view.SurfaceHolder, f: Int, w: Int, ht: Int) {}
                        override fun surfaceDestroyed(h: android.view.SurfaceHolder) {
                            if (surfaceKey == null) YbVideo.removeOutputSurface(handle)
                            else YbVideo.removeOutputSurface(handle, surfaceKey)
                            onUnregistered()
                        }
                    })
                }
            },
        )
        if (label != null) {
            MiniScreenOverlay(name = label, selected = selected, onClick = onClick ?: {})
        }
    }
}

/** Spatial offset for miniscreen [index] of [total]: even → left column, odd → right, stacked. */
private fun miniOffset(index: Int, total: Int): Pair<Dp, Dp> {
    val onLeft = index % 2 == 0
    val sideCount = if (onLeft) (total + 1) / 2 else total / 2
    val sideIndex = index / 2
    val x = if (onLeft) -CR_SIDE_X else CR_SIDE_X
    val stackHeight = sideCount * CR_MINI_H + (sideCount - 1) * CR_MINI_GAP_Y
    val y = CR_CLUSTER_Y + stackHeight / 2f - CR_MINI_H / 2f - sideIndex * (CR_MINI_H + CR_MINI_GAP_Y)
    return x.dp to y.dp
}

/** Transparent overlay for a control-room miniscreen: bottom scrim + camera name, tap to select. */
@Composable
private fun MiniScreenOverlay(name: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))
            )
        )
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Text(name, color = PbcTokens.OnSurface, style = PbcLabelLarge)
            if (selected) {
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth(0.4f).height(4.dp).background(PbcTokens.Primary))
            }
        }
        if (selected) Box(Modifier.fillMaxSize().border(2.dp, PbcTokens.Primary))
    }
}

/** 2D path: the SDK's drop-in [YbVideoView], with the controls overlaid. Tap toggles controls. */
@Composable
private fun FlatVideoStage(
    context: Context,
    handle: PlayerHandle,
    ui: PlaybackUi,
    controlsVisible: Boolean,
    onToggleControls: () -> Unit,
    onInteract: () -> Unit,
) {
    val videoView = remember { YbVideoView(context) }

    LaunchedEffect(handle) {
        videoView.attach(handle)
        YbVideo.Play(handle)
    }
    DisposableEffect(Unit) { onDispose { videoView.detach() } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onToggleControls() }
    ) {
        AndroidView(factory = { videoView }, modifier = Modifier.fillMaxSize())
        if (controlsVisible) {
            PlaybackControlsPanel(
                // Extra bottom room so the volume popover under the panel isn't clipped. Any
                // tap/drag on the controls keeps them alive (Initial pass, non-consuming).
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 84.dp)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(PointerEventPass.Initial)
                                onInteract()
                            }
                        }
                    },
                title = ui.title,
                currentTime = ui.currentTime,
                duration = ui.duration,
                progress = ui.progress,
                isPlaying = ui.isPlaying,
                        isBuffering = ui.isBuffering,
                        volume = ui.volume,
                showVolumeSlider = false,
                onBack = ui.onBack,
                onPlayPause = ui.onPlayPause,
                onRewind = ui.onRewind,
                onForward = ui.onForward,
                        onSeek = ui.onSeek,
                        onVolumeChange = ui.onVolumeChange,
                        onToggleMute = ui.onToggleMute,
                        languages = ui.languages,
                        selectedLanguage = ui.selectedLanguage,
                        onSelectLanguage = ui.onSelectLanguage,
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

/** Normalizes a coordinate into [0,1] across [min,max]; centers if the range is degenerate. */
private fun normalize(v: Float, min: Float, max: Float): Float =
    if (max > min) (v - min) / (max - min) else 0.5f

/**
 * Tait–Bryan Y-X-Z extraction of a head-pose quaternion into (yaw, pitch, roll) degrees (XR guide
 * §6). yaw is negated because Android XR is Y-up / −Z-forward (positive rotation about +Y turns the
 * viewer left) while the SDK expects yaw positive = right. Signs are worth a one-time on-device
 * check (turn right → yaw should increase).
 */
private fun Quaternion.toYawPitchRollDegrees(): Triple<Float, Float, Float> {
    val sinPitch = (2f * (w * x - y * z)).coerceIn(-1f, 1f) // clamped: gimbal lock at ±90°
    val pitch = asin(sinPitch)
    val yaw = atan2(2f * (x * z + w * y), 1f - 2f * (x * x + y * y))
    val roll = atan2(2f * (x * y + w * z), 1f - 2f * (x * x + z * z))
    return Triple(
        -Math.toDegrees(yaw.toDouble()).toFloat(),
        Math.toDegrees(pitch.toDouble()).toFloat(),
        Math.toDegrees(roll.toDouble()).toFloat(),
    )
}

/**
 * Projects a Point-of-View world position onto the camera-map field using the MapPresentation
 * transform. The poster is placed in the world centered at [MapPresentation.positionOffset],
 * rotated by [MapPresentation.rotationOffset] and sized by [MapPresentation.scale]; a POV is
 * projected by inverting that placement in the top-down x/z plane. Returns normalized (x, y) in
 * [0,1], where (0,0) is the field's top-left and +z maps toward the top.
 *
 * Assumes `scale` is the map's full extent (map-local coords span [-0.5, 0.5]) and `rotationOffset`
 * is degrees about the vertical (y) axis. Unverified against a live multicam stream — if pins come
 * out mirrored/rotated, flip the axis/sign here.
 */
private fun projectOntoMap(pos: Triple<Float, Float, Float>, map: MapPresentation): Pair<Float, Float> {
    val sx = map.scale.first.takeIf { it != 0f } ?: 1f
    val sz = map.scale.third.takeIf { it != 0f } ?: 1f
    val lx = (pos.first - map.positionOffset.first) / sx
    val lz = (pos.third - map.positionOffset.third) / sz
    val theta = Math.toRadians(-map.rotationOffset.second.toDouble())
    val c = cos(theta); val s = sin(theta)
    val rx = (lx * c - lz * s).toFloat()
    val rz = (lx * s + lz * c).toFloat()
    return (rx + 0.5f) to (0.5f - rz)
}

/** Display shape for a set of camera projections (XR guide §4). */
private enum class SurfaceShape { Quad, Hemisphere, Sphere, Unsupported }

/**
 * Maps the SDK's signaling-derived [Geometry] list to the spatial surface shape the host should
 * draw. First recognized geometry wins. Cube maps / adaptive projections / fisheye have no XR
 * shape — reported as [SurfaceShape.Unsupported] rather than faked as equirectangular. An empty
 * list (plain stream with no signaling) is treated as a flat quad.
 */
private fun shapeFor(geometries: List<Geometry>): SurfaceShape {
    if (geometries.isEmpty()) return SurfaceShape.Quad
    for (g in geometries) {
        when (g) {
            Geometry.Equirectangular360Mono,
            Geometry.Equirectangular360StereoTopBottom,
            Geometry.Equirectangular360StereoLeftRight,
            Geometry.Globe -> return SurfaceShape.Sphere

            Geometry.Equirectangular180Mono,
            Geometry.Equirectangular180StereoTopBottom,
            Geometry.Equirectangular180StereoLeftRight,
            Geometry.EquidomeMono,
            Geometry.EquidomeStereoBothEyes,
            Geometry.Dome -> return SurfaceShape.Hemisphere

            Geometry.FlatMono,
            Geometry.FlatStereoTopBottom,
            Geometry.FlatStereoLeftRight,
            Geometry.ControlRoom,
            Geometry.ControlRoomV2 -> return SurfaceShape.Quad

            else -> {} // cube map / adaptive / fisheye / custom — keep scanning
        }
    }
    return SurfaceShape.Unsupported
}

/** Maps the SDK stereo mode to the Compose-XR stereo split (LeftRight == SideBySide). */
private fun stereoFor(mode: SdkStereoMode): StereoMode = when (mode) {
    SdkStereoMode.Mono -> StereoMode.Mono
    SdkStereoMode.TopBottom -> StereoMode.TopBottom
    SdkStereoMode.LeftRight -> StereoMode.SideBySide
}

/** Formats a millisecond position as m:ss (or h:mm:ss for long content). */
private fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%02d:%02d".format(minutes, seconds)
}
