package com.ybvr.ybvrquestdemoapp.immersive

import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Vector3
import com.meta.spatial.runtime.HitInfo
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.Visible
import com.ybvr.sdk.common.Camera
import com.ybvr.sdk.common.PlayerHandle
import com.ybvr.sdk.common.PlayerState
import com.ybvr.sdk.common.StampCrop
import com.ybvr.sdk.common.YbResult
import com.ybvr.sdk.common.getCurrentPosition
import com.ybvr.sdk.common.getPlayerState
import com.ybvr.sdk.common.getVolume
import com.ybvr.sdk.common.setVolume
import com.ybvr.sdk.core.YbVideo
import com.ybvr.sdk.core.YbVideoCameraListener
import com.ybvr.sdk.core.YbVideoSubtitleListener
import com.ybvr.ybvrquestdemoapp.data.Video
import com.ybvr.ybvrquestdemoapp.immersive.entities.VideoPanelEntity
import com.ybvr.ybvrquestdemoapp.immersive.panels.CaptionPanel
import com.ybvr.ybvrquestdemoapp.immersive.panels.ControlsPanel
import com.ybvr.ybvrquestdemoapp.immersive.systems.ControlRoomLayoutSystem
import com.ybvr.ybvrquestdemoapp.screens.ControlsVisibility
import com.ybvr.ybvrquestdemoapp.viewmodels.VideoContentViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * Owns the immersive scene's player, the compositor layer it draws into, and where every panel
 * sits.
 *
 * It lives here rather than in a composable because the player outlives any one panel: the library, the
 * controls and the captions are separate spatial panels, and a camera switch that changes
 * projection replaces the video panel while the player keeps playing.
 *
 * Compose state ([handle], [nowPlaying], [status], [captionText], [controls]) is read directly by
 * the in-process panels — the controls panel derives everything else it shows from [handle] with
 * `rememberPlaybackState`.
 */
class ImmersiveViewModel(private val activity: AppSystemActivity) {

    /** The catalogue and the signaling / pipeline rules. */
    private val content = VideoContentViewModel(activity)

    val videos: List<Video> by lazy {
        content.loadVideos()
        content.listOfVideos.toList()
    }

    /** The video the player was opened for, or `null` on the library. */
    var nowPlaying by mutableStateOf<Video?>(null)
        private set

    /** The open player, or `null` while opening and on the library. */
    var handle by mutableStateOf<PlayerHandle?>(null)
        private set

    /** Whether [nowPlaying] was opened with signaling — decides where the track menus look. */
    var usesSignaling by mutableStateOf(false)
        private set

    /** A one-line loading / error message, or `null` once playing. */
    var status by mutableStateOf<String?>(null)
        private set

    /**
     * A notice for the library panel, or `null`: set when a video could not be loaded and was
     * closed, cleared after [NOTICE_MS].
     */
    var notice by mutableStateOf<String?>(null)
        private set
    private var noticeJob: Job? = null

    /** The active subtitle cue text, empty between cues and while subtitles are off. */
    var captionText by mutableStateOf("")
        private set

    /** Controls visibility with auto-hide. */
    val controls = ControlsVisibility()

    /** The fixed panels' entities, created by the activity once the scene exists. */
    class Panels(val library: Entity, val controls: Entity, val captions: Entity)

    private var panels: Panels? = null

    private val scope = MainScope()
    private var openJob: Job? = null
    private var videoPanel: VideoPanelEntity? = null
    private var wasPlayingBeforePause = false

    /**
     * Whether playback is paused because the system took the viewer away (headset off, system
     * menu). Several signals report the same absence, so pausing and resuming must each happen
     * once: a second pause would read the player as not playing and never resume it.
     */
    private var pausedForSystem = false

    /** Last head pose seen; placement falls back to it when the head is not tracked this frame. */
    private var lastHead: Pose? = null

    /** What the controls and captions were last placed for — the captions re-place against it. */
    private class Placement(val stage: VideoStage, val head: Pose, val screenHeightM: Float)

