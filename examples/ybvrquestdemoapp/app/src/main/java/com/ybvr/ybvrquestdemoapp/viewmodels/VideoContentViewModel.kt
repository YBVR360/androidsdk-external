package com.ybvr.ybvrquestdemoapp.viewmodels

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import com.ybvr.sdk.common.ContentConfig
import com.ybvr.sdk.common.PlaybackConfig
import com.ybvr.sdk.common.RendererPipeline
import com.ybvr.sdk.common.SignalingConfig
import com.ybvr.sdk.renderer.ControlRoomRenderer
import com.ybvr.sdk.renderer.DirectRenderer
import com.ybvr.ybvrquestdemoapp.data.Video
import com.ybvr.ybvrquestdemoapp.utils.JsonService

/**
 * The video catalogue and the rules for opening its entries.
 *
 * SDK initialization ([com.ybvr.sdk.core.YbConfig.initialize]) happens once in
 * [com.ybvr.ybvrquestdemoapp.YbvrQuestDemoApp]; this only builds the list. The list is loaded from
 * the bundled `res/raw/videos.json`, so it is available immediately regardless of the remote
 * configuration download.
 *
 * @param context The application context used for reading bundled content.
 */
class VideoContentViewModel constructor(
    private val context: Context
) : ViewModel() {

    private val TAG = this@VideoContentViewModel::class.simpleName

    var listOfVideos = mutableListOf<Video>()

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
     * The configuration the **immersive scene** opens [video] with.
     *
     * Signaling is only requested for YBVR-hosted manifests: [SignalingConfig.Auto] downloads
     * signaling unconditionally and fails the open on a stream that publishes none, so non-YBVR
     * streams get [SignalingConfig.None].
     *
     * The Meta compositor does the projecting: the decoded frame goes straight onto a layer shaped
     * for it, so there is no `ImmersiveRenderer`. `DirectRenderer` hands the decoder the layer's
     * surface, and `ControlRoomRenderer` crop-blits control-room mosaics. `DirectRenderer` comes
     * first because the pipeline falls back to its first entry when the stream declares no
     * geometry, which is the case for every stream opened without signaling.
     */
    fun immersivePlaybackConfig(video: Video): PlaybackConfig {
        val url = video.url ?: ""
        return PlaybackConfig(
            ContentConfig(videoUrl = url, isLive = video.isLive ?: false),
            if (opensWithSignaling(video)) SignalingConfig.Auto else SignalingConfig.None,
            RendererPipeline(
                "direct" to DirectRenderer(),
                "controlroom" to ControlRoomRenderer(),
            ),
        )
    }

    /**
     * Whether [video]'s frames carry the YBVR stamp: YBVR V4 streams do, plain DASH/HLS does not.
     * Mirrors the legacy sdksupport rule, VideoContent.isStamped().
     */
    fun carriesStamp(video: Video): Boolean =
        video.signalingVersion.equals("stamped", ignoreCase = true)

    /** Whether [video] is opened with signaling. */
    fun opensWithSignaling(video: Video): Boolean = publishesSignaling(video.url ?: "")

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
    }
}
