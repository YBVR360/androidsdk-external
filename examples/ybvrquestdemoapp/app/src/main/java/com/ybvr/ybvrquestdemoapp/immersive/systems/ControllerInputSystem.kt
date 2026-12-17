package com.ybvr.ybvrquestdemoapp.immersive.systems

import android.os.SystemClock
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Query
import com.meta.spatial.core.SystemBase
import com.meta.spatial.core.Vector3
import com.meta.spatial.runtime.ButtonBits
import com.meta.spatial.runtime.HitInfo
import com.meta.spatial.toolkit.Controller
import com.meta.spatial.toolkit.Transform

/**
 * Turns controller input into the few events the immersive player reacts to.
 *
 * There is no video view to tap to toggle the controls, so the buttons and the pointer ray stand
 * in for it. Ported from PremiumMediaSample's
 * `ControlPanelVisibilitySystem` and `PointerInfoSystem`, reduced to events — the host decides what
 * they mean.
 *
 * - [onClick] — a trigger (or A / X / Y) press. `onControls` says whether a ray was on part of the
 *   controls at the time — what the controls panel draws, or a control-room miniscreen, which is a
 *   button of its own — so the host can tell a press *on* the controls from one elsewhere.
 * - [onPointingAtControls] — every frame a ray is on the controls, so they stay up while being
 *   aimed at even without a press.
 * - [onBackShort] / [onBackLong] — B released before / held past [LONG_PRESS_MS].
 *
 * Presses are detected on `buttonState` rising edges rather than `changedButtons`: a media panel
 * registered with `PanelInputOptions(0)` suppresses `changedButtons` while it has focus, and the
 * video panel is under the ray most of the time.
 */
class ControllerInputSystem(
    /** Whether a ray hit is on part of the controls — where on an entity, not just which one. */
    private val isControl: (HitInfo) -> Boolean,
    private val onClick: (onControls: Boolean) -> Unit,
    private val onPointingAtControls: () -> Unit,
    private val onBackShort: () -> Unit,
    private val onBackLong: () -> Unit,
) : SystemBase() {

    private var clickWasDown = false
    private var backDownAt: Long? = null
    private var backLongFired = false

    override fun execute() {
        val controllers = Query.where { has(Controller.id) }.eval()
            .filter { it.isLocal() && it.getComponent<Controller>().isActive }
            .toList()
        if (controllers.isEmpty()) return

        val onControls = controllers.any { rayHit(it)?.let(isControl) == true }
        if (onControls) onPointingAtControls()

        val buttons = controllers.fold(0) { acc, e -> acc or e.getComponent<Controller>().buttonState }

        val clickDown = buttons and CLICK_MASK != 0
        if (clickDown && !clickWasDown) onClick(onControls)
        clickWasDown = clickDown

        handleBack(buttons and ButtonBits.ButtonB != 0)
    }

    private fun handleBack(down: Boolean) {
        val now = SystemClock.uptimeMillis()
        val downAt = backDownAt
        when {
            down && downAt == null -> {
                backDownAt = now
                backLongFired = false
            }
            down && downAt != null && !backLongFired && now - downAt >= LONG_PRESS_MS -> {
                backLongFired = true
                onBackLong()
            }
            !down && downAt != null -> {
                if (!backLongFired) onBackShort()
                backDownAt = null
                backLongFired = false
            }
        }
    }

    /** What [controller]'s pointer ray first hits, out to [RAY_LENGTH_M], if anything. */
    private fun rayHit(controller: Entity): HitInfo? {
        val pose = controller.getComponent<Transform>().transform
        val end = pose * Vector3(0f, 0f, RAY_LENGTH_M)
        return getScene().lineSegmentIntersect(pose.t, end)
    }

    private companion object {
        /** Presses that act as a click. B is excluded — it has short/long semantics of its own. */
        val CLICK_MASK = ButtonBits.ButtonTriggerL or ButtonBits.ButtonTriggerR or
            ButtonBits.ButtonA or ButtonBits.ButtonX or ButtonBits.ButtonY

        const val LONG_PRESS_MS = 800L
        const val RAY_LENGTH_M = 5f
    }
}