    private var placement: Placement? = null

    /**
     * The controls stack's top edge, in dp below the controls panel's — reported by the panel as
     * the stack grows and shrinks. `null` until it first lays out, when the stack is at rest.
     */
    private var controlsStackTopDp: Float? = null

    /** Where the controls stack and an open track menu are on the controls panel, in dp. */
    private var controlsStackDp: Rect? = null
    private var controlsMenuDp: Rect? = null

    /** Lays out and takes picks on the control-room miniscreens. Registered by the activity. */
    private val controlRoomLayout: ControlRoomLayoutSystem
        get() = activity.systemManager.findSystem<ControlRoomLayoutSystem>()

    /** Start of the in-flight camera switch, for the elapsed times in the `[SWITCH]` logs. */
    private var switchRequestedAtMs = 0L

    /**
     * Whether the camera playing now is drawn by the control-room renderer.
     *
     * The SDK picks a renderer per camera geometry; this mirrors that choice for the two-renderer
     * pipeline the immersive scene declares — `ControlRoomRenderer` claims exactly the geometries
     * [stageFor] maps to [VideoStage.ControlRoom], and everything else falls to `DirectRenderer`.
     * Tracked because the host is responsible for restaging surfaces across a renderer swap.
     */
    private var usingControlRoomRenderer = false

    private val subtitleListener = object : YbVideoSubtitleListener {
        override fun onSubtitleText(text: String) {
            captionText = text
        }
    }

    init {
        // The controls panel follows the shared visibility state, and auto-hides while up.
        scope.launch {
            snapshotFlow { controls.visible && nowPlaying != null }.collectLatest { showing ->
                panels?.controls?.setComponent(Visible(showing))
                // Captions make way for the controls while they are up, and drop back after.
                placeCaptions()
            }
        }
        // Auto-hide waits while the audio or subtitles menu is open, and starts over from the full
        // idle period when it closes rather than resuming the time left.
        scope.launch {
            snapshotFlow { controls.visible && nowPlaying != null && !controls.trackMenuOpen }
                .collectLatest { counting -> if (counting) controls.runAutoHide() }
        }
    }

    // ── Scene ──────────────────────────────────────────────────────────────────

    fun attachPanels(panels: Panels) {
        this.panels = panels
        panels.controls.setComponent(Visible(false))
        panels.captions.setComponent(Visible(false))
    }

    /** First tracked head pose: now the library can be put in front of the viewer. */
    fun onHeadFound(head: Pose) {
        lastHead = head
        if (nowPlaying == null) placeLibrary(head)
    }

    /** Head orientation feed, forwarded to the SDK every frame. See [systems.HeadPoseSystem]. */
    fun reportHeadRotation(yaw: Float, pitch: Float, roll: Float) {
        handle?.let { YbVideo.UpdateRotation(it, yaw, pitch, roll) }
    }

    /** The controls panel reports where its stack is, in dp; see [placeCaptions] and [isControl]. */
    fun onControlsStackPlaced(boundsDp: Rect) {
        controlsStackDp = boundsDp
        if (boundsDp.top == controlsStackTopDp) return
        controlsStackTopDp = boundsDp.top
        placeCaptions()
    }

    /** The controls panel reports where an open track menu is, in dp, or null; see [isControl]. */
    fun onControlsMenuPlaced(boundsDp: Rect?) {
        controlsMenuDp = boundsDp
    }

    /**
     * Whether the controller ray's [hit] is on part of the controls: the stack or an open menu on
     * the controls panel while it shows, or a control-room miniscreen — a button of its own, which
     * picks its camera.
     *
     * The controls panel is sized for the stack at its fullest, so most of it is empty and see-
     * through. A hit there is off the controls: it hides them, and resting the ray there doesn't
     * keep them up (APP-3).
     */
    fun isControl(hit: HitInfo): Boolean {
        if (videoPanel?.tiles?.any { it.entity == hit.entity } == true) return true
        val controlsShowing = controls.visible && nowPlaying != null
        if (!controlsShowing || hit.entity != panels?.controls) return false
        val point = ControlsPanel.pointDp(hit.textureCoordinate)
        return controlsStackDp?.contains(point) == true || controlsMenuDp?.contains(point) == true
    }

