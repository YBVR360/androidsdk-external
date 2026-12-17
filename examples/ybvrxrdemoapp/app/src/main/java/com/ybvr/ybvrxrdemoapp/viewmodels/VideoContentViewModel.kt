package com.ybvr.ybvrxrdemoapp.viewmodels

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.ybvr.sdk.common.ContentConfig
import com.ybvr.sdk.common.PlaybackConfig
import com.ybvr.sdk.common.RendererPipeline
import com.ybvr.sdk.common.SignalingConfig
import com.ybvr.sdk.renderer.ControlRoomRenderer
import com.ybvr.sdk.renderer.DirectRenderer
import com.ybvr.ybvrxrdemoapp.data.Video
import com.ybvr.ybvrxrdemoapp.utils.JsonService
import com.ybvr.ybvrxrdemoapp.utils.SharedPref

/**
 * The `VideoContentViewModel` manages the data and logic behind the video content list.
 *
 * SDK initialization ([com.ybvr.sdk.core.YbConfig.initialize]) happens once in
 * [com.ybvr.ybvrxrdemoapp.YbvrXrDemoApp]; this ViewModel only
 * builds the selector list. The list is loaded from the bundled `res/raw/videos.json`, so it is
 * available immediately regardless of the remote configuration download.
 *
 * @param context The application context used for reading bundled content.
 */
class VideoContentViewModel constructor(
    private val context: Context
) : ViewModel() {

    private val TAG = this@VideoContentViewModel::class.simpleName

    private val _isConfigDownloaded = MutableLiveData(false)
    val isConfigDownloaded: LiveData<Boolean> = _isConfigDownloaded

    var listOfVideos = mutableListOf<Video>()

    /** The currently selected video. The player builds its configuration from it. */
    var selectedVideo: Video? = null

    /**
     * Whether the selected stream was opened with signaling.
     *
     * Decides where the player screen sources audio and subtitle tracks from: a signalled stream's
     * tracks are a declaration by the content author, so only those are offered, and falling back to
     * whatever the manifest happens to contain would present tracks the author did not publish. Only
     * a stream with no signaling at all uses the manifest as its source.
     */
    var usesSignaling: Boolean = false
        private set

    /**
     * Whether the selected stream's frames carry YBVR stamp pixels.
     *
     * The stamp is a border of data pixels baked into every frame. The flat surfaces show the
     * decoded frame as it is, so the player screen crops the band off them when this is true.
     */
    var isStamped: Boolean = false
        private set

    private var hasInitialized = false

    fun initialize(insideContext: Context, errorCode: Int) {
        if (errorCode == 0) {
            // initialize() is invoked from the composable body on every recomposition;
            // guard so the bundled videos are loaded only once.
            if (hasInitialized) return
            hasInitialized = true

            SharedPref.init(insideContext)

            // Populate the selector from the bundled content immediately so the list is
            // shown even when the remote config download is unavailable (e.g. no network,
            // emulator). SDK init is handled in the Application.
            loadVideos()
            _isConfigDownloaded.value = true
        }
    }

    /**
     * Populates [listOfVideos] with video data parsed from the bundled `res/raw/videos.json`.
     */
    fun loadVideos() {
        Log.w(TAG, "loadVideos: loading bundled content list")
        listOfVideos.clear()
        val jsonService = JsonService()
        val videos = jsonService.parseVideosJsonFromRaw(context)
        videos?.forEach { video ->
            listOfVideos.add(video)
        }
    }

    /**
     * Records the selected [video]. The player builds its [PlaybackConfig] from it with
     * [buildPlaybackConfig].
     *
     * @param video The [Video] the user selected from the content list.
     */
    fun setVideoContent(video: Video) {
        selectedVideo = video
        usesSignaling = publishesSignaling(video.url ?: "")
        isStamped = carriesStamp(video)
    }

    /**
     * Builds a new [PlaybackConfig] for [selectedVideo], or returns `null` when there is none.
     *
     * Call it once per player. Destroying a player releases the renderers in its pipeline, so a
     * configuration must not be handed to a second player — the player screen rebuilt after an
     * activity recreation, say, would get dead renderers (APP-11 on mobile). Each call builds new
     * ones. Not called at selection time, because a renderer starts its render thread when
     * constructed: one built for a configuration no player opens would never be released.
     *
     * Signaling is only requested for YBVR-hosted manifests:
     * [SignalingConfig.Auto] downloads signaling unconditionally and fails the open on a stream
     * that publishes none, so non-YBVR streams get [SignalingConfig.None].
     */
    fun buildPlaybackConfig(): PlaybackConfig? {
        val video = selectedVideo ?: return null
        return PlaybackConfig(
            ContentConfig(
                videoUrl = video.url ?: "",
                isLive = video.isLive ?: false,
            ),
            if (usesSignaling) SignalingConfig.Auto else SignalingConfig.None,
            // Renderer pipeline. DirectRenderer is registered FIRST so it is the default for
            // streams whose geometry isn't known at open time (e.g. ns_flat_mono clips carry no
            // signaling → empty geometry → bestEntryFor returns the first renderer). It claims
            // flat / 180 / 360 / … but NOT ControlRoom, so control-room streams fall through to
            // ControlRoomRenderer, which crops the composite's main + miniscreen regions to their
            // own surfaces. Registering ControlRoomRenderer first would hand no-signaling flat
            // clips to the control-room renderer and break their playback.
            RendererPipeline(
                "direct" to DirectRenderer(),
                "controlroom" to ControlRoomRenderer(),
            ),
        )
    }

    /**
     * Whether [video]'s frames carry the YBVR stamp — the rule behind [isStamped].
     *
     * The mobile and Quest catalogues tag stamped streams `"stamped"`; this one still uses the
     * signaling version, and the legacy sdksupport rule (VideoContent.isStamped()) treats v2 as
     * stamped. V4 streams are stamped too. `ns_flat_mono` ("no signaling") is not.
     */
    private fun carriesStamp(video: Video): Boolean =
        video.signalingVersion?.lowercase() in STAMPED_SIGNALING_VERSIONS

    /**
     * Whether [url] is served by a YBVR origin that publishes a signaling `.json` next to the
     * manifest, and has an extension that [SignalingConfig.Auto] can rewrite. Matches on the
     * host (not a substring of the whole URL) and requires a rewritable extension.
     */
    private fun publishesSignaling(url: String): Boolean {
        val host = runCatching { Uri.parse(url).host }.getOrNull()?.lowercase() ?: return false
        val hostPublishes = SIGNALING_HOSTS.any { host == it || host.endsWith(".$it") }
        val rewritable =
            listOf(".mpd", ".m3u8", ".json").any { url.endsWith(it, ignoreCase = true) }
        return hostPublishes && rewritable
    }

    companion object {
        /** Origins that publish a signaling `.json` next to the manifest. */
        private val SIGNALING_HOSTS = setOf("ybvr.com")

        /** Catalogue `signalingVersion` values whose frames carry the stamp, lowercased. */
        private val STAMPED_SIGNALING_VERSIONS = setOf("stamped", "v2", "v4")
    }
}
