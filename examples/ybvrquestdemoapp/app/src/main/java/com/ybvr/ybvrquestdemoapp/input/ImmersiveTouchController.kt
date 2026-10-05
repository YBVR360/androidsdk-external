package com.ybvr.ybvrquestdemoapp.input

import android.content.Context
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import com.ybvr.sdk.common.PlayerHandle
import com.ybvr.sdk.core.rendering.ImmersiveCamera
import com.ybvr.sdk.core.YbVideo
import kotlin.math.abs

/**
 * Translates touch gestures into [ImmersiveCamera] movement, and keeps the SDK's viewport
 * reporter in step with what the viewer is actually looking at.
 *
 * Drag pans, fling coasts, pinch zooms, and a single tap is forwarded to [onTap] so the host can
 * toggle its controls. Install it on the view hosting the video:
 *
 * ```kotlin
 * val controller = ImmersiveTouchController(context, camera, handle, onTap = ::toggleControls)
 * videoView.setOnTouchListener { v, e ->
 *     val handled = controller.onTouchEvent(e)
 *     if (!handled && e.action == MotionEvent.ACTION_UP) v.performClick()
 *     handled
 * }
 * ```
 *
 * [camera] may be `null` for flat content, in which case the controller degrades to tap handling
 * only — so the host can install one listener for every stream type.
 *
 * ## Why the yaw/pitch mirror exists
 *
 * [ImmersiveCamera] does not expose its accumulated yaw/pitch as a read, but
 * [YbVideo.UpdateRotation] has to be fed the same angles: it drives viewport-adaptive quality, and
 * — more sharply — a `SwitchCamera` on an OTT stream only *commits* when the viewport-change
 * reporter closes, which this feed drives. Without it a pending switch is cancelled after roughly
 * ten seconds and reverts. So this class keeps a parallel copy of the angles it hands the camera.
 *
 * Keeping that copy honest takes two things the immersive-renderer guide's sketch leaves out:
 *
 * - **Inertia.** After a fling the camera keeps rotating on its own, so a mirror that only tracked
 *   touch deltas would be permanently wrong by the whole coasting distance — and the error
 *   accumulates across flings. [tickInertia] replays the same decay the camera applies, so the
 *   reported angle follows the coast. See its note on the constants.
 * - **180° clamping.** The camera restricts yaw to ±90° for 180° content. [setIs180] mirrors that,
 *   otherwise the reported yaw walks off past the edge of content the viewer cannot even turn to.
 */
