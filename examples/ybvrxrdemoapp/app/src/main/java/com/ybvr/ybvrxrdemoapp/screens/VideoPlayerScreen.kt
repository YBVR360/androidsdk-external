package com.ybvr.ybvrxrdemoapp.screens

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.rememberUpdatedState
import androidx.xr.compose.subspace.layout.InteractionPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.xr.compose.platform.LocalSpatialCapabilities
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import com.ybvr.android.exoplr2avp.ui.AspectRatioFrameLayout
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.ybvr.sdk.common.TrackSelectionState
import com.ybvr.sdk.core.YbVideoSubtitleListener
import com.ybvr.ybvrxrdemoapp.ui.theme.Roboto
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.res.painterResource
import com.ybvr.ybvrxrdemoapp.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import androidx.xr.compose.subspace.layout.SpatialRoundedCornerShape
import androidx.xr.compose.subspace.layout.SubspaceModifier
import androidx.xr.compose.subspace.layout.height
import androidx.xr.compose.subspace.layout.offset
import androidx.xr.compose.subspace.layout.width
import com.ybvr.sdk.common.Camera
import com.ybvr.sdk.common.CameraChangeState
import com.ybvr.sdk.common.Geometry
import com.ybvr.sdk.common.MapPresentation
import com.ybvr.sdk.common.PlayerHandle
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import com.ybvr.sdk.common.PlayerState
import com.ybvr.sdk.common.StampCrop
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
import com.ybvr.ybvrxrdemoapp.screens.playbackControls.TrackMenu
import com.ybvr.ybvrxrdemoapp.screens.playbackControls.closeMenuOnPress
import com.ybvr.ybvrxrdemoapp.screens.playbackControls.keepControlsAlive
import com.ybvr.ybvrxrdemoapp.screens.playbackControls.PbcLabelLarge
import com.ybvr.ybvrxrdemoapp.navigation.AppScreens
import com.ybvr.ybvrxrdemoapp.screens.playbackControls.PbcTokens
import com.ybvr.ybvrxrdemoapp.utils.LocalToastController
import com.ybvr.ybvrxrdemoapp.screens.playbackControls.PlaybackControlsPanel
import com.ybvr.ybvrxrdemoapp.screens.playbackControls.PlaybackToggleBar
import com.ybvr.ybvrxrdemoapp.viewmodels.VideoContentViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private const val TAG = "VideoPlayerScreen"
private const val SEEK_STEP_MS = 10_000L
private const val CONTROLS_IDLE_MS = 5_000L

/**
 * How close to the end of a live window still counts as "at the live edge".
 *
 * Needs slack: the position is polled rather than observed, and a live edge advances a segment at
 * a time, so playback that is caught up still trails the window's end by a few seconds.
 */
