package com.ybvr.ybvrquestdemoapp.immersive

import android.content.Intent
import android.os.Bundle
import android.util.Log
import com.meta.spatial.compose.ComposeFeature
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.SpatialFeature
import com.meta.spatial.core.Vector3
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.Grabbable
import com.meta.spatial.toolkit.GrabbableType
import com.meta.spatial.toolkit.Panel
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.Visible
import com.meta.spatial.vr.LocomotionSystem
import com.meta.spatial.vr.VRFeature
import com.ybvr.ybvrquestdemoapp.R
import com.ybvr.ybvrquestdemoapp.hybrid.Handoff
import com.ybvr.ybvrquestdemoapp.hybrid.consumeHandoff
import com.ybvr.ybvrquestdemoapp.hybrid.launch2DInHome
import com.ybvr.ybvrquestdemoapp.immersive.panels.CaptionPanel
import com.ybvr.ybvrquestdemoapp.immersive.panels.ControlsPanel
import com.ybvr.ybvrquestdemoapp.immersive.panels.LibraryPanel
import com.ybvr.ybvrquestdemoapp.immersive.systems.ControlRoomLayoutSystem
import com.ybvr.ybvrquestdemoapp.immersive.systems.ControllerInputSystem
import com.ybvr.ybvrquestdemoapp.immersive.systems.HeadPoseSystem

/**
 * The immersive entry point: a Meta Spatial scene over passthrough.
 *
 * Reached from the 2D [com.ybvr.ybvrquestdemoapp.MainActivity] (see hybrid/HybridMode.kt),
 * optionally carrying a video and position to resume. Three in-process Compose panels over
 * [ImmersiveViewModel] — the library, the playback controls and the captions — and the video
 * itself on a Meta compositor layer ([entities.VideoPanelEntity]).
 *
 * Controller input: the trigger shows the controls, or hides them when pressed away from them; B
 * toggles them; holding B returns to the library. See [ControllerInputSystem]. A control room's
 * miniscreens are laid out and picked by [ControlRoomLayoutSystem].
 */
class ImmersiveActivity : AppSystemActivity() {

    private val viewModel = ImmersiveViewModel(this)

    /** A handoff from 2D, played once the head is tracked and there is somewhere to put it. */
    private var pendingHandoff: Handoff? = null

    override fun registerFeatures(): List<SpatialFeature> =
        listOf(VRFeature(this), ComposeFeature())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingHandoff = intent.consumeHandoff()

        // A video app: the thumbsticks should not move the viewer through the room.
        systemManager.unregisterSystem<LocomotionSystem>()
        systemManager.registerSystem(
            HeadPoseSystem(
                onHeadFound = ::onHeadFound,
                onRotation = viewModel::reportHeadRotation,
            )
        )
        systemManager.registerSystem(
            ControllerInputSystem(
                isControl = viewModel::isControl,
                onClick = viewModel::onClick,
                onPointingAtControls = viewModel::onPointingAtControls,
                onBackShort = viewModel::onBackShort,
                onBackLong = viewModel::onBackLong,
            )
        )
        systemManager.registerSystem(ControlRoomLayoutSystem())
    }

    override fun onSceneReady() {
        super.onSceneReady()
        // Passthrough from the start: the viewer stays in their room, and immersive stagings
        // (180°/360°) cover it only while they play.
        scene.enablePassthrough(true)

        // Placed properly once the head is tracked (onHeadFound); this is only somewhere to start.
        val start = Transform(Pose(Vector3(0f, 1.3f, -1.6f)))
        viewModel.attachPanels(
            ImmersiveViewModel.Panels(
                library = Entity.create(
                    listOf(Panel(R.id.LibraryPanel), start, Grabbable(true, GrabbableType.PIVOT_Y))
                ),
                controls = Entity.create(listOf(Panel(R.id.ControlsPanel), start, Visible(false))),
                captions = Entity.create(listOf(Panel(R.id.CaptionPanel), start, Visible(false))),
            )
        )
    }

    override fun registerPanels(): List<PanelRegistration> = listOf(
        LibraryPanel.registration(viewModel, onViewIn2D = ::switchTo2D),
        ControlsPanel.registration(viewModel, onViewIn2D = ::switchTo2D),
        CaptionPanel.registration(viewModel),
    )

    private fun onHeadFound(head: Pose) {
        Log.i(TAG, "head tracked at ${head.t}")
        viewModel.onHeadFound(head)
        pendingHandoff?.let {
            pendingHandoff = null
            play(it)
        }
    }

    /**
     * A handoff arriving while this activity is already up (it is `singleTask`). Plays the new
     * video in place — unlike the 2D side, the scene here survives a change of video.
     */
    override fun onNewIntent(newIntent: Intent) {
        super.onNewIntent(newIntent)
        play(newIntent.consumeHandoff() ?: return)
    }

    private fun play(handoff: Handoff) {
        viewModel.videos.firstOrNull { it.url == handoff.videoUrl }
            ?.let { viewModel.play(it, resume = handoff) }
            ?: Log.w(TAG, "handoff for unknown video ${handoff.videoUrl}")
    }

    private fun switchTo2D() {
        val handoff = viewModel.handoff()
        // Free the decoder before the 2D side opens its own player on the same stream.
        viewModel.stop(showLibrary = false)
        launch2DInHome(handoff)
    }

    override fun onVRPause() {
        viewModel.pauseForVr()
        super.onVRPause()
    }

    override fun onVRReady() {
        super.onVRReady()
        viewModel.resumeForVr()
    }

    /** The system recenter (holding the Meta button) re-places the video and panels too. */
    override fun onRecenter(isUserInitiated: Boolean) {
        super.onRecenter(isUserInitiated)
        viewModel.recenter()
    }

    override fun onSpatialShutdown() {
        viewModel.destroy()
        super.onSpatialShutdown()
    }

    companion object {
        private const val TAG = "ImmersiveActivity"
    }
}
