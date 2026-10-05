package com.ybvr.ybvrquestdemoapp.hybrid

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import com.ybvr.ybvrquestdemoapp.MainActivity
import com.ybvr.ybvrquestdemoapp.data.Video
import com.ybvr.ybvrquestdemoapp.immersive.ImmersiveActivity

private const val TAG = "HybridMode"

/**
 * The video to open in the target mode, identified by its catalogue URL (unique per entry in
 * `videos.json`), or absent to land on the library.
 */
const val EXTRA_VIDEO_URL = "videoUrl"

/** Where to resume that video, in milliseconds. */
const val EXTRA_POSITION_MS = "positionMs"

/** The camera to resume on, for a multicam stream. Absent to open on the stream's default. */
const val EXTRA_CAMERA_ID = "cameraId"

/** Whether the viewer had paused the video; absent or false resumes playing. */
const val EXTRA_PAUSED = "paused"

/** The volume in [0,1] to resume at; absent keeps the player's default. */
const val EXTRA_VOLUME = "volume"

/**
 * A video handed over from the other mode — which one, and the state to resume it in: position,
 * camera, whether it was paused, and its volume. Switching mode should feel like moving the same
 * video, not like opening it again.
 *
 * @param cameraId `null` to open on the stream's own default camera.
 * @param paused whether the viewer had paused it. Paused by the *viewer*, specifically: a video
 *   that is rebuffering at the moment of the switch is still meant to be playing.
 * @param volume `null` to keep the receiving player's default.
 */
data class Handoff(
    val videoUrl: String,
    val positionMs: Long,
    val cameraId: Int? = null,
    val paused: Boolean = false,
    val volume: Float? = null,
) {

    companion object {
        /**
         * The handoff for [video] as it is playing now, or `null` when there is no video to hand
         * over — the other mode then opens on its library.
         *
         * A live stream without timeshift is handed over without a position: it has only one,
         * the live edge, and seeking a fresh player to an offset from its own start would be
         * wrong rather than merely pointless.
         */
        fun of(
            video: Video?,
            positionMs: Long,
            cameraId: Int?,
            paused: Boolean,
            volume: Float,
        ): Handoff? {
            val url = video?.url ?: return null
            val seekable = video.isLive != true || video.allowsTimeshift == true
            return Handoff(
                videoUrl = url,
                positionMs = if (seekable) positionMs else 0L,
                cameraId = cameraId,
                // Likewise, a stream that cannot be paused cannot arrive paused.
                paused = paused && seekable,
                volume = volume.coerceIn(0f, 1f),
            )
        }
    }
}

/**
 * The handoff this intent carries, removing it from the intent as it is read — so a later
 * recreation of the receiving activity does not replay the same handoff and drag the viewer back
 * into a video they had already left.
 */
fun Intent.consumeHandoff(): Handoff? {
    val url = getStringExtra(EXTRA_VIDEO_URL) ?: return null
    val positionMs = getLongExtra(EXTRA_POSITION_MS, 0L)
    val cameraId = if (hasExtra(EXTRA_CAMERA_ID)) getIntExtra(EXTRA_CAMERA_ID, -1) else null
    val paused = getBooleanExtra(EXTRA_PAUSED, false)
    val volume = if (hasExtra(EXTRA_VOLUME)) getFloatExtra(EXTRA_VOLUME, 1f) else null
    listOf(EXTRA_VIDEO_URL, EXTRA_POSITION_MS, EXTRA_CAMERA_ID, EXTRA_PAUSED, EXTRA_VOLUME)
        .forEach(::removeExtra)
    return Handoff(url, positionMs, cameraId, paused, volume)
}

private fun Intent.putHandoff(handoff: Handoff?): Intent = apply {
    handoff ?: return@apply
    putExtra(EXTRA_VIDEO_URL, handoff.videoUrl)
    putExtra(EXTRA_POSITION_MS, handoff.positionMs)
    handoff.cameraId?.let { putExtra(EXTRA_CAMERA_ID, it) }
    putExtra(EXTRA_PAUSED, handoff.paused)
    handoff.volume?.let { putExtra(EXTRA_VOLUME, it) }
}

/**
 * Horizon OS reads this extra off a HOME intent and launches the wrapped [PendingIntent] as a
 * flat panel *inside the home environment*, rather than inside the immersive session that is
 * ending. Undocumented as a constant; the string is the contract.
 */
private const val EXTRA_LAUNCH_IN_HOME = "extra_launch_in_home_pending_intent"

/**
 * Leaves the 2D window for the immersive experience, carrying [handoff] across — or landing on
 * the immersive library when there is none.
 *
 * The caller finishes: both modes open a player of their own, so the one being left has to be
 * gone before the other starts decoding the same stream.
 */
fun Activity.launchImmersive(handoff: Handoff? = null) {
    Log.i(TAG, "-> immersive: ${handoff ?: "library"}")
    val intent = Intent(applicationContext, ImmersiveActivity::class.java).apply {
        action = Intent.ACTION_MAIN
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }.putHandoff(handoff)
    startActivity(intent)
    finish()
}

/**
 * Leaves the immersive experience for the 2D window, carrying [handoff] across — or landing on
 * the 2D library when there is none.
 *
 * A plain `startActivity` would open the panel inside the immersive session, so the panel intent
 * is wrapped in a [PendingIntent] and handed to the home environment to launch instead (the
 * Spatial SDK HybridSample pattern).
 *
 * `FLAG_UPDATE_CURRENT` matters — without it a second switch would reuse the first one's extras
 * and reopen the previous video. It replaces extras rather than merging them, so a handoff without
 * a camera does not inherit the previous one's.
 */
fun Activity.launch2DInHome(handoff: Handoff? = null) {
    Log.i(TAG, "-> 2D: ${handoff ?: "library"}")
    val panelIntent = Intent(applicationContext, MainActivity::class.java).apply {
        action = Intent.ACTION_MAIN
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }.putHandoff(handoff)
    val pendingPanelIntent = PendingIntent.getActivity(
        applicationContext,
        0,
        panelIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val homeIntent = Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_HOME)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .putExtra(EXTRA_LAUNCH_IN_HOME, pendingPanelIntent)
    startActivity(homeIntent)
    // A HOME intent does not finish the caller, and an immersive activity left running would keep
    // its player and its compositor layers alive behind the panel.
    finish()
}