    // ── Controller input (see systems.ControllerInputSystem) ───────────────────

    /**
     * A trigger press. Shows the controls when they are hidden; hides them when pressed away from
     * them, as tapping the video does on mobile. A press on the controls is theirs to handle.
     *
     * With a menu open, a press away from the controls closes only the menu; the next one hides
     * them.
     */
    fun onClick(onControls: Boolean) {
        if (nowPlaying == null) return
        when {
            !controls.visible -> controls.show()
            !onControls -> if (!controls.closeMenu()) controls.hide()
        }
    }

    /** A ray resting on the controls keeps them up. */
    fun onPointingAtControls() {
        if (controls.visible) controls.keepAlive()
    }

    /** B: closes the open menu, or else toggles the controls, while playing. */
    fun onBackShort() {
        if (nowPlaying != null && !controls.closeMenu()) controls.toggle()
    }

    /** B held: back to the library. */
    fun onBackLong() {
        if (nowPlaying != null) stop()
    }

    // ── Playback ───────────────────────────────────────────────────────────────

    /**
     * Opens [video], stages it on the compositor layer its opening camera needs, and plays.
     *
     * The staging is read from the stream rather than declared by the catalogue: the opening
     * camera comes from signaling, so it is only known once `openContent` has parsed it.
     */
    fun play(video: Video) {
        stop(showLibrary = false)
        clearNotice()
        nowPlaying = video
        usesSignaling = content.opensWithSignaling(video)
        status = "Opening…"
        panels?.library?.setComponent(Visible(false))
        // Until the stream says what it is, the controls wait where an immersive stage puts them.
        placeControlsAndCaptions(VideoStage.Equirect360, head(), screenHeightM = 0f)
        controls.show()

        openJob = scope.launch {
            val (result, h) = YbVideo.createPlayer(content.immersivePlaybackConfig(video))
            if (result != YbResult.SUCCESS) {
                closeWithError("createPlayer failed: $result")
                return@launch
            }
            try {
                val open = YbVideo.openContent(h)
                if (open != YbResult.SUCCESS) {
                    YbVideo.destroyPlayer(h)
                    closeWithError("openContent failed: $open")
                    return@launch
                }
            } catch (e: CancellationException) {
                // stop() ran while opening: the handle was never published, so free it here.
                YbVideo.destroyPlayer(h)
                throw e
            }
            YbVideo.addSubtitleListener(h, subtitleListener)
            // Registered against the player rather than the panel, so it survives the rebuilds it
            // triggers; removed in stop(), before the player is destroyed.
            YbVideo.addCameraListener(h, cameraListener)
            handle = h
            stage(h)

            // A finished video closes, back to the library: decided in sync, rather than replaying
            // (APP-2). A child of openJob, so stop() for any other reason cancels it.
            if (!YbVideo.GetVideoFormat(h).isLive) {
                launch {
                    YbVideo.GetPlayerState(h)?.first { it is PlayerState.Ended } ?: return@launch
                    stop()
                }
            }
            // A video that fails while playing closes the same way as one that cannot open.
            launch {
                val error = YbVideo.GetPlayerState(h)?.first { it is PlayerState.Error }
                    as? PlayerState.Error ?: return@launch
                closeWithError("playback error: ${error.message}")
            }
            // The stamp border is measured in pixels, so its crop follows every ABR rendition: the
            // panel re-crops its layer in place.
            launch {
                YbVideo.GetStampCropState(h)?.collect { videoPanel?.updateStampCrop(it) }
            }
        }
    }

