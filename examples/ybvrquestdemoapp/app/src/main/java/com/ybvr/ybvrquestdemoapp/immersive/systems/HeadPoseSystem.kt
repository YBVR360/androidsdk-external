package com.ybvr.ybvrquestdemoapp.immersive.systems

import com.meta.spatial.core.Pose
import com.meta.spatial.core.SystemBase
import com.ybvr.ybvrquestdemoapp.immersive.headPoseOrNull

/**
 * Reads the viewer's head pose once per frame.
 *
 * Two consumers:
 *  - [onHeadFound] fires once, on the first frame the head is tracked. Nothing can be placed
 *    relative to the viewer before then.
 *  - [onRotation] gets the orientation every frame, which the host forwards to
 *    `YbVideo.UpdateRotation`. That feed is the immersive counterpart of the 2D player's
 *    `ImmersiveTouchController.reportRotation`: it drives viewport-adaptive streaming, and on OTT
 *    streams a camera switch only commits while reports keep arriving.
 */
class HeadPoseSystem(
    private val onHeadFound: (Pose) -> Unit,
    private val onRotation: (yaw: Float, pitch: Float, roll: Float) -> Unit,
) : SystemBase() {

    private var found = false

    override fun execute() {
        val pose = headPoseOrNull() ?: return
        if (!found) {
            found = true
            onHeadFound(pose)
        }
        // Meta Spatial euler order is (pitch, yaw, roll), in degrees.
        val euler = pose.q.toEuler()
        onRotation(euler.y, euler.x, euler.z)
    }
}