private const val LIVE_EDGE_TOLERANCE_MS = 5_000L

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
    /** False when the stream offers no audio track worth choosing between. */
    val audioAvailable: Boolean,
    val selectedLanguage: String?,
    val onSelectLanguage: (String) -> Unit,
    val subtitleLanguages: List<String>,
    /** False when the stream offers no subtitle track worth choosing between. */
    val subtitlesAvailable: Boolean,
    /** The active subtitle track, or null when subtitles are off — they are opt-in. */
    val selectedSubtitle: String?,
    /** Selects a subtitle track, or turns subtitles off when passed null. */
    val onSelectSubtitle: (String?) -> Unit,
    /** True for a live stream. */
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
 * Creates a player from [VideoContentViewModel.buildPlaybackConfig] and opens it, then presents it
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
    // A configuration of this player's own. Destroying a player releases its pipeline's renderers,
    // so one reused by a second player would hand it dead renderers (APP-11 on mobile). Remembered,
    // so recompositions keep the one this player opened with.
    val config = remember { viewModel.buildPlaybackConfig() }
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

    // 3. Pause while the viewer is away and resume on return if it was playing, as the mobile and
    // Quest samples do. Each signal below reports one way of being away; PlaybackGate pauses and
    // resumes once however many overlap. It also starts playback, when the first surface arrives.
    val gate = remember(handle) { handle?.let(::PlaybackGate) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, gate) {
        val g = gate ?: return@DisposableEffect onDispose {}
        // The headset off or in standby, the app closed or switched away. On a phone, only once it
        // is out of sight (ON_STOP), as in the mobile sample; on XR as soon as it pauses, since
        // standby is not certain to stop it.
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> if (isXr) g.setAway(PlaybackGate.Away.ActivityPaused, true)
                Lifecycle.Event.ON_RESUME -> if (isXr) g.setAway(PlaybackGate.Away.ActivityPaused, false)
                Lifecycle.Event.ON_STOP -> if (!isXr) g.setAway(PlaybackGate.Away.ActivityPaused, true)
                Lifecycle.Event.ON_START -> if (!isXr) g.setAway(PlaybackGate.Away.ActivityPaused, false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (isXr) {
        // Out of Full Space the player's Subspace is not drawn, so the video vanishes; without this
        // its audio would carry on. Covers the system taking the app back to Home Space.
        val inFullSpace = LocalSpatialCapabilities.current.isSpatialUiEnabled
        LaunchedEffect(gate, inFullSpace) {
            gate?.setAway(PlaybackGate.Away.OutOfFullSpace, !inFullSpace)
        }
        // Window focus is not a signal here, unlike on Quest (APP-13): in Full Space it moves to
        // the app's own panels whenever they are used, and the system menu pauses the activity.
    }

    // Live playback state.
    val playerState by produceState<PlayerState?>(initialValue = null, handle) {
        val flow = handle?.getPlayerState()
        if (flow != null) flow.collect { value = it } else value = null
    }
    LaunchedEffect(playerState) {
        (playerState as? PlayerState.Error)?.let { closeWithError("playback error: ${it.message}") }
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

    // The active camera, re-derived as the format changes: a camera switch can change which
    // audio and subtitle tracks signaling declares.
    val trackFormat by produceState<VideoFormatInfo?>(initialValue = null, handle) {
        val hh = handle ?: return@produceState
        YbVideo.GetVideoFormatState(hh)?.collect { value = it }
    }
    val activeCamera = remember(handle, playerState, trackFormat) {
        trackFormat?.activeCamera ?: handle?.let { YbVideo.GetActiveCamera(it) }
    }

    // Live state. `isLive` is the SDK echoing back what ContentConfig was opened with; timeshift
    // has no SDK equivalent, so the catalogue declares it (see Video.allowsTimeshift).
    val isLive = trackFormat?.isLive == true
    val timeshiftAllowed = isLive && viewModel.selectedVideo?.allowsTimeshift == true
    // A continuous stream has no start to count from, so the elapsed label is dropped. Absent in
    // the catalogue means a bounded event, which is the commoner case.
    val isContinuousLive = isLive && viewModel.selectedVideo?.isContinuousLive == true
    // With no timeshift there is only one position, so playback is always at the edge. Otherwise
    // compare against the end of the DVR window; a window of unknown length (-1) reads as the edge.
    val atLiveEdge = !timeshiftAllowed ||
        durationMs <= 0L ||
        (durationMs - positionMs) <= LIVE_EDGE_TOLERANCE_MS

    // A finished video closes, back to the library, as in the mobile and Quest samples (APP-2). A
    // live stream stays open. Pops this screen by route, so a Back tapped as the video ends cannot
    // pop the library too.
    LaunchedEffect(playerState, isLive) {
        if (playerState is PlayerState.Ended && !isLive) {
            navController.popBackStack(AppScreens.VideoPlayerScreen.route, inclusive = true)
        }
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
        val hh = handle ?: return@remember emptyList()
        if (usesSignaling) {
            activeCamera?.audioChannels?.map { it.language }?.filter { it.isNotBlank() }
                .orEmpty().distinct()
        } else {
            YbVideo.GetAudioTracks(hh).distinct()
        }
    }
    val subtitleLanguages = remember(handle, playerState, activeCamera, usesSignaling) {
        val hh = handle ?: return@remember emptyList()
        if (usesSignaling) {
            activeCamera?.subtitles?.map { it.language }?.filter { it.isNotBlank() }
                .orEmpty().distinct()
        } else {
            YbVideo.GetSubtitleTracks(hh).distinct()
        }
    }
    // When is each button worth offering?
    //
    //  - Audio: only with more than one language to choose between, signalled or not. A single
    //    track is what the stream plays anyway, so there is nothing to choose.
    //  - Subtitles, signalled: any declared track counts, since even one is a choice: on or off.
    //  - Subtitles, unsignalled: a detected list needs more than one entry.
    val audioAvailable = audioLanguages.size > 1
    val subtitlesAvailable =
        if (usesSignaling) subtitleLanguages.isNotEmpty() else subtitleLanguages.size > 1

    // What the player actually settled on, which is not always what was asked for: ExoPlayer
    // falls back to the manifest default when no audio preference matches, and selects no text
    // track at all when a subtitle preference is unavailable.
    //
    // Observed rather than read back after a request. A preference is applied asynchronously and
    // how long it takes depends on whether the track is already buffered, so any fixed read-back
    // delay is either too short to be correct or too long to feel immediate.
    val trackSelection by produceState(TrackSelectionState(), handle) {
        val hh = handle ?: return@produceState
        val flow = YbVideo.GetTrackSelectionState(hh) ?: return@produceState
        flow.collect { value = it }
    }

    // Controls visibility with auto-hide: once shown, the panel stays up until there has been no
    // interaction for CONTROLS_IDLE_MS. [keepAlive] refreshes the last-interaction timestamp; the
    // loop hides only when the idle gap is actually reached. lastInteraction is a plain holder (not
    // Compose state) so refreshing it on every pointer move — via the controls' pointer observer —
    // doesn't recompose the whole player subtree.
    var controlsVisible by remember { mutableStateOf(true) }
    val lastInteraction = remember { longArrayOf(SystemClock.uptimeMillis()) }
    val keepAlive: () -> Unit = { lastInteraction[0] = SystemClock.uptimeMillis() }
    // The open audio or subtitles menu. It stays open through any number of selections; it closes
    // on its own button, on the other menu's (which opens instead), on any other control, on a tap
    // outside the controls, and on Back.
    val menuState = remember { mutableStateOf(TrackMenu.None) }
    var openMenu by menuState
    val menuOpen = openMenu != TrackMenu.None
    // Auto-hide waits while a menu is open, and starts over from the full CONTROLS_IDLE_MS when it
    // closes rather than resuming the time left.
    LaunchedEffect(controlsVisible, menuOpen) {
        if (!controlsVisible) openMenu = TrackMenu.None
        if (!controlsVisible || menuOpen) return@LaunchedEffect
        keepAlive()
        while (isActive) {
            val idle = SystemClock.uptimeMillis() - lastInteraction[0]
            if (idle >= CONTROLS_IDLE_MS) { controlsVisible = false; break }
            delay(CONTROLS_IDLE_MS - idle)
        }
    }
    // A tap outside the controls with a menu open closes only the menu; the next one hides them.
    val onToggleControls: () -> Unit = {
        if (openMenu != TrackMenu.None) openMenu = TrackMenu.None
        else controlsVisible = !controlsVisible
    }
    BackHandler(enabled = menuOpen) { openMenu = TrackMenu.None }

    // The controls, camera map and track menus show only while the player itself is on view, as on
    // Quest, where they belong to the playback scene. Otherwise they float over the library's flat
    // window: out of Full Space the system can still draw the player's panels in front of it, and
    // on leaving, this screen stays composed beside the library until navigation disposes it (its
    // entry is no longer resumed from the moment it is popped). [controlsVisible] is left as it
    // was, so they come back as they were.
    val resumed = lifecycleOwner.lifecycle.currentStateAsState().value
        .isAtLeast(Lifecycle.State.RESUMED)
    val playerOnView = resumed && (!isXr || LocalSpatialCapabilities.current.isSpatialUiEnabled)
    // Away (app paused, headset off or idle, out of Full Space) the menu closes, and on return the
    // controls come back in their default state: shown, no menu, with a full idle period.
    LaunchedEffect(playerOnView) {
        if (!playerOnView) {
            openMenu = TrackMenu.None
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
            audioAvailable = audioAvailable,
            selectedLanguage = trackSelection.audioLanguage,
            onSelectLanguage = { tag ->
                keepAlive()
                val result = YbVideo.SetPreferredAudioLanguages(it, tag)
                if (result != YbResult.SUCCESS) Log.w(TAG, "SetPreferredAudioLanguages: $result")
            },
            subtitleLanguages = subtitleLanguages,
            subtitlesAvailable = subtitlesAvailable,
            selectedSubtitle = trackSelection.subtitleLanguage,
            onSelectSubtitle = { tag ->
                keepAlive()
                // No languages turns subtitles off entirely; a tag selects that text track.
                val result = if (tag == null) YbVideo.SetPreferredSubtitleLanguages(it)
                             else YbVideo.SetPreferredSubtitleLanguages(it, tag)
                if (result != YbResult.SUCCESS) Log.w(TAG, "SetPreferredSubtitleLanguages: $result")
            },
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
        )
    }

    val g = gate
    when {
        h == null || ui == null || g == null ->
            StatusScreen { CircularProgressIndicator(color = PbcTokens.Primary) }
        isXr -> ImmersiveVideoStage(
            handle = h,
            gate = g,
            ui = ui,
            isStamped = viewModel.isStamped,
            controlsVisible = controlsVisible && playerOnView,
            onToggleControls = onToggleControls,
            onInteract = keepAlive,
            menu = menuState,
        )
        else -> FlatVideoStage(
            context = context,
            handle = h,
            gate = g,
            ui = ui,
            // The control-room renderer crops regions from inside the stamp, so only the
            // pass-through frame needs it cut off.
            cropStamp = viewModel.isStamped && trackFormat?.geometries.orEmpty()
                .none { it == Geometry.ControlRoom || it == Geometry.ControlRoomV2 },
            controlsVisible = controlsVisible && playerOnView,
            onToggleControls = onToggleControls,
            onInteract = keepAlive,
            menu = menuState,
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
    /** Starts playback when the surface first arrives; see [PlaybackGate.onSurfaceAttached]. */
    gate: PlaybackGate,
    ui: PlaybackUi,
    /** Whether the stream's frames carry the YBVR stamp — see [VideoContentViewModel.isStamped]. */
    isStamped: Boolean,
    controlsVisible: Boolean,
    onToggleControls: () -> Unit,
    onInteract: () -> Unit,
    /**
     * The open track menu. The holder itself, not its value: the pointer handlers that close the
     * menu must read it as it is at the release, after the tapped button has changed it.
     */
    menu: MutableState<TrackMenu>,
) {
    val scope = rememberCoroutineScope()
    val session = LocalSession.current

    // Subtitles. In the 2D path YbVideoView draws cues itself; the spatial surfaces here have no
    // such overlay, so the cue text comes from the SDK's subtitle listener and is drawn by
    // [CaptionText] on the overlay panel. Empty text means no active cue.
    var captionText by remember(handle) { mutableStateOf("") }
    DisposableEffect(handle) {
        val listener = object : YbVideoSubtitleListener {
            override fun onSubtitleText(text: String) { captionText = text }
        }
        YbVideo.addSubtitleListener(handle, listener)
        onDispose { YbVideo.removeSubtitleListener(handle, listener) }
    }
    // Measured height of the bottom-anchored controls column, so captions can sit just above it.
    var controlsHeightPx by remember { mutableStateOf(0) }

    // Head pose → UpdateRotation. OTT/DASH streams are viewport-adaptive AND, more
    // importantly here, a camera switch only *commits* when the viewport-change reporter closes —
    // which is driven by this rotation feed. Without it, SwitchCamera stays pending and the SDK
    // cancels it after CAMERA_SWITCH_TIMEOUT_MS (~5s), reverting to the previous camera (e.g.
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
        if (isControlRoom) YbVideo.GetControlRoomCameras(handle) else emptyList()
    }
    val shape = shapeFor(geometries)
    val stereo = stereoFor(format?.stereoMode ?: SdkStereoMode.Mono)
    val vw = format?.width?.takeIf { it > 0 } ?: 1920
    val vh = format?.height?.takeIf { it > 0 } ?: 1080
    // The stamp border is measured in pixels, so its crop follows every ABR rendition, which
    // `format` does not report.
    val stampCrop by produceState(StampCrop.NONE, handle) {
        YbVideo.GetStampCropState(handle)?.collect { value = it }
    }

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

    val currentOnToggleControls by rememberUpdatedState(onToggleControls)
    val tapPolicy = remember { InteractionPolicy.clickable { currentOnToggleControls() } }

    val onSurfaceReady: (android.view.Surface) -> Unit = { surface ->
        val r = YbVideo.setOutputSurface(handle, surface, vw, vh)
        if (r != YbResult.SUCCESS) Log.w(TAG, "setOutputSurface: $r")
        gate.onSurfaceAttached()
    }

    // A flat screen has its controls below it, as on Quest, not over its lower part. The overlay
    // they sit on is coplanar with the screen, and the screen drew over them. The overlay grows
    // down by QUAD_CONTROLS_ROOM to hold them, and the box twice that, so the screen stays centred.
    // The control room already lifts its screens clear of the controls; the spheres surround them.
    val controlsBelow = !isControlRoom && shape == SurfaceShape.Quad
    val roomBelow = if (controlsBelow) QUAD_CONTROLS_ROOM else 0f
    val controlsHeightDp = with(LocalDensity.current) { controlsHeightPx.toDp() }.value

    // Captions stay up while the controls hide, and make way for them while they are up. In the
    // control room they sit over the bottom of the main screen rather than the bottom of the stage.
    // Below a flat screen the controls are out of their way: they stay at the screen's bottom edge.
    // The lift is measured up from the overlay's content bottom (70dp above its bottom edge).
    val captionLift = when {
        controlsBelow -> roomBelow + CAPTION_LIFT
        else -> maxOf(
            if (isControlRoom) CAPTION_LIFT_CONTROL_ROOM else CAPTION_LIFT,
            if (controlsVisible) controlsHeightDp + CAPTION_GAP else 0f,
        )
    }
    // Centre of the caption panel, up-positive from the box centre: its bottom edge at the lift.
    val captionPanelY = -(720f / 2f + roomBelow) + 70f + captionLift + CAPTION_PANEL_H / 2f

    Subspace {
        SpatialBox(
            modifier = SubspaceModifier.width(1280.dp).height((720f + 2f * roomBelow).dp),
        ) {
            if (isControlRoom) {
                // Control-room stage: main screen (crop slot 0) + one miniscreen per camera, each
                // hosted as a SurfaceView in a SpatialPanel (the presentation path that works on XR
                // — app-GL renders into a SurfaceView, unlike SurfaceEntity/SpatialExternalSurface).
                ControlRoomSurfaces(
                    handle = handle,
                    gate = gate,
                    cameras = controlRoomCameras,
                    activeCameraId = activeCameraId,
                    onSelect = { id -> onInteract(); scope.launch { YbVideo.SwitchCamera(handle, id) } },
                )
            } else key(shape, stereo) {
                // Recreate the surface whenever the projection (shape or stereo split) changes.
                when (shape) {
                    // The sphere and hemisphere take taps themselves, so the controls come up
                    // wherever the viewer points, not only on the overlay panel in front of them.
                    SurfaceShape.Sphere -> SpatialExternalSurfaceSphere(
                        stereoMode = stereo,
                        interactionPolicy = tapPolicy,
                    ) {
                        onSurfaceCreated(onSurfaceReady)
                        onSurfaceDestroyed { YbVideo.removeOutputSurface(handle) }
                    }
                    SurfaceShape.Hemisphere -> SpatialExternalSurfaceHemisphere(
                        stereoMode = stereo,
                        interactionPolicy = tapPolicy,
                    ) {
                        onSurfaceCreated(onSurfaceReady)
                        onSurfaceDestroyed { YbVideo.removeOutputSurface(handle) }
                    }
                    // A mono quad is a SurfaceView in a panel, as in the control room. DirectRenderer
                    // hands the decoder whatever surface it is given, so this is the same pass-through
                    // path. The panel takes taps over the whole video; a SpatialExternalSurface
                    // swallowed them, leaving only the strip below it to bring up the controls. It
                    // can also clip a stamped frame's band, which DirectRenderer has no shader to
                    // crop. Stereo keeps the external surface: a panel has no per-eye split.
                    SurfaceShape.Quad -> if (stereo == StereoMode.Mono) {
                        PanelQuad(
                            handle = handle,
                            gate = gate,
                            pxW = vw,
                            pxH = vh,
                            crop = if (isStamped) stampCrop else StampCrop.NONE,
                            onTap = onToggleControls,
                        )
                    } else {
                        SpatialExternalSurface(
                            stereoMode = stereo,
                            modifier = SubspaceModifier.width(1280.dp).height(720.dp),
                        ) {
                            onSurfaceCreated(onSurfaceReady)
                            onSurfaceDestroyed { YbVideo.removeOutputSurface(handle) }
                        }
                        // The external surface takes no taps, so a transparent panel just in front
                        // of it catches them.
                        SpatialPanel(
                            modifier = SubspaceModifier.width(1280.dp).height(720.dp)
                                .offset(z = QUAD_TAP_Z.dp),
                        ) {
                            Box(Modifier.fillMaxSize().toggleOnTap(onToggleControls))
                        }
                    }
                    SurfaceShape.Unsupported -> Unit // no surface — projection has no XR shape
                }
            }

            // Transparent overlay: tap toggles controls; hosts the unsupported notice, an optional
            // camera switcher, and the control panel.
            SpatialPanel(
                modifier = SubspaceModifier.width(1280.dp).height((720f + roomBelow).dp)
                    .offset(y = (-roomBelow / 2f).dp),
            ) {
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
                                .then(
                                    // Hung from the screen's bottom edge, so the camera-map toggle
                                    // sits right below the screen and the panel under it.
                                    if (controlsBelow) {
                                        Modifier.align(Alignment.TopCenter)
                                            .padding(top = (720f + QUAD_CONTROLS_GAP).dp)
                                    } else {
                                        Modifier.align(Alignment.BottomCenter)
                                    }
                                )
                                .onSizeChanged { controlsHeightPx = it.height }
                                .keepControlsAlive(onInteract)
                                .closeMenuOnPress(menu = { menu.value }, close = { menu.value = TrackMenu.None }),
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
                                audioAvailable = ui.audioAvailable,
                                selectedLanguage = ui.selectedLanguage,
                                onSelectLanguage = ui.onSelectLanguage,
                                subtitleLanguages = ui.subtitleLanguages,
                                subtitlesAvailable = ui.subtitlesAvailable,
                                selectedSubtitle = ui.selectedSubtitle,
                                onSelectSubtitle = ui.onSelectSubtitle,
                                isLive = ui.isLive,
                                timeshiftAllowed = ui.timeshiftAllowed,
                                atLiveEdge = ui.atLiveEdge,
                                isContinuousLive = ui.isContinuousLive,
                                onGoLive = ui.onGoLive,
                                onInteract = onInteract,
                                openMenu = menu.value,
                                onOpenMenuChange = { menu.value = it },
                            )
                        }
                    }
                }
            }

            // Captions, on a panel of their own a little in front of the screen. On the overlay they
            // were coplanar with the flat screen and the control room's main screen, which drew
            // over them. Taps on the panel's empty part toggle the controls, as on the overlay
            // behind it.
            SpatialPanel(
                modifier = SubspaceModifier.width(CAPTION_MAX_W.dp).height(CAPTION_PANEL_H.dp)
                    .offset(y = captionPanelY.dp, z = CAPTION_PANEL_Z.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onToggleControls() },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    CaptionText(text = captionText)
                }
            }

            // Camera-map popup sits below the control window (Figma node 122:12367). It lives in
            // its own panel rather than in the bottom-anchored controls column, so opening it
            // doesn't push the playback controls up.
            if (controlsVisible && hasCameraMap && cameraMapVisible) {
                // Below a flat screen, under the controls hung from it: 8dp below their bottom.
                val mapY = if (controlsBelow) {
                    -(720f / 2f + QUAD_CONTROLS_GAP + controlsHeightDp + 8f + MAP_PANEL_H / 2f)
                } else MAP_PANEL_Y
                SpatialPanel(
                    modifier = SubspaceModifier.width(MAP_PANEL_W.dp).height(MAP_PANEL_H.dp)
                        .offset(y = mapY.dp, z = MAP_PANEL_Z.dp),
                ) {
                    CameraMapPopup(
                        pins = cameraPins,
                        posterUrl = posterUrl,
                        onSelect = { id -> onInteract(); scope.launch { YbVideo.SwitchCamera(handle, id) } },
                        // Its own panel, so pointer events over it never reach the controls
                        // column: without this, hovering the map let the controls hide.
                        modifier = Modifier
                            .keepControlsAlive(onInteract)
                            .closeMenuOnPress(menu = { menu.value }, close = { menu.value = TrackMenu.None }),
                    )
                }
            }
        }
    }
}