    /**
     * Stages the camera the stream opened on.
     *
     * The staging is read from the stream rather than declared by the catalogue: a multicam
     * stream's opening camera comes from signaling — its control room's default, or the first
     * camera listed — so it is only known once `openContent` has parsed it.
     */
    private fun stage(h: PlayerHandle) {
        val camera = YbVideo.GetActiveCamera(h)
        val format = YbVideo.GetVideoFormat(h)
        // A stream with no signaling has no camera and is flat; one whose projection has no
        // compositor shape (cube maps — unsupported on the XR apps) falls back to a screen too.
        val stage = stageFor(camera?.geometries ?: format.geometries) ?: VideoStage.Quad
        usingControlRoomRenderer = stage == VideoStage.ControlRoom
        Log.i(TAG, "staging '${nowPlaying?.name}' cam=${camera?.name} " +
            "geom=${camera?.geometries} -> $stage")
        buildPanel(stage, h, head(), previousPose = null) {
            YbVideo.Play(h)
            status = null
            assertOpeningCamera(h)
        }
    }

    /**
     * Creates the panel for [stage], wires it to the control-room layout and the camera switch,
     * and places it.
     */
    private fun buildPanel(
        stage: VideoStage,
        h: PlayerHandle,
        head: Pose,
        previousPose: Pose?,
        onReady: () -> Unit,
    ) {
        val format = YbVideo.GetVideoFormat(h)
        val (w, hPx) = surfaceSizeFor(stage, format.width, format.height)
        val stereo = format.stereoMode.toCompositor()
        val cameras = if (stage == VideoStage.ControlRoom) miniscreenCameras(h) else emptyList()
        // A screen that is being replaced by another screen stays where the viewer put it.
        val pose = previousPose ?: videoPose(stage, head)
        var built: VideoPanelEntity? = null
        val panel = VideoPanelEntity.create(
            activity, h, stage, stereo, w, hPx, pose, cameras,
            // Before the first frame is decoded the default surface size is the best estimate;
            // updateStampCrop corrects it once the decoder reports the real one.
            stampCrop = if (nowPlaying?.let(content::carriesStamp) == true) {
                StampCrop(w, hPx, format.isLive, format.stereoMode)
            } else null,
        ) {
            // The panel can be replaced, or the player stopped, before its surfaces arrive.
            if (handle === h && videoPanel === built) onReady()
        }
        built = panel
        panel.activeCameraId = YbVideo.GetActiveCamera(h)?.id ?: -1
        panel.onSelectCamera = ::switchToCamera
        videoPanel = panel
        controlRoomLayout.room = if (stage == VideoStage.ControlRoom) panel else null
        placeControlsAndCaptions(stage, head, panel.heightM)
        Log.i(TAG, "built $stage panel ${w}x$hPx $stereo, ${cameras.size} miniscreens, " +
            "at ${pose.t} (head ${head.t}, facing ${head.forward()})")
    }

    /**
     * Pixel size for a stage's main layer. The control room decodes one large frame but the main
     * layer shows only its 16:9 main-screen crop; otherwise the decoded size, which is the only
     * source that tracks the camera being switched to, with a default while the decoder has not
     * reported one yet.
     */
    private fun surfaceSizeFor(stage: VideoStage, width: Int, height: Int): Pair<Int, Int> = when {
        stage == VideoStage.ControlRoom -> 1920 to 1080
        width > 0 && height > 0 -> width to height
        stage == VideoStage.Quad -> 1920 to 1080
        else -> 4096 to 2048
    }

    /**
     * Cameras that own a miniscreen slot, in the control room's mosaic order — the same order the
     * renderer assigns crop rects in. Only the control room's own cameras: a multicam + multiview
     * stream also carries ordinary cameras, which are not in the mosaic.
     */
    private fun miniscreenCameras(h: PlayerHandle): List<Camera> = YbVideo.GetControlRoomCameras(h)

    // ── Camera switching ────────────────────────────────────────────────────────

