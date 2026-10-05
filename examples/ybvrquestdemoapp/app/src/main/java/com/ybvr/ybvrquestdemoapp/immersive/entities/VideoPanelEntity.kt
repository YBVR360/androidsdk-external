package com.ybvr.ybvrquestdemoapp.immersive.entities

import android.util.Log
import android.view.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.meta.spatial.core.ComponentBase
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Vector2
import com.meta.spatial.runtime.Crop
import com.meta.spatial.runtime.HitInfo
import com.meta.spatial.runtime.InputListener
import com.meta.spatial.runtime.SceneObject
import com.meta.spatial.runtime.StereoMode
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.Equirect180ShapeOptions
import com.meta.spatial.toolkit.Equirect360ShapeOptions
import com.meta.spatial.toolkit.Grabbable
import com.meta.spatial.toolkit.GrabbableType
import com.meta.spatial.toolkit.MediaPanelRenderOptions
import com.meta.spatial.toolkit.MediaPanelSettings
import com.meta.spatial.toolkit.MediaPanelShapeOptions
import com.meta.spatial.toolkit.MeshCollision
import com.meta.spatial.toolkit.Panel
import com.meta.spatial.toolkit.PanelDimensions
import com.meta.spatial.toolkit.PanelStyleOptions
import com.meta.spatial.toolkit.PixelDisplayOptions
import com.meta.spatial.toolkit.QuadShapeOptions
import com.meta.spatial.toolkit.Scale
import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.TransformParent
import com.meta.spatial.toolkit.VideoSurfacePanelRegistration
import com.meta.spatial.toolkit.Visible
import com.ybvr.sdk.common.Camera
import com.ybvr.sdk.common.PlayerHandle
import com.ybvr.sdk.common.YbResult
import com.ybvr.sdk.core.YbVideo
import com.ybvr.ybvrquestdemoapp.R
import com.ybvr.ybvrquestdemoapp.data.STAMP_CROP_SCALE
import com.ybvr.ybvrquestdemoapp.data.STAMP_EDGE_FRACTION
import com.ybvr.ybvrquestdemoapp.immersive.VideoStage
import com.ybvr.ybvrquestdemoapp.immersive.nextPanelId
import com.ybvr.ybvrquestdemoapp.immersive.panels.TileCuePanel
import com.ybvr.ybvrquestdemoapp.immersive.systems.ControlRoomLayoutSystem
import com.ybvr.ybvrquestdemoapp.immersive.unregisterPanel

/**
 * The compositor staging for one player: a layer shaped for a [VideoStage] and, for a control
 * room, one miniscreen layer per camera beneath it.
 *
 * The panel does not own the player — [handle] belongs to the immersive view model and outlives
 * this panel. What the panel owns is the handoff of its surfaces to the SDK
 * ([YbVideo.setOutputSurface]), so whichever renderer the pipeline has active draws straight into
 * the layers: `DirectRenderer` for the single-surface projections, `ControlRoomRenderer` for a
 * control room, where one decoded frame carries a main screen plus a miniscreen per camera and the
 * renderer crop-blits each region onto its own layer.
 *
 * A compositor layer's shape is frozen when the panel is registered, so a camera switch that
 * changes projection means replacing this panel — see `ImmersiveViewModel`'s camera listener.
 *
 * Ported from PremiumMediaSample's `VideoPanelEntity`, less the player it owned there.
 */