/**
 * A mono flat quad: a [android.view.SurfaceView] in a [SpatialPanel], the presentation path the
 * control room uses too. A tap anywhere on it calls [onTap].
 *
 * For a stamped stream the view is laid out [crop]'s scale larger than the panel on each axis and
 * centred, so the panel's edge clips exactly the band. Done in layout rather than with the view's scaleX/scaleY: a
 * SurfaceView is composited as a layer of its own, and its view transform does not reach that layer
 * (the Quest sample hit this in Horizon OS windows).
 *
 * Takes over from [SpatialExternalSurface] the job of driving playback: the surface is handed to
 * the SDK when it is created, and [gate] told so.
 */
@Composable
private fun PanelQuad(
    handle: PlayerHandle,
    gate: PlaybackGate,
    pxW: Int,
    pxH: Int,
    crop: StampCrop,
    onTap: () -> Unit,
) {
    SpatialPanel(modifier = SubspaceModifier.width(1280.dp).height(720.dp)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black).toggleOnTap(onTap)) {
            AndroidView(
                modifier = Modifier.fillMaxSize().scaledAndCentred(crop.scaleX, crop.scaleY),
                factory = { ctx ->
                    android.view.SurfaceView(ctx).apply {
                        holder.addCallback(object : android.view.SurfaceHolder.Callback {
                            override fun surfaceCreated(h: android.view.SurfaceHolder) {
                                val r = YbVideo.setOutputSurface(handle, h.surface, pxW, pxH)
                                if (r != YbResult.SUCCESS) Log.w(TAG, "setOutputSurface: $r")
                                gate.onSurfaceAttached()
                            }
                            override fun surfaceChanged(h: android.view.SurfaceHolder, f: Int, w: Int, ht: Int) {}
                            override fun surfaceDestroyed(h: android.view.SurfaceHolder) {
                                YbVideo.removeOutputSurface(handle)
                            }
                        })
                    }
                },
            )
        }
    }
}

