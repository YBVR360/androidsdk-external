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
import com.ybvr.sdk.internal.DirectRenderer
import com.ybvr.sdk.renderer.ControlRoomRenderer
import com.ybvr.ybvrxrdemoapp.data.Video
import com.ybvr.ybvrxrdemoapp.utils.JsonService
import com.ybvr.ybvrxrdemoapp.utils.SharedPref

/**
 * The `VideoContentViewModel` manages the data and logic behind the video content list.
 *
 * SDK initialization ([com.ybvr.sdk.core.YbConfig.initialize]) happens once in
 * [com.ybvr.ybvrxrdemoapp.YbvrXrDemoApp] per the SDK usage guide (§3); this ViewModel only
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

    /** The currently selected video and the playback configuration derived from it. */
    var selectedVideo: Video? = null
    var playbackConfig: PlaybackConfig? = null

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
     * Records the selected [video] and builds the [PlaybackConfig] the player would use to open
     * it, using the new `sdk` module's configuration types.
     *
     * Signaling is only requested for YBVR-hosted manifests: per the SDK usage guide (§4.2),
     * [SignalingConfig.Auto] downloads signaling unconditionally and fails the open on a stream
     * that publishes none, so non-YBVR streams get [SignalingConfig.None].
     *
     * @param video The [Video] the user selected from the content list.
     */
    fun setVideoContent(video: Video) {
        selectedVideo = video
        val url = video.url ?: ""
        val signaling =
            if (publishesSignaling(url)) SignalingConfig.Auto else SignalingConfig.None
        playbackConfig = PlaybackConfig(
            ContentConfig(
                videoUrl = url,
                isLive = video.isLive ?: false,
            ),
            signaling,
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
     * Whether [url] is served by a YBVR origin that publishes a signaling `.json` next to the
     * manifest, and has an extension that [SignalingConfig.Auto] can rewrite. Follows the host
     * predicate from the SDK usage guide (§4.2): match on host (not a substring of the whole
     * URL), and require a rewritable extension.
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
    }
}