    /**
     * Switches the active camera — from the camera map or a control-room miniscreen. The panel is
     * rebuilt, if the new camera needs a different staging, once the decoder confirms it: see
     * [cameraListener].
     */
    fun switchToCamera(cameraId: Int) {
        val h = handle ?: return
        val camera = YbVideo.GetCameras(h).find { it.id == cameraId }
        if (camera == null) {
            Log.w(TAG, "switchToCamera($cameraId): no such camera in signaling")
            return
        }
        if (stageFor(camera.geometries) == null) {
            // No compositor staging exists for this projection — a cube map, which the XR apps do
            // not support. The SDK would also refuse to pick a renderer for it.
            Log.w(TAG, "switchToCamera($cameraId, '${camera.name}'): ${camera.geometries} has no staging")
            return
        }
        switchRequestedAtMs = SystemClock.elapsedRealtime()
        Log.i(TAG, "[SWITCH] request cam=$cameraId '${camera.name}' geom=${camera.geometries} " +
            "stage ${videoPanel?.stage} -> ${stageFor(camera.geometries)}")
        scope.launch {
            val result = YbVideo.SwitchCamera(h, cameraId)
            if (result != YbResult.SUCCESS) {
                Log.w(TAG, "[SWITCH] SwitchCamera($cameraId) returned $result")
                videoPanel?.activeCameraId = YbVideo.GetActiveCamera(h)?.id ?: -1
            }
        }
    }

    private fun sinceSwitchRequest(): Long =
        if (switchRequestedAtMs == 0L) -1L else SystemClock.elapsedRealtime() - switchRequestedAtMs

    /**
     * Restages the panel when a confirmed camera switch needs a different projection.
     *
     * The rebuild deliberately waits for confirmation: a switch only reaches the screen once the
     * decoder starts emitting the new representation, and restaging before that paints the *old*
     * camera's frames onto the new camera's geometry — a control-room grid smeared over a 180°
     * dome, in the case that taught PremiumMediaSample this.
     */
    private val cameraListener = object : YbVideoCameraListener {
        /**
         * Logs only. Surfaces must stay attached until the switch is confirmed: the confirmation
         * is produced by a *rendered frame*, so detaching here — for a `DirectRenderer` panel, a
         * `setVideoSurface(null)` — would mean no frame is rendered again and the switch could
         * only ever time out.
         */
        override fun onCameraChangePending(handle: PlayerHandle, incoming: Camera) {
            Log.i(TAG, "[SWITCH] pending cam=${incoming.id} '${incoming.name}' " +
                "(+${sinceSwitchRequest()}ms) -> ${stageFor(incoming.geometries)}")
        }

        override fun onCameraChangeConfirmed(handle: PlayerHandle, camera: Camera) {
            val panel = videoPanel ?: return
            val target = stageFor(camera.geometries)
            Log.i(TAG, "[SWITCH] confirmed cam=${camera.id} '${camera.name}' " +
                "(+${sinceSwitchRequest()}ms) stage ${panel.stage} -> $target")
            if (target == null) return
            panel.activeCameraId = camera.id
            val nowControlRoomRenderer = target == VideoStage.ControlRoom
            val rendererSwapped = nowControlRoomRenderer != usingControlRoomRenderer
            usingControlRoomRenderer = nowControlRoomRenderer
            if (target != panel.stage) {
                // The SDK still holds the registrations of the panel this rebuild destroys. Drop
                // them while the surfaces are alive, so no later activation replays a dead one.
                panel.detachSurfaces()
                rebuildPanelFor(target, handle)
            } else if (rendererSwapped) {
                // Same staging, different renderer — nothing rebuilds, so the panel keeps surfaces
                // the renderer that just came up was never handed. Re-push them.
                Log.i(TAG, "[SWITCH] renderer swapped under a $target panel; restaging surfaces")
                panel.restageSurfaces()
            }
        }

        override fun onCameraChangeCancelled(handle: PlayerHandle, restoredCamera: Camera) {
            // `active now` equal to `restored` means the SDK rolled this switch back; different
            // means a later switch superseded it. GetActiveCamera is right in both cases.
            val activeNow = YbVideo.GetActiveCamera(handle)?.id
            Log.w(TAG, "[SWITCH] CANCELLED (+${sinceSwitchRequest()}ms); " +
                "restored=${restoredCamera.id}, active now $activeNow")
            videoPanel?.activeCameraId = activeNow ?: restoredCamera.id
            // Nothing to restore: surfaces are only given up once a switch is confirmed.
        }
    }