/**
 * Lays the content out [scaleX] × [scaleY] times the size it is offered and centres it, leaving the
 * overflow to whatever clips the parent. A no-op at a scale of 1.
 */
private fun Modifier.scaledAndCentred(scaleX: Float, scaleY: Float): Modifier = layout { measurable, constraints ->
    val width = (constraints.maxWidth * scaleX).roundToInt()
    val height = (constraints.maxHeight * scaleY).roundToInt()
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.place((constraints.maxWidth - width) / 2, (constraints.maxHeight - height) / 2)
    }
}

/** Calls [onTap] on a tap, with no ripple: the stage's tap-to-toggle-controls. */
@Composable
private fun Modifier.toggleOnTap(onTap: () -> Unit): Modifier = clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    onClick = onTap,
)

/**
 * A subtitle line for the immersive stage. Not in the design: plain white text on a translucent
 * black box, the conventional subtitle treatment (matching the Quest sample). Draws nothing while
 * there is no active cue.
 */
@Composable
private fun CaptionText(text: String, modifier: Modifier = Modifier) {
    if (text.isEmpty()) return
    Text(
        text = text,
        style = CaptionStyle,
        color = Color.White,
        textAlign = TextAlign.Center,
        modifier = modifier
            .widthIn(max = CAPTION_MAX_W.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.7f))
            .padding(horizontal = 20.dp, vertical = 10.dp),
    )
}

