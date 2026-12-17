package com.ybvr.ybvrmobiledemoapp.input

import android.content.Context
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
 * five seconds and reverts. So this class keeps a parallel copy of the angles it hands the camera.
 *
 * Keeping that copy honest takes two things a minimal touch handler leaves out:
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

    /**
     * `true` while the view is at centre, not coasting, and at the default zoom: the state
     * [recenter] returns to. Compose state, so the Recenter control can disable itself when there
     * is nothing to undo.
     */
    var isCentered by mutableStateOf(true)
        private set

    /**
     * Whether [stepTurn] can still turn left / right: always on 360° content, `false` at the edge
     * of the ±90° yaw span on 180°. Compose state, so the step-turn buttons disable themselves.
     */
    var canTurnLeft by mutableStateOf(true)
        private set
    var canTurnRight by mutableStateOf(true)
        private set

    // ── Gesture detection ───────────────────────────────────────────────────────

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            // Must return true, or onScroll / onFling are never delivered.
            override fun onDown(e: MotionEvent) = true

            // On the tap itself, not onSingleTapConfirmed: that one waits out the double-tap
            // timeout, and two quick taps then counted as a double tap, which does nothing here,
            // so neither toggled the controls (APP-7). Double-tap detection is off (below), so
            // every tap arrives here, immediately. Drags, flings and long presses do not.
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                onTap()
                return true
            }

            override fun onScroll(
                e1: MotionEvent?, e2: MotionEvent,
                distanceX: Float, distanceY: Float,
            ): Boolean {
                // onScroll reports "last minus current", so a rightward drag gives a negative
                // distanceX. Negating it makes a rightward drag a positive (rightward) yaw.
                // Vertically the picture follows the finger, as in common 180° players: a drag
                // down (negative distanceY) tilts the view up (UX-M8).
                pan(-distanceX * SENSITIVITY, -distanceY * SENSITIVITY)
                return true
            }

            override fun onFling(
                e1: MotionEvent?, e2: MotionEvent,
                velocityX: Float, velocityY: Float,
            ): Boolean {
                val c = camera ?: return false
                // px/s -> degrees/frame at 60fps. Velocity runs the opposite way to onScroll's
                // distances, so the signs flip relative to pan above: a downward fling
                // (positive velocityY) tilts the view up, as a downward drag does.
                yawVelocity = velocityX * FLING_SCALE
                pitchVelocity = velocityY * FLING_SCALE
                c.onFling(yawVelocity, pitchVelocity)
                updateCentered()
                return true
            }
        },
    ).apply { setOnDoubleTapListener(null) }

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val c = camera ?: return false
                // Pinching out (scaleFactor > 1) should narrow the field of view, i.e. zoom in.
                fovDegrees = (fovDegrees / detector.scaleFactor)
                    .coerceIn(ImmersiveCamera.MIN_FOV, ImmersiveCamera.MAX_FOV)
                c.setZoom(fovDegrees)
                updateCentered()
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
     * Advances the mirrored angles by one frame of fling inertia and re-reports them. The host
     * should call this about once per frame while [isSettling] is `true`.
     *
     * The decay reproduced here (x0.9 per frame, stopping below 0.05 deg/frame) is the behaviour
     * documented for [ImmersiveCamera.onFling]. It is mirrored rather
     * than queried because the camera exposes no read of its angles; if the SDK ever changes the
     * curve, the reported viewport will lag a fling until this matches again.
     */
    fun tickInertia() {
        if (!isSettling) return
        accumulate(yawVelocity, pitchVelocity)
        yawVelocity = decay(yawVelocity)
        pitchVelocity = decay(pitchVelocity)
        updateCentered()
        report()
    }

    /**
     * Returns the view to where playback started, matching the Recenter control: centred and at
     * the default zoom, so Recenter is also the way back from a pinch.
     *
     * [ImmersiveCamera.resetRotation] clears yaw, pitch and inertia only, so the zoom is reset
     * separately.
     */
    fun recenter() {
        camera?.resetRotation()
        fovDegrees = ImmersiveCamera.DEFAULT_FOV
        camera?.setZoom(fovDegrees)
        viewYaw = 0f
        viewPitch = 0f
        yawVelocity = 0f
        pitchVelocity = 0f
        updateCentered()
        report()
    }

    /**
     * Turns the view by [STEP_TURN_DEGREES], right when [right] is `true`, for the step-turn
     * buttons (UX-M9). A right turn is a negative yaw delta: positive yaw moves the picture right,
     * which reads as looking left. Eased over [STEP_TURN_MS] rather than jumped, so it reads as a
     * turn; it goes through the same path as a drag, so the reported angle follows. Taps in quick
     * succession add up. Needs a frame clock: call it from a composition's coroutine scope.
     */
    suspend fun stepTurn(right: Boolean) {
        val target = if (right) -STEP_TURN_DEGREES else STEP_TURN_DEGREES
        var applied = 0f
        animate(0f, target, animationSpec = tween(STEP_TURN_MS)) { value, _ ->
            pan(value - applied, 0f)
            applied = value
        }
    }

    /**
     * Mirrors the camera's ±90° yaw clamp for 180° content. The renderer applies this to the
     * camera itself on every format change; the host reads the geometry and passes it here so the
     * reported yaw stays inside the same range.
     */
    fun setIs180(is180: Boolean) {
        if (this.is180 == is180) return
        this.is180 = is180
        if (is180) viewYaw = viewYaw.coerceIn(-HALF_SPAN, HALF_SPAN)
        updateCentered()
        if (is180) report()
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
        updateCentered()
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

    private fun updateCentered() {
        isCentered = !isSettling &&
            abs(viewYaw) < CENTRE_TOLERANCE && abs(viewPitch) < CENTRE_TOLERANCE &&
            abs(fovDegrees - ImmersiveCamera.DEFAULT_FOV) < FOV_TOLERANCE
        // A right turn lowers yaw (see stepTurn), so the right edge is at -HALF_SPAN.
        canTurnRight = !is180 || viewYaw > -HALF_SPAN + CENTRE_TOLERANCE
        canTurnLeft = !is180 || viewYaw < HALF_SPAN - CENTRE_TOLERANCE
    }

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

        /**
         * Degrees either way that still count as centred, so a drag that ends a hair off centre
         * does not leave Recenter enabled for a move nobody could see.
         */
        const val CENTRE_TOLERANCE = 0.5f

        /** Degrees of field of view either way that still count as the default zoom. */
        const val FOV_TOLERANCE = 0.5f

        /** One step-turn: the design gives no angle; 30° is the common snap-turn step. */
        const val STEP_TURN_DEGREES = 30f
        const val STEP_TURN_MS = 250
    }
}
