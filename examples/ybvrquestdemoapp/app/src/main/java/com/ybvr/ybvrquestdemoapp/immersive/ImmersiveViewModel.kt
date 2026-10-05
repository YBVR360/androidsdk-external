package com.ybvr.ybvrquestdemoapp.immersive

import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Vector3
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.Visible
import com.ybvr.sdk.common.Camera
import com.ybvr.sdk.common.Geometry
import com.ybvr.sdk.common.PlayerHandle
import com.ybvr.sdk.common.PlayerState
import com.ybvr.sdk.common.YbResult
import com.ybvr.sdk.common.getCurrentPosition
import com.ybvr.sdk.common.getPlayerState
import com.ybvr.sdk.common.getVolume
import com.ybvr.sdk.common.setVolume
import com.ybvr.sdk.core.YbVideo
import com.ybvr.sdk.core.YbVideoCameraListener
import com.ybvr.sdk.core.YbVideoSubtitleListener
import com.ybvr.ybvrquestdemoapp.data.Video
import com.ybvr.ybvrquestdemoapp.hybrid.Handoff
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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * Owns the immersive scene's player, the compositor layer it draws into, and where every panel
 * sits.
 *
 * The immersive counterpart of the 2D `VideoPlayerScreen`'s player lifecycle. It lives here
 * rather than in a composable because the player outlives any one panel: the library, the
 * controls and the captions are separate spatial panels, and a camera switch that changes
 * projection replaces the video panel while the player keeps playing.
 *
 * Compose state ([handle], [nowPlaying], [status], [captionText], [controls]) is read directly by
 * the in-process panels — the controls panel derives everything else it shows from [handle] with
 * the same `rememberPlaybackState` the 2D player uses.
 */
class ImmersiveViewModel(private val activity: AppSystemActivity) {

    /** The catalogue and the signaling / pipeline rules, shared with the 2D window. */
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

    /** The active subtitle cue text, empty between cues and while subtitles are off. */
    var captionText by mutableStateOf("")
        private set

    /** Controls visibility with auto-hide — the same holder the 2D player uses. */
    val controls = ControlsVisibility()

    /** The fixed panels' entities, created by the activity once the scene exists. */
    class Panels(val library: Entity, val controls: Entity, val captions: Entity)

    private var panels: Panels? = null