private val CaptionStyle = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Medium,
    fontSize = 24.sp,
    lineHeight = 32.sp,
)

// Caption placement (dp), measured up from the overlay's content bottom (70dp above the 720dp
// stage's bottom edge, per its bottom padding). With controls up, captions clear the measured
// controls column by CAPTION_GAP instead.
private const val CAPTION_LIFT = 24f
private const val CAPTION_GAP = 16f
private const val CAPTION_MAX_W = 860f
// The caption panel: tall enough for four lines, and in front of the screen by as much as the
// control room's miniscreens are.
private const val CAPTION_PANEL_H = 200f
private const val CAPTION_PANEL_Z = 4f

// Camera-map panel geometry (dp). The controls column ends 70dp above the bottom of the 720dp
// overlay (its bottom padding); the map card (320×178) hangs 8dp below that. y is up-positive
// from the SpatialBox center. It sits slightly in front of the overlay so the overlay's
// tap-to-toggle doesn't intercept pin taps where the two overlap.
private const val MAP_PANEL_W = 320f
private const val MAP_PANEL_H = 178f
private const val MAP_PANEL_Y = -(720f / 2f - 70f + 8f + MAP_PANEL_H / 2f)
private const val MAP_PANEL_Z = 4f

// Flat screen (dp): the controls hang QUAD_CONTROLS_GAP below the 720dp screen's bottom edge, in
// QUAD_CONTROLS_ROOM added under it: the gap, the camera-map toggle and panel (about 258), and the
// volume popover overhanging the panel (about 60).
private const val QUAD_CONTROLS_GAP = 24f
private const val QUAD_CONTROLS_ROOM = 360f
// A stereo flat screen's tap catcher sits this far in front of it, behind the caption panel.
private const val QUAD_TAP_Z = 2f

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
// Caption lift for the control room: from the overlay's content bottom (-290 from center) up to
// the main screen's bottom edge, plus the usual inset, so captions sit over the main screen.
private const val CAPTION_LIFT_CONTROL_ROOM =
    (CR_CLUSTER_Y - CR_MAIN_H / 2f) + (720f / 2f - 70f) + CAPTION_LIFT
