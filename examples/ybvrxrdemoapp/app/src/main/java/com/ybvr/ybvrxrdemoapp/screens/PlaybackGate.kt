package com.ybvr.ybvrxrdemoapp.screens

import android.util.Log
import com.ybvr.sdk.common.PlayerHandle
import com.ybvr.sdk.common.getCurrentPosition
import com.ybvr.sdk.common.seek
import com.ybvr.sdk.core.YbVideo

private const val TAG = "PlaybackGate"

/**
 * Starts the player once its picture has somewhere to go, pauses it while the viewer is away, and
 * resumes it on their return if it was playing — the mobile and Quest samples' rules (APP-8,
 * APP-10, APP-13).
 *
 * The viewer can be away for several reasons at once, each reported by its own signal (see
 * [Away]). Playback pauses when the first one starts and resumes when the last one ends, so
 * overlapping signals — Full Space left, then the headset taken off — pause and resume once.
 *
 * It is also the only thing that starts playback from a surface. The surfaces are recreated
 * whenever the system tears them down (standby, leaving Full Space), and each used to call
 * `Play` when it came back, which restarted a video the viewer had paused. Now only the first
 * surface starts playback; later ones leave the play state alone (see [onSurfaceAttached]).
 */
internal class PlaybackGate(private val handle: PlayerHandle) {

    /** Why the viewer cannot see the player. */
    enum class Away {
        /** The activity is paused: headset off or in standby, the app closed or switched away. */
        ActivityPaused,

        /** Not in Full Space, where alone the player's Subspace is drawn: the video is gone. */
        OutOfFullSpace,
    }

    private val away = mutableSetOf<Away>()
    private var started = false
    private var resumeOnReturn = false

    /** Records whether the viewer is away for [reason], pausing or resuming as that changes. */
    fun setAway(reason: Away, isAway: Boolean) {
        val wasAway = away.isNotEmpty()
        val changed = if (isAway) away.add(reason) else away.remove(reason)
        if (!changed) return
        Log.i(TAG, "$reason ${if (isAway) "started" else "ended"}; away for $away")
        val nowAway = away.isNotEmpty()
        // Before the first surface nothing plays yet; onSurfaceAttached decides then.
        if (!started) return
        if (!wasAway && nowAway) {
            // Play intent, not IsPlaying: buffering reads as not playing, so a video still loading
            // or rebuffering went unpaused and its audio started once the buffer filled.
            resumeOnReturn = YbVideo.GetPlayWhenReady(handle)
            YbVideo.Pause(handle)
        } else if (wasAway && !nowAway && resumeOnReturn) {
            resumeOnReturn = false
            YbVideo.Play(handle)
        }
    }

    /**
     * The surface that drives playback has been handed to the SDK.
     *
     * The first time, playback starts — or, if the viewer is already away, starts on their return.
     * Afterwards it is a surface recreated under a video that keeps its play state. If that video is
     * paused nothing new is decoded, and DirectRenderer, which hands the surface straight to the
     * decoder, has no last frame to redraw, so the surface would stay black until playback resumed
     * (SDK-5 on mobile). Seeking to where it is decodes that frame again.
     */
    fun onSurfaceAttached() {
        if (!started) {
            started = true
            if (away.isEmpty()) YbVideo.Play(handle) else resumeOnReturn = true
            return
        }
        if (!YbVideo.GetPlayWhenReady(handle)) handle.seek(handle.getCurrentPosition().coerceAtLeast(0L))
    }
}
