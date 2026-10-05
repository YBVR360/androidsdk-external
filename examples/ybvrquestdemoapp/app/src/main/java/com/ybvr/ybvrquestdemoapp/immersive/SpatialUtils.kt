package com.ybvr.ybvrquestdemoapp.immersive

import com.meta.spatial.core.Pose
import com.meta.spatial.core.Query
import com.meta.spatial.core.Vector3
import com.meta.spatial.core.Quaternion
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.AvatarAttachment
import com.meta.spatial.toolkit.PanelCreationSystem
import com.meta.spatial.toolkit.Transform

// Scene helpers shared by the immersive side. Ported from PremiumMediaSample's Utils.kt.

/** First runtime panel id. Well clear of the aapt-generated `R.id` range used by fixed panels. */
private var nextRuntimePanelId = 1_500_000

/** A fresh registration id for a panel created at runtime (video panels, miniscreens). */
fun nextPanelId(): Int = nextRuntimePanelId++

/**
 * Drops a runtime panel's registration.
 *
 * `registerPanel` keeps the registration and its creator in two maps for the life of the
 * activity, and both capture the surface callbacks — so a panel that is destroyed without this
 * leaks everything its callbacks reference, the player handle included.
 */
fun AppSystemActivity.unregisterPanel(panelId: Int) {
    panelRegistrations.remove(panelId)
    systemManager.findSystem<PanelCreationSystem>().panelCreator.remove(panelId)
}

/**
 * The local viewer's head pose, or `null` before the head avatar attachment has spawned (it
 * appears within the first few frames) or while it still sits at the origin, untracked.
 */
fun headPoseOrNull(): Pose? {
    val head = Query.where { has(AvatarAttachment.id) }
        .filter { isLocal() and by(AvatarAttachment.typeData).isEqualTo("head") }
        .eval()
        .firstOrNull() ?: return null
    val pose = head.getComponent<Transform>().transform
    return if (pose.t.x == 0f && pose.t.y == 0f && pose.t.z == 0f) null else pose
}

/**
 * A pose [distance] meters in front of [head] on the horizontal plane, offset by [offset] and
 * turned [yawDegrees] about the vertical axis, facing away from the viewer — which is the way a
 * panel has to face to be read from where the viewer stands.
 */
fun poseInFrontOf(
    head: Pose,
    distance: Float,
    offset: Vector3 = Vector3(0f, 0f, 0f),
    yawDegrees: Float = 0f,
): Pose {
    val rotated = if (yawDegrees != 0f) head.q.times(Quaternion(0f, yawDegrees, 0f)) else head.q
    val forward = Pose(head.t, rotated).forward()
    // Level: pitching the head should not tip panels up or down.
    forward.y = 0f
    val toTarget = forward.normalize() * distance + offset
    val lookDirection = Vector3(toTarget.x, 0f, toTarget.z)
    return Pose(head.t + toTarget, Quaternion.lookRotation(lookDirection))
}