// Corner radii (Figma video-placeholder nodes, 32dp). The panel shape clips the SurfaceView too, so
// the video itself is rounded, not just the overlay. The main window is close to Figma's size and
// takes 32dp as-is; minis are ~0.73x Figma's 356x194, so their radius and active-pin badge are
// scaled by the same factor to keep the design's proportions.
private const val CR_MINI_SCALE = CR_MINI_W / 356f
private const val CR_MAIN_CORNER = 32f
private const val CR_MINI_CORNER = 32f * CR_MINI_SCALE
private const val CR_PIN_INSET = 14f * CR_MINI_SCALE
private const val CR_PIN_BADGE = 40f * CR_MINI_SCALE
private const val CR_PIN_ICON = 24f * CR_MINI_SCALE
// Active-stroke inset from the panel edge, keeping it clear of the panel corner clip.
private const val CR_STROKE_INSET = 1f
// Surface pixel dimensions passed to the renderer's glViewport: the main crop is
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
    gate: PlaybackGate,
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
        shape = SpatialRoundedCornerShape(CornerSize(CR_MAIN_CORNER.dp)),
    ) {
        ControlRoomWindow(
            handle = handle,
            surfaceKey = null,
            pxW = CR_MAIN_PX_W, pxH = CR_MAIN_PX_H,
            onAttached = gate::onSurfaceAttached,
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
            shape = SpatialRoundedCornerShape(CornerSize(CR_MINI_CORNER.dp)),
        ) {
            ControlRoomWindow(
                handle = handle,
                surfaceKey = key,
                pxW = CR_MINI_PX_W, pxH = CR_MINI_PX_H,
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
 * [onAttached] runs each time the surface has been handed over; the main window passes the
 * [PlaybackGate]'s, which starts playback.
 */
@Composable
private fun ControlRoomWindow(
    handle: PlayerHandle,
    surfaceKey: String?,
    pxW: Int,
    pxH: Int,
    onRegistered: () -> Unit,
    onUnregistered: () -> Unit,
    label: String? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    onAttached: () -> Unit = {},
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
                            onAttached()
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
        Text(
            name,
            color = PbcTokens.OnSurface,
            style = PbcLabelLarge,
            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
        )
        // Active miniscreen (Figma node 696:8896/8897): white stroke + a pin badge top-left.
        if (selected) {
            // Inset the stroke from the panel edge (radius reduced to stay concentric): the panel's
            // own corner clip doesn't exactly match Compose's curve, and a stroke drawn right on
            // that edge gets unevenly shaved, which reads as jagged corners.
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(CR_STROKE_INSET.dp)
                    .border(2.dp, Color.White, RoundedCornerShape((CR_MINI_CORNER - CR_STROKE_INSET).dp))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(CR_PIN_INSET.dp)
                    .size(CR_PIN_BADGE.dp)
                    .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_pin),
                    contentDescription = "Active camera",
                    tint = Color.Black,
                    modifier = Modifier.size(CR_PIN_ICON.dp),
                )
            }
        }
    }
}