    /**
     * Replaces the current panel with one staged for [stage], keeping the player running.
     *
     * The old panel's surfaces are already detached (see [cameraListener]), so the new panel's
     * registrations are the only ones the renderer sees.
     */
    private fun rebuildPanelFor(stage: VideoStage, h: PlayerHandle) {
        val previous = videoPanel ?: return
        Log.i(TAG, "rebuilding panel: ${previous.stage} -> $stage")
        // A screen replaced by a screen stays where the viewer had put it; anything else is
        // placed fresh in front of them.
        val keepPose = if (previous.stage.isScreen && stage.isScreen) {
            previous.entity.tryGetComponent<Transform>()?.transform
        } else {
            null
        }
        controlRoomLayout.room = null
        previous.destroy()
        videoPanel = null
        buildPanel(stage, h, head(), keepPose) {
            // Playback never stopped; the surfaces only went away for the length of the swap.
            status = null
        }
    }

    /**
     * Asserts the camera to open on: the stream's own default, verbatim.
     *
     * The SDK already selects this camera itself — the signaling control room's
     * default, or the first camera — so asserting it never changes *which* camera plays. What it
     * changes is that the choice is stated: a real camera change is opened on the decoder instead
     * of it inheriting the camera parameters the previous video left in the process-wide tracker.
     */
    private fun assertOpeningCamera(h: PlayerHandle) {
        val camera = YbVideo.GetDefaultCamera(h) ?: return
        switchRequestedAtMs = SystemClock.elapsedRealtime()
        Log.i(TAG, "[SWITCH] asserting opening camera ${camera.id} ('${camera.name}')")
        scope.launch {
            val result = YbVideo.SwitchCamera(h, camera.id)
            if (result != YbResult.SUCCESS) {
                Log.w(TAG, "[SWITCH] opening SwitchCamera(${camera.id}) returned $result")
            }
        }
    }

    /**
     * Tears down the player and its panel.
     *
     * @param showLibrary whether to bring the library back — not when [play] is about to open the
     *   next video straight away.
     */
    /**
     * Closes a video that could not be loaded, back to the library, with a [notice] there.
     * Covers a failure to open (an unreachable manifest or signaling file, say) and a fatal
     * playback error afterwards.
     */
    private fun closeWithError(reason: String) {
        Log.e(TAG, "closing the video: $reason")
        stop()
        notice = VIDEO_LOAD_ERROR
        noticeJob?.cancel()
        noticeJob = scope.launch {
            delay(NOTICE_MS)
            notice = null
        }
    }

    private fun clearNotice() {
        noticeJob?.cancel()
        noticeJob = null
        notice = null
    }

    fun stop(showLibrary: Boolean = true) {
        openJob?.cancel()
        openJob = null
        controlRoomLayout.room = null
        handle?.let {
            YbVideo.removeCameraListener(it, cameraListener)
            YbVideo.removeSubtitleListener(it, subtitleListener)
            // Detach before the panel goes, so the renderer never draws into a dead surface.
            YbVideo.removeOutputSurface(it)
            YbVideo.destroyPlayer(it)
        }
        handle = null
        videoPanel?.destroy()
        videoPanel = null
        nowPlaying = null
        status = null
        captionText = ""
        controls.cameraMapOpen = false
        controls.closeMenu()
        pausedForSystem = false
        wasPlayingBeforePause = false
        panels?.captions?.setComponent(Visible(false))
        if (showLibrary) {
            panels?.library?.setComponent(Visible(true))
            placeLibrary(head())
        }
    }