class VideoPanelEntity private constructor(
    private val activity: AppSystemActivity,
    val stage: VideoStage,
    private val handle: PlayerHandle,
    private val widthPx: Int,
    private val heightPx: Int,
    /**
     * Whether to crop the YBVR stamp off the main layer. A compositor layer shows the decoded
     * frame as it is, so a stamped stream's border of data pixels would otherwise be on screen.
     */
    private val cropStamp: Boolean,
    /** Invoked once, when every surface has been handed to the SDK and playback can start. */
    private val onReady: () -> Unit,
) {

    /**
     * One camera miniscreen: its compositor quad, the surface handed to the renderer, and the cue
     * panel laid over it (see [TileCuePanel]).
     */
    class Miniscreen(
        val cameraId: Int,
        val name: String,
        val panelId: Int,
        val entity: Entity,
        val cuePanelId: Int,
        val cueEntity: Entity,
    ) {
        var surface: Surface? = null

        /** A controller ray is on the tile. Compose state: the cue panel draws from it. */
        var hovered by mutableStateOf(false)

        /** A click is held down on the tile. Compose state: the cue panel draws from it. */
        var pressed by mutableStateOf(false)

        /**
         * Key this miniscreen's surface is registered under.
         *
         * Keyed by camera rather than by panel, because the renderer assigns each key a crop slot
         * on first registration and keeps that assignment for the life of the player — a key it
         * has not seen before takes the next slot after the highest one issued. Panel ids are
         * handed out fresh on every rebuild, so keying by panel would push each new control room
         * past the end of the crop table and leave every tile drawing an empty region. The camera
         * a tile shows is what the slot actually corresponds to, and it is the same on both sides
         * of a rebuild.
         */
        val surfaceKey: String = "cam-$cameraId"

        /**
         * Whether the renderer is currently drawing into this miniscreen's surface. Starts
         * `false`: surfaces are parked as they are registered and only unparked once
         * `ControlRoomLayoutSystem` has laid the tile out. See [setMiniscreenVisible].
         */
        var rendering: Boolean = false
    }

    private val mainPanelId = nextPanelId()
    lateinit var entity: Entity
        private set

    /** Physical height of a screen staging in meters; 0 for the spheres. */
    var heightM: Float = 0f
        private set

    private var mainSurface: Surface? = null
    private val miniscreens = mutableListOf<Miniscreen>()
    private var surfacesRegistered = false
    private var readyFired = false

    /** Miniscreens in slot order. Read by `ControlRoomLayoutSystem`; empty unless control room. */
    val tiles: List<Miniscreen>
        get() = miniscreens

    /** Physical size of each tile, fixed when they are created. See [ControlRoomLayoutSystem]. */
    var tileSize: Vector2 = Vector2(0f, 0f)
        private set

    /** Whether the tiles should currently be laid out and drawn. */
    var tilesVisible: Boolean = false
        private set

    /**
     * The camera the main screen shows. Set optimistically on a pick, settled by the host. Compose
     * state: the selected tile's cue follows it.
     */
    var activeCameraId by mutableIntStateOf(-1)

    /** Where a miniscreen pick goes. Routed through the host, which may have to rebuild this. */
    var onSelectCamera: ((Int) -> Unit)? = null

    // ── Main screen ──────────────────────────────────────────────────────────────

    private fun createMainPanel(stereo: StereoMode, pose: Pose) {
        // The control room's crops are split out by the renderer, so the compositor sees mono.
        val layerStereo = if (stage == VideoStage.ControlRoom) StereoMode.None else stereo
        val aspect = pictureAspect(widthPx, heightPx, layerStereo)
        heightM = if (stage.isScreen) SCREEN_WIDTH_M / aspect else 0f
        // The control room's main layer is the renderer's blit of a region inside the mosaic, not
        // the decoded frame, so it carries no stamp.
        val crop = cropStamp && stage != VideoStage.ControlRoom
        // Cropping shrinks the layer's footprint along with what it samples, so a cropped screen
        // is registered that much larger and still shows SCREEN_WIDTH_M of picture. A sphere just
        // loses the cropped sliver of its angular span.
        val shapeScale = if (crop) STAMP_CROP_SCALE else 1f

        activity.registerPanel(
            VideoSurfacePanelRegistration(
                mainPanelId,
                surfaceConsumer = { _, surface ->
                    Log.d(TAG, "main surface ready: $stage ${widthPx}x$heightPx $layerStereo")
                    mainSurface = surface
                    tryRegisterSurfaces()
                },
                settingsCreator = {
                    MediaPanelSettings(
                        shape = shapeFor(stage, aspect, shapeScale),
                        display = PixelDisplayOptions(width = widthPx, height = heightPx),
                        rendering = MediaPanelRenderOptions(
                            isDRM = false,
                            stereoMode = layerStereo,
                            // Every staging goes behind the scene's UI panels. A media panel is a
                            // compositor layer, and at zIndex >= 0 it is drawn over the eye buffer
                            // — so over the controls and the captions, which sit in front of it or
                            // inside the sphere.
                            zIndex = -1,
                        ),
                        style = PanelStyleOptions(R.style.PanelAppThemeTransparent),
                    )
                },
                panelSetup = { panel, _ -> if (crop) panel.setCrop(STAMP_CROP) },
            )
        )

        val components = mutableListOf<ComponentBase>(Panel(mainPanelId), Transform(pose))
        if (stage.isScreen) {
            // A screen can be moved around the room; a sphere is centred on the viewer. The
            // dimensions are what a control room's miniscreens are laid out against.
            components += PanelDimensions(Vector2(SCREEN_WIDTH_M, heightM))
            components += Scale()
            components += Grabbable(true, GrabbableType.PIVOT_Y)
        }
        entity = Entity.create(components)
    }

    // ── Miniscreens ──────────────────────────────────────────────────────────────

    /**
     * Creates one miniscreen per camera, each a media layer that is also a button.
     *
     * Each quad is registered at its final laid-out size rather than scaled into place, so that
     * what the controller ray hits is exactly what is drawn. A click reaches the tile through the
     * Spatial SDK's panel input: the scene object's [InputListener] fires `onClick` when a
     * controller button in the panel's `PanelInputOptions` (the default set, the trigger among
     * them) is released over it.
     */
    private fun createMiniscreens(cameras: List<Camera>) {
        if (cameras.isEmpty()) {
            Log.w(TAG, "control room with no cameras in signaling — no miniscreens")
            return
        }
        val size = ControlRoomLayoutSystem.tileSize(heightM, cameras.size)
        tileSize = size
        cameras.forEach { camera ->
            val panelId = nextPanelId()
            val miniEntity = Entity.create(
                Panel(panelId),
                Transform(),
                TransformParent(entity),
                Visible(false),
                PanelDimensions(size),
            )
            // The cue sits over the tile and lets the controller ray through to it.
            val cuePanelId = nextPanelId()
            val cueEntity = Entity.create(
                Panel(cuePanelId, MeshCollision.NoCollision),
                Transform(),
                TransformParent(miniEntity),
                Visible(false),
            )
            // Recorded before the panel is registered so the surface callback always has
            // somewhere to land, whenever it fires.
            val mini =
                Miniscreen(camera.id, camera.name, panelId, miniEntity, cuePanelId, cueEntity)
            miniscreens.add(mini)
            activity.registerPanel(
                TileCuePanel.registration(
                    cuePanelId,
                    tileWidthM = size.x,
                    tileHeightM = size.y,
                    hovered = { mini.hovered },
                    pressed = { mini.pressed },
                    selected = { activeCameraId == camera.id },
                )
            )

            activity.registerPanel(
                VideoSurfacePanelRegistration(
                    panelId,
                    surfaceConsumer = { _, surface ->
                        mini.surface = surface
                        tryRegisterSurfaces()
                    },
                    settingsCreator = {
                        MediaPanelSettings(
                            shape = QuadShapeOptions(size.x, size.y),
                            display = PixelDisplayOptions(width = MINI_WIDTH_PX, height = MINI_HEIGHT_PX),
                            rendering = MediaPanelRenderOptions(
                                isDRM = false,
                                stereoMode = StereoMode.None,
                                zIndex = -1,
                            ),
                            style = PanelStyleOptions(R.style.PanelAppThemeTransparent),
                        )
                    },
                    panelSetup = { panel, _ ->
                        panel.addInputListener(object : InputListener {
                            override fun onHoverStart(
                                receiver: SceneObject,
                                sourceOfInput: Entity,
                            ) {
                                mini.hovered = true
                            }

                            override fun onHoverStop(receiver: SceneObject, sourceOfInput: Entity) {
                                mini.hovered = false
                                mini.pressed = false
                            }

                            override fun onClickDown(
                                receiver: SceneObject,
                                hitInfo: HitInfo,
                                sourceOfInput: Entity,
                            ) {
                                mini.pressed = true
                            }

                            override fun onClick(
                                receiver: SceneObject,
                                hitInfo: HitInfo,
                                sourceOfInput: Entity,
                            ) {
                                mini.pressed = false
                                selectCamera(camera.id)
                            }
                        })
                    },
                )
            )
        }
    }

    // ── Surface registration ─────────────────────────────────────────────────────

    /**
     * Hands every surface to the renderer once they have all arrived. Miniscreens take crop slots
     * in registration order, so partial registration would put the wrong crop region on the wrong
     * screen.
     */
    private fun tryRegisterSurfaces() {
        if (surfacesRegistered) return
        val main = mainSurface ?: return
        if (stage == VideoStage.ControlRoom && miniscreens.any { it.surface == null }) return

        var allAccepted = true
        val mainResult = YbVideo.setOutputSurface(handle, main, widthPx, heightPx)
        if (mainResult != YbResult.SUCCESS) Log.w(TAG, "main surface rejected: $mainResult")
        miniscreens.forEach { mini ->
            val result =
                YbVideo.setOutputSurface(handle, mini.surface!!, MINI_WIDTH_PX, MINI_HEIGHT_PX, mini.surfaceKey)
            if (result != YbResult.SUCCESS) {
                // Almost always UNSUPPORTED_CONFIG_CHAIN: secondary surfaces are refused while a
                // single-surface renderer is active, and the refusal drops the registration rather
                // than deferring it. Leaving `surfacesRegistered` false marks the set as incomplete
                // so the next restage re-pushes it — see [restageSurfaces].
                Log.w(TAG, "miniscreen ${mini.name} rejected: $result")
                allAccepted = false
            }
            // Park immediately, in the same iteration as the registration.
            //
            // Miniscreens are born Visible(false) and are not laid out — so nothing unparks them
            // — until `tilesVisible` flips below. Registering them enabled would let
            // the renderer draw into panels the compositor is not consuming, fill their buffer
            // queues, and block its render thread. That is unrecoverable from here:
            // `setOutputSurfaceEnabled` posts to that same thread, so the park that would fix it
            // queues up behind the stall.
            mini.rendering = false
            YbVideo.setOutputSurfaceEnabled(handle, false, mini.surfaceKey)
        }
        surfacesRegistered = allAccepted
        // Crop rects are derived from the video format; re-push it now that every surface has a
        // slot.
        if (miniscreens.isNotEmpty()) YbVideo.refreshVideoFormat(handle)
        tilesVisible = miniscreens.isNotEmpty()
        Log.i(TAG, "registered main + ${miniscreens.size} miniscreen surfaces ($stage)")

        if (!readyFired) {
            readyFired = true
            onReady()
        }
    }

    /**
     * Re-pushes every surface onto whichever renderer is active now.
     *
     * The SDK deliberately does not replay registered surfaces when a camera switch activates a
     * different renderer — the outgoing panel's quads are usually about to be destroyed, so
     * replaying them would hand MediaCodec a dead surface. It leaves the restage to the host,
     * which normally happens implicitly: a switch that changes projection rebuilds the panel.
     *
     * This covers the case where it does not. Two cameras can need different renderers and the
     * same staging — a flat camera and a control room both stage as a screen — so the panel
     * survives the switch with surfaces the new renderer has never been given.
     */
    fun restageSurfaces() {
        surfacesRegistered = false
        tryRegisterSurfaces()
    }

    /**
     * Shows or hides one miniscreen, parking its output surface for as long as it is hidden.
     *
     * Both halves matter. A `Visible(false)` compositor panel stops being submitted, so nothing
     * acquires its buffers; left registered and enabled, it fills its BufferQueue and then blocks
     * the control-room renderer's single render thread, freezing every other surface behind it —
     * the main screen included. Parking tells the SDK to skip the surface while keeping its
     * registration and crop slot, so showing it again costs nothing.
     *
     * The two guards are separate because the two states have different owners and legitimately
     * diverge: a restage re-registers and re-parks every surface without touching the entities.
     */
    fun setMiniscreenVisible(mini: Miniscreen, isVisible: Boolean) {
        if (mini.entity.tryGetComponent<Visible>()?.isVisible != isVisible) {
            mini.entity.setComponent(Visible(isVisible))
            mini.cueEntity.setComponent(Visible(isVisible))
        }
        if (mini.rendering == isVisible) return
        // Nothing to park yet — retried on the next layout pass once the surfaces land.
        if (!surfacesRegistered) return
        mini.rendering = isVisible
        YbVideo.setOutputSurfaceEnabled(handle, isVisible, mini.surfaceKey)
    }

    /** A miniscreen was picked. */
    fun selectCamera(cameraId: Int) {
        if (cameraId == activeCameraId) return
        activeCameraId = cameraId
        onSelectCamera?.invoke(cameraId)
    }

    // ── Teardown ─────────────────────────────────────────────────────────────────

    /**
     * Unregisters this panel's surfaces from the SDK while the player keeps running.
     *
     * Called when a confirmed camera switch is about to replace this panel: committing the switch
     * activated the incoming renderer and replayed the registered surfaces onto it, but they
     * belong to the panel being destroyed. A replayed surface reaches ExoPlayer as an async
     * `setVideoSurface`, so without this the compositor layer is gone by the time MediaCodec picks
     * it up and playback dies. Dropping the registrations queues the undo behind the replay while
     * the surfaces are still alive.
     */
    fun detachSurfaces() {
        if (!surfacesRegistered && mainSurface == null) return
        miniscreens.forEach { YbVideo.removeOutputSurface(handle, it.surfaceKey) }
        YbVideo.removeOutputSurface(handle)
        surfacesRegistered = false
        tilesVisible = false
    }

    /** Detaches the surfaces and destroys every layer. The player is left running. */
    fun destroy() {
        detachSurfaces()
        miniscreens.forEach { mini ->
            mini.cueEntity.destroy()
            activity.unregisterPanel(mini.cuePanelId)
            mini.entity.destroy()
            activity.unregisterPanel(mini.panelId)
        }
        miniscreens.clear()
        entity.destroy()
        activity.unregisterPanel(mainPanelId)
    }

    companion object {
        private const val TAG = "VideoPanelEntity"

        /** Width of a screen staging, in meters. Height follows the picture's aspect ratio. */
        const val SCREEN_WIDTH_M = 2.4f

        /** Radius of the immersive stagings. Far enough that the sphere reads as infinitely far. */
        private const val SPHERE_RADIUS_M = 50f

        /** Pixel size of each miniscreen layer. CRv2 crops are 468×264. */
        const val MINI_WIDTH_PX = 480
        const val MINI_HEIGHT_PX = 270

        /**
         * Registers the layers and spawns the entities at [pose].
         *
         * @param widthPx the frame's pixel size, which the main layer's buffer is created at.
         * @param stereo how the frame is packed; the compositor splits it per eye.
         * @param cameras for a control room, the cameras that get a miniscreen, in signaling order
         *   — the order the renderer assigns crop slots in.
         * @param cropStamp whether the stream is stamped, so the main layer crops the stamp off.
         */
        fun create(
            activity: AppSystemActivity,
            handle: PlayerHandle,
            stage: VideoStage,
            stereo: StereoMode,
            widthPx: Int,
            heightPx: Int,
            pose: Pose,
            cameras: List<Camera>,
            cropStamp: Boolean,
            onReady: () -> Unit,
        ): VideoPanelEntity {
            val panel =
                VideoPanelEntity(activity, stage, handle, widthPx, heightPx, cropStamp, onReady)
            panel.createMainPanel(stereo, pose)
            if (stage == VideoStage.ControlRoom) panel.createMiniscreens(cameras)
            return panel
        }

        /** The stamp band off every edge, as the normalized sub-rect a layer samples. */
        private val STAMP_CROP = Crop(
            left = STAMP_EDGE_FRACTION,
            top = STAMP_EDGE_FRACTION,
            right = 1f - STAMP_EDGE_FRACTION,
            bottom = 1f - STAMP_EDGE_FRACTION,
        )

        private fun shapeFor(
            stage: VideoStage,
            aspect: Float,
            scale: Float,
        ): MediaPanelShapeOptions =
            when (stage) {
                VideoStage.Equirect180 -> Equirect180ShapeOptions(SPHERE_RADIUS_M)
                VideoStage.Equirect360 -> Equirect360ShapeOptions(SPHERE_RADIUS_M)
                VideoStage.Quad, VideoStage.ControlRoom -> QuadShapeOptions(
                    width = SCREEN_WIDTH_M * scale,
                    height = SCREEN_WIDTH_M / aspect * scale,
                )
            }

        /** One eye's aspect ratio: a stereo frame packs two pictures into one buffer. */
        private fun pictureAspect(widthPx: Int, heightPx: Int, stereo: StereoMode): Float {
            val w = widthPx * if (stereo == StereoMode.LeftRight) 0.5f else 1f
            val h = heightPx * if (stereo == StereoMode.UpDown) 0.5f else 1f
            return if (w > 0f && h > 0f) w / h else 16f / 9f
        }
    }
}