/** 2D path: the SDK's drop-in [YbVideoView], with the controls overlaid. Tap toggles controls. */
@Composable
private fun FlatVideoStage(
    context: Context,
    handle: PlayerHandle,
    /** Starts playback once the view is attached; see [PlaybackGate.onSurfaceAttached]. */
    gate: PlaybackGate,
    ui: PlaybackUi,
    /** Whether to crop the YBVR stamp off the decoded frame, which this view shows as it is. */
    cropStamp: Boolean,
    controlsVisible: Boolean,
    onToggleControls: () -> Unit,
    onInteract: () -> Unit,
    /** The open track menu; see [ImmersiveVideoStage]. */
    menu: MutableState<TrackMenu>,
) {
    val videoView = remember { YbVideoView(context) }

    LaunchedEffect(handle) {
        videoView.attach(handle)
        gate.onSurfaceAttached()
    }
    DisposableEffect(Unit) { onDispose { videoView.detach() } }

    // Follows every ABR rendition. This view shows a stereo frame packed, both eyes on screen, so
    // the crop is measured on the whole frame.
    val stampCrop by produceState(StampCrop.NONE, handle) {
        YbVideo.GetStampCropState(handle)?.collect { value = it.wholeFrame() }
    }
    val crop = if (cropStamp) stampCrop else StampCrop.NONE

    // Cropping works by laying the view out larger than the stage so the stage edge clips the
    // band, which only holds if the picture fills the view. ZOOM guarantees that (cropping any
    // aspect-ratio overflow too); FIT would letterbox and leave the band inside the bars.
    LaunchedEffect(cropStamp) {
        videoView.setResizeMode(
            if (cropStamp) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            else AspectRatioFrameLayout.RESIZE_MODE_FIT
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onToggleControls() }
    ) {
        AndroidView(
            factory = { videoView },
            modifier = Modifier.fillMaxSize()
                .scaledAndCentred(crop.scaleX, crop.scaleY),
        )
        if (controlsVisible) {
            PlaybackControlsPanel(
                // Extra bottom room so the volume popover under the panel isn't clipped.
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 84.dp)
                    .keepControlsAlive(onInteract)
                    .closeMenuOnPress(menu = { menu.value }, close = { menu.value = TrackMenu.None }),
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
                        audioAvailable = ui.audioAvailable,
                        selectedLanguage = ui.selectedLanguage,
                        onSelectLanguage = ui.onSelectLanguage,
                        subtitleLanguages = ui.subtitleLanguages,
                        subtitlesAvailable = ui.subtitlesAvailable,
                        selectedSubtitle = ui.selectedSubtitle,
                        onSelectSubtitle = ui.onSelectSubtitle,
                isLive = ui.isLive,
                timeshiftAllowed = ui.timeshiftAllowed,
                atLiveEdge = ui.atLiveEdge,
                isContinuousLive = ui.isContinuousLive,
                onGoLive = ui.onGoLive,
                onInteract = onInteract,
                openMenu = menu.value,
                onOpenMenuChange = { menu.value = it },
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
 * Tait–Bryan Y-X-Z extraction of a head-pose quaternion into (yaw, pitch, roll) degrees.
 * yaw is negated because Android XR is Y-up / −Z-forward (positive rotation about +Y turns the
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

/** Display shape for a set of camera projections. */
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