    /**
     * Brings everything back in front of the viewer: the video (a screen is put back ahead of
     * them, a sphere turned to face where they look), its controls and captions — or the library.
     */
    fun recenter() {
        val head = head()
        val panel = videoPanel
        if (nowPlaying == null) {
            placeLibrary(head)
            return
        }
        if (panel != null) {
            panel.entity.setComponent(Transform(videoPose(panel.stage, head)))
            placeControlsAndCaptions(panel.stage, head, panel.heightM)
        } else {
            placeControlsAndCaptions(VideoStage.Equirect360, head, screenHeightM = 0f)
        }
        controls.show()
    }

    /** The headset went to sleep or the app lost focus: pause, and remember whether to resume. */
    /** The viewer left: headset off, or the system menu opened. Pauses once, however reported. */
    fun pauseForVr() {
        if (pausedForSystem) return
        val h = handle ?: return
        pausedForSystem = true
        // The open menu closes; on return the controls come back without it (see resumeForVr).
        controls.closeMenu()
        // Play intent, not IsPlaying: buffering reads as not playing, so a video still loading
        // went unpaused and its audio started once the buffer filled.
        wasPlayingBeforePause = YbVideo.GetPlayWhenReady(h)
        YbVideo.Pause(h)
    }

    /**
     * The viewer is back. Resumes if it was playing.
     *
     * @param sessionRestarted the VR session was stopped and started again (headset off and on),
     *   after which the panel's surfaces have to be reconnected: see
     *   [VideoPanelEntity.reconnectSurfaces]. Not after the system menu, which only takes focus.
     */
    fun resumeForVr(sessionRestarted: Boolean = false) {
        val h = handle
        if (h != null && sessionRestarted) videoPanel?.reconnectSurfaces()
        if (!pausedForSystem) return
        pausedForSystem = false
        if (h != null && wasPlayingBeforePause) YbVideo.Play(h)
        wasPlayingBeforePause = false
        // The controls come back in their default state: shown, no menu, a full idle period.
        if (nowPlaying != null) controls.show()
    }

    fun destroy() {
        stop(showLibrary = false)
        scope.cancel()
    }

    // ── Placement ──────────────────────────────────────────────────────────────

    private fun head(): Pose =
        (headPoseOrNull() ?: lastHead ?: Pose(Vector3(0f, EYE_HEIGHT_M, 0f))).also { lastHead = it }

    /** Straight ahead of the viewer, where they are looking — like the video it opens. */
    private fun placeLibrary(head: Pose) {
        panels?.library?.setComponent(Transform(poseInFrontOf(head, LIBRARY_DISTANCE_M)))
    }

    /** A screen spawns ahead of the viewer; a sphere is centred on them, facing where they look. */
    private fun videoPose(stage: VideoStage, head: Pose): Pose =
        if (stage.isScreen) poseInFrontOf(head, SCREEN_DISTANCE_M) else poseInFrontOf(head, 0.1f)

    /**
     * Puts the controls below the video and the captions over it.
     *
     * The controls stack's top edge is pinned near its panel's top (see [ControlsPanel]), so the
     * panel is placed to put that edge where it should be. Opening the camera map or the volume
     * popover then grows the stack downward, leaving the toggle row and control panel in place.
     */
    private fun placeControlsAndCaptions(stage: VideoStage, head: Pose, screenHeightM: Float) {
        val p = panels ?: return
        placement = Placement(stage, head, screenHeightM)
        p.controls.setComponent(
            Transform(
                poseInFrontOf(
                    head,
                    controlsDistance(stage),
                    offset = Vector3(0f, controlsCentreY(stage), 0f),
                )
            )
        )
        placeCaptions()
        p.captions.setComponent(Visible(true))
    }

