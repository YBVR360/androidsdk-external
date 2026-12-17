package com.ybvr.ybvrquestdemoapp.screens

import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ybvr.sdk.common.Camera
import com.ybvr.sdk.common.CameraChangeState
import com.ybvr.sdk.common.MapPresentation
import com.ybvr.sdk.common.PlayerHandle
import com.ybvr.sdk.common.PlayerState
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
import com.ybvr.ybvrquestdemoapp.data.Video
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.CameraMapPin
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PlayerMenu
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.sin

// The player state the immersive scene's controls panel shows. ybvrmobiledemoapp derives all of
// this inside its VideoPlayerScreen; here it is kept apart from the panel that draws it.

private const val TAG = "PlaybackState"
private const val SEEK_STEP_MS = 10_000L
private const val CONTROLS_IDLE_MS = 5_000L

/**
 * How close to the end of a live window still counts as "at the live edge".
 *
 * Needs slack: the position is polled rather than observed, and a live edge advances a segment at
 * a time, so an exact comparison would flicker between states. Tune against a real stream.
 */
private const val LIVE_EDGE_TOLERANCE_MS = 5_000L

/** Callbacks + display state the controls need, independent of how the video is hosted. */
class PlaybackUi(
    val title: String,
    val cameraName: String?,
    val currentTime: String,
    val duration: String,
    val progress: Float,
    /** Total length in ms — the panel needs it to label a scrub target. */
    val durationMs: Long,
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    /** Current level in [0,1]. Zero reads as muted. */
    val volume: Float,
    val onBack: () -> Unit,
    val onPlayPause: () -> Unit,
    val onRewind: () -> Unit,
    val onForward: () -> Unit,
    val onSeek: (Float) -> Unit,
    /** Sets the level from the volume popover's slider. */
    val onVolumeChange: (Float) -> Unit,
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
    /** True for a live stream — the panel swaps its total-time label for the live indicator. */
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

/** What the SDK reports about the open player, derived into what the controls show. */
class PlaybackState(
    val playerState: PlayerState?,
    val positionMs: Long,
    val durationMs: Long,
    /** The decoded video format — the SDK's contract for what the pixels mean. */
    val format: VideoFormatInfo?,
    /** The camera being shown, or the one being switched to. */
    val activeCamera: Camera?,
    val cameraName: String?,
    val cameraPins: List<CameraMapPin>,
    /** The control room's entry on the camera map, or null when the stream has none. */
    val multiviewPin: CameraMapPin?,
    val mapPosterUrl: String?,
    /** Whether the camera map has a choice to offer. */
    val hasCameraMap: Boolean,
    val isLive: Boolean,
    val timeshiftAllowed: Boolean,
    val isContinuousLive: Boolean,
    val atLiveEdge: Boolean,
    val audioLanguages: List<String>,
    val subtitleLanguages: List<String>,
    val audioAvailable: Boolean,
    val subtitlesAvailable: Boolean,
    val trackSelection: TrackSelectionState,
    val volume: Float,
    val setVolume: (Float) -> Unit,
)

/**
 * Observes the player behind [handle] and derives everything the controls show.
 *
 * @param video the catalogue entry that was opened: live, timeshift and continuous-live are
 *   catalogue metadata, since the SDK reports no equivalent.
 * @param usesSignaling whether the stream was opened with signaling — decides where the track
 *   menus look (see the audio/subtitle note below).
 */
@Composable
fun rememberPlaybackState(
    handle: PlayerHandle?,
    video: Video?,
    usesSignaling: Boolean,
): PlaybackState {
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

    // Camera map from signaling: one pin per Point-of-View at its real (normalized) position, over
    // the MapPresentation poster when the stream publishes one.
    //
    // Viewpoints that belong to a control room are not placed on the field: the design gives the
    // room a Multiview field of its own with a single pin, and its cameras are picked from the
    // miniscreens once it is on screen. Membership is read from ControlRoom.cameraIds, not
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

    // Audio volume [0,1], seeded from the player's current value.
    var volume by remember { mutableStateOf(1f) }
    LaunchedEffect(handle) {
        handle?.let { volume = it.getVolume().coerceIn(0f, 1f) }
    }

    // Live state. `isLive` is the SDK echoing back what ContentConfig was opened with; timeshift
    // has no SDK equivalent, so the catalogue declares it (see Video.allowsTimeshift).
    val isLive = format?.isLive == true
    val timeshiftAllowed = isLive && video?.allowsTimeshift == true
    // A continuous stream has no start to count from, so the elapsed label is dropped. Absent in
    // the catalogue means a bounded event, which is the commoner case.
    val isContinuousLive = isLive && video?.isContinuousLive == true
    // With no timeshift there is only one position, so playback is always at the edge. Otherwise
    // compare against the end of the DVR window; a window of unknown length (-1) reads as the edge.
    val atLiveEdge = !timeshiftAllowed ||
        durationMs <= 0L ||
        (durationMs - positionMs) <= LIVE_EDGE_TOLERANCE_MS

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

    return PlaybackState(
        playerState = playerState,
        positionMs = positionMs,
        durationMs = durationMs,
        format = format,
        activeCamera = activeCamera,
        cameraName = cameraName,
        cameraPins = cameraPins,
        multiviewPin = multiviewPin,
        mapPosterUrl = mapPosterUrl,
        hasCameraMap = hasCameraMap,
        isLive = isLive,
        timeshiftAllowed = timeshiftAllowed,
        isContinuousLive = isContinuousLive,
        atLiveEdge = atLiveEdge,
        audioLanguages = audioLanguages,
        subtitleLanguages = subtitleLanguages,
        audioAvailable = audioAvailable,
        subtitlesAvailable = subtitlesAvailable,
        trackSelection = trackSelection,
        volume = volume,
        setVolume = { volume = it },
    )
}

/**
 * The controls' view of this state: display values plus the actions, each of which goes to the
 * SDK through [handle] and refreshes [keepAlive] so the controls stay up while being used.
 */
fun PlaybackState.toUi(
    handle: PlayerHandle,
    title: String,
    onBack: () -> Unit,
    keepAlive: () -> Unit,
): PlaybackUi = PlaybackUi(
    title = title,
    cameraName = cameraName,
    currentTime = formatTime(positionMs),
    duration = formatTime(durationMs),
    progress = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
    durationMs = durationMs,
    isPlaying = playerState is PlayerState.Playing,
    isBuffering = playerState is PlayerState.Buffering,
    volume = volume,
    onBack = onBack,
    onPlayPause = { keepAlive(); handle.togglePlayPause() },
    onRewind = { keepAlive(); handle.seek((positionMs - SEEK_STEP_MS).coerceAtLeast(0L)) },
    onForward = {
        keepAlive()
        val target = positionMs + SEEK_STEP_MS
        handle.seek(if (durationMs > 0) target.coerceAtMost(durationMs) else target)
    },
    onSeek = { fraction ->
        keepAlive()
        if (durationMs > 0) handle.seek((fraction * durationMs).toLong().coerceIn(0L, durationMs))
    },
    onVolumeChange = { level ->
        keepAlive()
        val clamped = level.coerceIn(0f, 1f)
        setVolume(clamped)
        handle.setVolume(clamped)
    },
    audioLanguages = audioLanguages,
    audioAvailable = audioAvailable,
    selectedAudio = trackSelection.audioLanguage,
    onSelectAudio = { tag ->
        keepAlive()
        val result = YbVideo.SetPreferredAudioLanguages(handle, tag)
        if (result != YbResult.SUCCESS) Log.w(TAG, "SetPreferredAudioLanguages: $result")
    },
    subtitleLanguages = subtitleLanguages,
    subtitlesAvailable = subtitlesAvailable,
    selectedSubtitle = trackSelection.subtitleLanguage,
    onSelectSubtitle = { tag ->
        keepAlive()
        // No languages turns subtitles off entirely; a tag selects that text track.
        val result = if (tag == null) YbVideo.SetPreferredSubtitleLanguages(handle)
                     else YbVideo.SetPreferredSubtitleLanguages(handle, tag)
        if (result != YbResult.SUCCESS) Log.w(TAG, "SetPreferredSubtitleLanguages: $result")
    },
    isLive = isLive,
    timeshiftAllowed = timeshiftAllowed,
    atLiveEdge = atLiveEdge,
    isContinuousLive = isContinuousLive,
    onGoLive = {
        keepAlive()
        // The SDK has no seek-to-live-edge call; seeking to the end of the reported window is the
        // closest approximation. Unverified against a real live stream.
        if (durationMs > 0L) handle.seek(durationMs)
    },
)

/**
 * Controls visibility with auto-hide: once shown, the controls stay up until there has been no
 * interaction for [idleMs]. [keepAlive] refreshes the last-interaction time; [runAutoHide] hides
 * only when the idle gap is actually reached.
 *
 * A plain class rather than composable state so that something outside the composition can drive
 * it too — on the immersive side the controller buttons and the pointer ray do.
 */
class ControlsVisibility(private val idleMs: Long = CONTROLS_IDLE_MS) {

    var visible by mutableStateOf(true)
        private set

    /**
     * Whether the camera map is open. Kept here rather than in the control stack, which leaves
     * the composition when the controls hide: the map hides with them and comes back with them
     * (APP-6, STREAM-13969). Reset it when a different video starts.
     */
    var cameraMapOpen by mutableStateOf(false)

    /**
     * The open pop-up: the volume popover or the audio or subtitles menu. Kept here so that Back,
     * the viewer leaving and auto-hide can close it or wait for it. Unlike the camera map it closes
     * with the controls: left open, the next press on its button would toggle it shut with nothing
     * to see.
     */
    var openMenu by mutableStateOf(PlayerMenu.None)

    /** Whether the audio or subtitles menu is open, which holds the controls up. */
    val trackMenuOpen: Boolean
        get() = openMenu == PlayerMenu.Audio || openMenu == PlayerMenu.Subtitles

    /**
     * Last interaction. A plain field, not Compose state, so refreshing it on every pointer move
     * does not recompose anything.
     */
    private var lastInteraction = SystemClock.uptimeMillis()

    fun keepAlive() {
        lastInteraction = SystemClock.uptimeMillis()
    }

    fun show() {
        keepAlive()
        visible = true
    }

    fun hide() {
        visible = false
        openMenu = PlayerMenu.None
    }

    /** Closes the open pop-up, if any. Returns whether one was open. */
    fun closeMenu(): Boolean {
        if (openMenu == PlayerMenu.None) return false
        openMenu = PlayerMenu.None
        return true
    }

    fun toggle() = if (visible) hide() else show()

    /**
     * Suspends until the controls hide, hiding them once they have been idle long enough. Counts
     * from now, the full [idleMs]. Not to be run while a track menu is open, which holds the
     * controls up: the caller starts it again when the menu closes, so the count starts over.
     */
    suspend fun runAutoHide() {
        if (!visible) return
        keepAlive()
        while (visible) {
            val idle = SystemClock.uptimeMillis() - lastInteraction
            if (idle >= idleMs) {
                hide()
                return
            }
            delay(idleMs - idle)
        }
    }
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
 * `rotationOffset` is degrees about the vertical (y) axis. Carried over from the XR and mobile
 * samples and still unverified against a live multicam stream — if pins come out mirrored or
 * rotated, the axis/sign fix belongs in all three copies together.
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