    private val scope = MainScope()
    private var openJob: Job? = null
    private var videoPanel: VideoPanelEntity? = null
    private var wasPlayingBeforePause = false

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
                if (showing) controls.runAutoHide()
            }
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

    /** The controls panel reports where its stack's top edge is; see [placeCaptions]. */
    fun onControlsStackTop(topDp: Float) {
        if (topDp == controlsStackTopDp) return
        controlsStackTopDp = topDp
        placeCaptions()
    }

    /**
     * Whether [entity] is part of the controls, for the controller ray: the controls panel while
     * it shows, or a control-room miniscreen — a button of its own, which picks its camera.
     */
    fun isControl(entity: Entity): Boolean {
        val controlsShowing = controls.visible && nowPlaying != null
        return (controlsShowing && entity == panels?.controls) ||
            videoPanel?.tiles?.any { it.entity == entity } == true
    }

    // ── Controller input (see systems.ControllerInputSystem) ───────────────────

    /**
     * A trigger press. Shows the controls when they are hidden; hides them when pressed away from
     * them — the immersive equivalent of tapping the video in the 2D player. A press on the
     * controls is theirs to handle.
     */
    fun onClick(onControls: Boolean) {
        if (nowPlaying == null) return
        when {
            !controls.visible -> controls.show()
            !onControls -> controls.hide()
        }
    }

    /** A ray resting on the controls keeps them up, as a pointer moving over them does in 2D. */
    fun onPointingAtControls() {
        if (controls.visible) controls.keepAlive()
    }

    /** B: toggles the controls while playing. */
    fun onBackShort() {
        if (nowPlaying != null) controls.toggle()
    }

    /** B held: back to the library. */
    fun onBackLong() {
        if (nowPlaying != null) stop()
    }

    // ── Playback ───────────────────────────────────────────────────────────────

    /**
     * The video as it is playing now, for handing over to the 2D window — or `null` on the
     * library. "Paused" is read from the player state, not `IsPlaying`: a video that happens to be
     * rebuffering at the moment of the switch is still meant to be playing.
     */
    fun handoff(): Handoff? {
        val h = handle ?: return null
        return Handoff.of(
            video = nowPlaying,
            positionMs = h.getCurrentPosition().coerceAtLeast(0L),
            cameraId = YbVideo.GetActiveCamera(h)?.id,
            paused = h.getPlayerState()?.value is PlayerState.Paused,
            volume = h.getVolume(),
        )
    }

    /**
     * Opens [video], stages it on the compositor layer its opening camera needs, and plays.
     *
     * [resume] is a handoff from the 2D window: the video opens in the state it had there —
     * position, camera, paused or playing, volume.
     *
     * The staging is read from the stream rather than declared by the catalogue: the opening
     * camera comes from signaling, so it is only known once `openContent` has parsed it.
     */
    fun play(video: Video, resume: Handoff? = null) {
        stop(showLibrary = false)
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
                Log.e(TAG, "createPlayer failed: $result")
                status = "Could not open video ($result)"
                return@launch
            }
            try {
                val open = YbVideo.openContent(h)
                if (open != YbResult.SUCCESS) {
                    Log.e(TAG, "openContent failed: $open")
                    YbVideo.destroyPlayer(h)
                    status = "Could not open video ($open)"
                    return@launch
                }
            } catch (e: CancellationException) {
                // stop() ran while opening: the handle was never published, so free it here.
                YbVideo.destroyPlayer(h)
                throw e
            }
            resume?.positionMs?.takeIf { it > 0L }?.let { YbVideo.Seek(h, it) }
            // Before the handle is published, so the controls read it back as their start.
            resume?.volume?.let { h.setVolume(it) }
            YbVideo.addSubtitleListener(h, subtitleListener)
            // Registered against the player rather than the panel, so it survives the rebuilds it
            // triggers; removed in stop(), before the player is destroyed.
            YbVideo.addCameraListener(h, cameraListener)
            handle = h
            stage(h, openingCameraId = resume?.cameraId, pauseOnceSettled = resume?.paused == true)
        }
    }

    /**
     * Stages the camera the stream opened on.
     *
     * The staging is read from the stream rather than declared by the catalogue: a multicam
     * stream's opening camera comes from signaling — its control room's default, or the first
     * camera listed — so it is only known once `openContent` has parsed it.
     */
    private fun stage(h: PlayerHandle, openingCameraId: Int?, pauseOnceSettled: Boolean) {
        val camera = YbVideo.GetActiveCamera(h)
        val format = YbVideo.GetVideoFormat(h)
        // A stream with no signaling has no camera and is flat; one whose projection has no
        // compositor shape (cube maps — unsupported on the XR apps) falls back to a screen too.
        val stage = stageFor(camera?.geometries ?: format.geometries) ?: VideoStage.Quad
        usingControlRoomRenderer = stage == VideoStage.ControlRoom
        Log.i(TAG, "staging '${nowPlaying?.name}' cam=${camera?.name} " +
            "geom=${camera?.geometries} -> $stage")
        buildPanel(stage, h, head(), previousPose = null) {
            // Played even for a paused handoff: the opening camera switch below only commits on
            // a rendered frame, so the pause waits until it has settled.
            YbVideo.Play(h)
            status = null
            // Staged on the stream's own opening camera first, even when a handoff names a
            // different one: the decoder is on the opening camera until a switch commits, and a
            // stage built for the handed-over camera would show the opening camera's frames on
            // the wrong geometry. The switch below then rebuilds it, if it has to, on
            // confirmation — like any other switch.
            assertOpeningCamera(h, openingCameraId) {
                if (pauseOnceSettled && handle === h) YbVideo.Pause(h)
            }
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
            cropStamp = nowPlaying?.let(content::carriesStamp) == true,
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
     * Cameras that own a miniscreen slot, in signaling order — the same order the renderer assigns
     * crop rects in.
     */
    private fun miniscreenCameras(h: PlayerHandle): List<Camera> {
        val cameras = YbVideo.GetCameras(h)
        val roomCameras = cameras.filter { camera ->
            camera.geometries.any { it == Geometry.ControlRoomV2 || it == Geometry.ControlRoom }
        }
        return roomCameras.ifEmpty { cameras }
    }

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
                // Committing activated the incoming renderer and replayed every registered surface
                // onto it — but those belong to the panel this rebuild destroys. Dropping the
                // registrations now queues the undo behind the replay while the surfaces are alive.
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
     * Asserts the camera to open on: the one a handoff from the 2D window named ([requestedId]),
     * or else the stream's own default, verbatim.
     *
     * For the default, the SDK already selects this camera itself — the signaling control room's
     * default, or the first camera — so asserting it never changes *which* camera plays. What it
     * changes is that the choice is stated: a real camera change is opened on the decoder instead
     * of it inheriting the camera parameters the previous video left in the process-wide tracker.
     *
     * A requested camera the scene cannot stage (a cube map) is ignored in favour of the default.
     */
    private fun assertOpeningCamera(h: PlayerHandle, requestedId: Int?, onSettled: () -> Unit) {
        val requested = requestedId?.let { id ->
            YbVideo.GetCameras(h).find { it.id == id }?.takeIf { stageFor(it.geometries) != null }
        }
        val camera = requested ?: YbVideo.GetDefaultCamera(h)
        if (camera == null) {
            onSettled()
            return
        }
        switchRequestedAtMs = SystemClock.elapsedRealtime()
        Log.i(TAG, "[SWITCH] asserting opening camera ${camera.id} ('${camera.name}')" +
            if (requested != null) " from handoff" else "")
        scope.launch {
            val result = YbVideo.SwitchCamera(h, camera.id)
            if (result != YbResult.SUCCESS) {
                Log.w(TAG, "[SWITCH] opening SwitchCamera(${camera.id}) returned $result")
            }
            // SwitchCamera suspends until the switch is confirmed or cancelled.
            onSettled()
        }
    }

    /**
     * Tears down the player and its panel.
     *
     * @param showLibrary whether to bring the library back — not when [play] is about to open the
     *   next video straight away.
     */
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
    fun pauseForVr() {
        val h = handle ?: return
        wasPlayingBeforePause = YbVideo.IsPlaying(h)
        if (wasPlayingBeforePause) YbVideo.Pause(h)
    }

    fun resumeForVr() {
        val h = handle ?: return
        if (wasPlayingBeforePause) YbVideo.Play(h)
        wasPlayingBeforePause = false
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
     * The controls stack is centred in its panel (see [ControlsPanel]), so the panel is centred
     * half the resting stack's height below where the resting stack's top edge should be. Opening
     * the camera map or the volume popover then grows the stack evenly about that centre.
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
        return restingTop - ControlsPanel.RESTING_STACK_HEIGHT_M / 2f
    }

    /**
     * Places the captions where they read best, but always above the controls while those are up.
     *
     * Their own place is a screen's lower third, just in front of it, or a little below the line
     * of sight in a sphere. The controls sit nearer and below that, so while they show — and more
     * so with the camera map open, which grows the stack upward — the two would overlap. The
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
                ?: (controlsCentreY(at.stage) + ControlsPanel.RESTING_STACK_HEIGHT_M / 2f)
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