    private fun controlsDistance(stage: VideoStage): Float =
        if (stage.isScreen) SCREEN_CONTROLS_DISTANCE_M else SPHERE_CONTROLS_DISTANCE_M

    /** Height of the controls panel's centre relative to the eye. */
    private fun controlsCentreY(stage: VideoStage): Float {
        val restingTop = if (stage.isScreen) SCREEN_CONTROLS_TOP_M else SPHERE_CONTROLS_TOP_M
        return restingTop + ControlsPanel.STACK_TOP_M - ControlsPanel.HEIGHT_M / 2f
    }

    /**
     * Places the captions where they read best, but always above the controls while those are up.
     *
     * Their own place is a screen's lower third, just in front of it, or a little below the line
     * of sight in a sphere. The controls sit nearer and below that, so while they show the two
     * would overlap. The
     * captions then rise until their bottom edge is just above the stack's top edge, as seen from
     * the eye: the two panels are at different distances, so the edge is matched by angle.
     */
    private fun placeCaptions() {
        val p = panels ?: return
        val at = placement ?: return
        val captionDistance = if (at.stage.isScreen) {
            SCREEN_DISTANCE_M - CAPTION_IN_FRONT_M
        } else {
            SPHERE_CAPTION_DISTANCE_M
        }
        var bottom = if (at.stage.isScreen) {
            -at.screenHeightM / 2f + CAPTION_ABOVE_SCREEN_BOTTOM_M
        } else {
            SPHERE_CAPTION_BOTTOM_Y_M
        }
        if (controls.visible && nowPlaying != null) {
            val panelTop = controlsCentreY(at.stage) + ControlsPanel.HEIGHT_M / 2f
            val stackTop = controlsStackTopDp?.let { panelTop - it / ControlsPanel.DP_PER_METER }
                ?: (panelTop - ControlsPanel.STACK_TOP_M)
            val scale = captionDistance / controlsDistance(at.stage)
            bottom = max(bottom, (stackTop + CAPTION_GAP_ABOVE_CONTROLS_M) * scale)
        }
        p.captions.setComponent(
            Transform(
                poseInFrontOf(
                    at.head,
                    captionDistance,
                    offset = Vector3(0f, bottom + CaptionPanel.HEIGHT_M / 2f, 0f),
                )
            )
        )
    }

    companion object {
        private const val TAG = "ImmersiveViewModel"
        private const val VIDEO_LOAD_ERROR = "The video could not be loaded."
        /** How long the library shows [notice]. */
        private const val NOTICE_MS = 3000L

        /** Standing eye height, for placement before the head is tracked. */
        private const val EYE_HEIGHT_M = 1.6f

        // The library is 1.12m across (see LibraryPanel); this keeps it a comfortable ~40° wide.
        private const val LIBRARY_DISTANCE_M = 1.6f

        /** How far in front of the viewer a screen staging spawns. */
        private const val SCREEN_DISTANCE_M = 2.2f

        // Controls: nearer than the video, the resting stack's top edge below the line of sight.
        private const val SCREEN_CONTROLS_DISTANCE_M = 1.3f
        private const val SCREEN_CONTROLS_TOP_M = -0.3f
        private const val SPHERE_CONTROLS_DISTANCE_M = 1.1f
        private const val SPHERE_CONTROLS_TOP_M = -0.3f

        // Captions, placed by their bottom edge: in front of a screen's lower third, or a little
        // below the line of sight in a sphere — and above the controls while those show.
        private const val CAPTION_IN_FRONT_M = 0.05f
        private const val CAPTION_ABOVE_SCREEN_BOTTOM_M = 0.10f
        private const val SPHERE_CAPTION_DISTANCE_M = 1.8f
        private const val SPHERE_CAPTION_BOTTOM_Y_M = -0.45f
        /** Clearance between the controls' top edge and the captions, at the controls' distance. */
        private const val CAPTION_GAP_ABOVE_CONTROLS_M = 0.03f
    }
}
