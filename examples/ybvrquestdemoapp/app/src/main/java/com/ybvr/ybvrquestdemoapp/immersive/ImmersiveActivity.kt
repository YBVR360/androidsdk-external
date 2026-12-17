package com.ybvr.ybvrquestdemoapp.immersive

import android.os.Bundle
import android.util.Log
import com.meta.spatial.compose.ComposeFeature
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.SpatialFeature
import com.meta.spatial.core.Vector3
import com.meta.spatial.runtime.SessionState
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.Grabbable
import com.meta.spatial.toolkit.GrabbableType
import com.meta.spatial.toolkit.MeshCollision
import com.meta.spatial.toolkit.Panel
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.Visible
import com.meta.spatial.vr.LocomotionSystem
import com.meta.spatial.vr.VRFeature
import com.ybvr.ybvrquestdemoapp.R
import com.ybvr.ybvrquestdemoapp.immersive.panels.CaptionPanel
import com.ybvr.ybvrquestdemoapp.immersive.panels.ControlsPanel
import com.ybvr.ybvrquestdemoapp.immersive.panels.LibraryPanel
import com.ybvr.ybvrquestdemoapp.immersive.systems.ControlRoomLayoutSystem
import com.ybvr.ybvrquestdemoapp.immersive.systems.ControllerInputSystem
import com.ybvr.ybvrquestdemoapp.immersive.systems.HeadPoseSystem

/**
 * The app's entry point: a Meta Spatial scene over passthrough. Three in-process Compose panels
 * over [ImmersiveViewModel] — the library, the playback controls and the captions — and the
 * video itself on a Meta compositor layer ([entities.VideoPanelEntity]).
 *
 * Controller input: the trigger shows the controls, or hides them when pressed away from them; B
 * toggles them; holding B returns to the library. See [ControllerInputSystem]. A control room's
 * miniscreens are laid out and picked by [ControlRoomLayoutSystem].
 */
class ImmersiveActivity : AppSystemActivity() {

    private val viewModel = ImmersiveViewModel(this)

    override fun registerFeatures(): List<SpatialFeature> =
        listOf(VRFeature(this), ComposeFeature())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
                // Captions take no input: the ray passes through them to the video and controls.
                captions = Entity.create(
                    listOf(Panel(R.id.CaptionPanel, MeshCollision.NoCollision), start, Visible(false))
                ),
            )
        )
    }

    override fun registerPanels(): List<PanelRegistration> = listOf(
        LibraryPanel.registration(viewModel),
        ControlsPanel.registration(viewModel),
        CaptionPanel.registration(viewModel),
    )

    private fun onHeadFound(head: Pose) {
        Log.i(TAG, "head tracked at ${head.t}")
        viewModel.onHeadFound(head)
    }

    override fun onVRPause() {
        viewModel.pauseForVr()
        super.onVRPause()
    }

    override fun onVRReady() {
        super.onVRReady()
        // onVRReady follows a full session restart, after which the surfaces need reconnecting.
        viewModel.resumeForVr(sessionRestarted = true)
    }

    /**
     * The system menu opening pauses nothing and is no VR pause: the session only drops from
     * FOCUSED to VISIBLE, the app still drawn behind the menu. Pause there and resume on focus,
     * as the mobile app does.
     */
    override fun onSessionStateChanged(state: SessionState) {
        super.onSessionStateChanged(state)
        when (state) {
            SessionState.VISIBLE -> viewModel.pauseForVr()
            SessionState.FOCUSED -> viewModel.resumeForVr()
            else -> Unit
        }
    }

    /**
     * The system recenter (holding the Meta button) re-places the video and panels too. It is the
     * only recenter: the controls have no Recenter chip.
     */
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