class ImmersiveTouchController(
    context: Context,
    private val camera: ImmersiveCamera?,
    private val handle: PlayerHandle,
    private val onTap: () -> Unit,
) {

    // ── Mirrored camera state ───────────────────────────────────────────────────

    private var viewYaw = 0f
    private var viewPitch = 0f
    private var yawVelocity = 0f
    private var pitchVelocity = 0f
    private var fovDegrees = ImmersiveCamera.DEFAULT_FOV
    private var is180 = false

    /** `true` while a fling is still coasting, so the host knows to keep calling [tickInertia]. */
    val isSettling: Boolean get() = yawVelocity != 0f || pitchVelocity != 0f

    // ── Gesture detection ───────────────────────────────────────────────────────

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            // Must return true, or onScroll / onFling are never delivered.
            override fun onDown(e: MotionEvent) = true

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                onTap()
                return true
            }

            override fun onScroll(
                e1: MotionEvent?, e2: MotionEvent,
                distanceX: Float, distanceY: Float,
            ): Boolean {
                // onScroll reports "last minus current", so a rightward drag gives a negative
                // distanceX. Negating it makes a rightward drag a positive (rightward) yaw.
                pan(-distanceX * SENSITIVITY, distanceY * SENSITIVITY)
                return true
            }

            override fun onFling(
                e1: MotionEvent?, e2: MotionEvent,
                velocityX: Float, velocityY: Float,
            ): Boolean {
                val c = camera ?: return false
                // px/s -> degrees/frame at 60fps. velocityY is negated for the same reason
                // distanceY is not: screen y grows downward, pitch grows upward.
                yawVelocity = velocityX * FLING_SCALE
                pitchVelocity = -velocityY * FLING_SCALE
                c.onFling(yawVelocity, pitchVelocity)
                return true
            }
        },
    )

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val c = camera ?: return false
                // Pinching out (scaleFactor > 1) should narrow the field of view, i.e. zoom in.
                fovDegrees = (fovDegrees / detector.scaleFactor)
                    .coerceIn(ImmersiveCamera.MIN_FOV, ImmersiveCamera.MAX_FOV)
                c.setZoom(fovDegrees)
                return true
            }
        },
    )

    // ── Public API ──────────────────────────────────────────────────────────────

    /** Feeds one touch event through the pinch and pan detectors. Returns `true` if handled. */
    fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        // While a pinch is in progress, keep the pan detector out of it — otherwise the second
        // finger's movement is also read as a drag.
        return if (scaleDetector.isInProgress) true else gestureDetector.onTouchEvent(event)
    }

    /**
     * Zooms on a scroll-wheel event. Returns `true` if handled.
     *
     * Quest-specific: a controller ray has no second pointer to pinch with, and Horizon OS delivers
     * the thumbstick to a 2D window as `ACTION_SCROLL` on `AXIS_VSCROLL` — so the thumbstick is
     * the zoom. Pushing it forward (positive scroll) narrows the field of view, like pinching out.
     */
    fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val c = camera ?: return false
        if (event.actionMasked != MotionEvent.ACTION_SCROLL) return false
        val scroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
        if (scroll == 0f) return false
        fovDegrees = (fovDegrees * (1f - scroll * SCROLL_ZOOM_STEP))
            .coerceIn(ImmersiveCamera.MIN_FOV, ImmersiveCamera.MAX_FOV)
        c.setZoom(fovDegrees)
        return true
    }

    /**
     * Advances the mirrored angles by one frame of fling inertia and re-reports them. The host
     * should call this about once per frame while [isSettling] is `true`.
     *
     * The decay reproduced here (x0.9 per frame, stopping below 0.05 deg/frame) is the behaviour
     * the immersive-renderer guide documents for [ImmersiveCamera.onFling]. It is mirrored rather
     * than queried because the camera exposes no read of its angles; if the SDK ever changes the
     * curve, the reported viewport will lag a fling until this matches again.
     */
    fun tickInertia() {
        if (!isSettling) return
        accumulate(yawVelocity, pitchVelocity)
        yawVelocity = decay(yawVelocity)
        pitchVelocity = decay(pitchVelocity)
        report()
    }

    /**
     * Returns the view to centre, matching the Recenter control.
     *
     * [ImmersiveCamera.resetRotation] clears yaw, pitch and inertia. Zoom is deliberately not part
     * of a recentre — a viewer who has framed a shot keeps that framing.
     */
    fun recenter() {
        camera?.resetRotation()
        viewYaw = 0f
        viewPitch = 0f
        yawVelocity = 0f
        pitchVelocity = 0f
        report()
    }

    /**
     * Mirrors the camera's ±90° yaw clamp for 180° content. The renderer applies this to the
     * camera itself on every format change; the host reads the geometry and passes it here so the
     * reported yaw stays inside the same range.
     */
    fun setIs180(is180: Boolean) {
        if (this.is180 == is180) return
        this.is180 = is180
        if (is180) {
            viewYaw = viewYaw.coerceIn(-HALF_SPAN, HALF_SPAN)
            report()
        }
    }

    /**
     * Re-reports the current angles, whether or not anything moved them.
     *
     * The SDK asks for a rotation update every frame, and it is not only about picture quality.
     * On an OTT stream a camera switch is confirmed by the viewport-change reporter, and that
     * reporter only closes while reports keep arriving — [YbVideo.SwitchCamera] emits one and
     * relies on the host for the rest. An immersive camera produces them as a side effect of
     * panning, but a flat camera has no gesture that would, so without a steady beat every switch
     * away from a flat camera goes unconfirmed and is reverted on the SDK's timeout.
     */
    fun reportRotation() = report()

    // ── Internals ───────────────────────────────────────────────────────────────

    private fun pan(yawDelta: Float, pitchDelta: Float) {
        val c = camera ?: return
        c.applyYawPitch(yawDelta, pitchDelta)
        accumulate(yawDelta, pitchDelta)
        report()
    }

    private fun accumulate(yawDelta: Float, pitchDelta: Float) {
        viewYaw = clampYaw(viewYaw + yawDelta)
        viewPitch = (viewPitch + pitchDelta).coerceIn(-90f, 90f)
    }

    /** Wraps to (-180, 180] for 360 content; clamps to ±90° for 180°, as the camera does. */
    private fun clampYaw(yaw: Float): Float =
        if (is180) yaw.coerceIn(-HALF_SPAN, HALF_SPAN)
        else ((yaw + 180f) % 360f + 360f) % 360f - 180f

    private fun decay(v: Float): Float {
        val next = v * INERTIA_DECAY
        return if (abs(next) < INERTIA_STOP) 0f else next
    }

    private fun report() {
        YbVideo.UpdateRotation(handle, viewYaw, viewPitch, 0f)
    }

    private companion object {
        /** Degrees of rotation per pixel of drag. ~750px spans 60deg, one field of view. */
        const val SENSITIVITY = 0.08f

        /** Fling velocity arrives in px/s; the camera wants degrees/frame at 60fps. */
        const val FLING_SCALE = SENSITIVITY / 60f

        /** Mirrors ImmersiveCamera's documented inertia curve. See [tickInertia]. */
        const val INERTIA_DECAY = 0.9f
        const val INERTIA_STOP = 0.05f

        /** Half the yaw span reachable in 180 content. */
        const val HALF_SPAN = 90f

        /** Fraction of the field of view one scroll notch changes. See [onGenericMotionEvent]. */
        const val SCROLL_ZOOM_STEP = 0.08f
    }
}
