package com.ybvr.ybvrmobiledemoapp.viewmodels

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
import com.ybvr.sdk.renderer.ImmersiveRenderer
import com.ybvr.ybvrmobiledemoapp.data.Video
import com.ybvr.ybvrmobiledemoapp.utils.JsonService
import com.ybvr.ybvrmobiledemoapp.utils.SharedPref

/**
 * The renderer the SDK has bound for the stream currently open.
 *
 * [Direct] is the flat pass-through: the decoded frame *is* the picture, so its aspect ratio is
 * meaningful and the surface should letterbox to it. For [Immersive] and [ControlRoom] the
 * renderer draws into the whole surface — reprojecting, or cropping a region out of a composite —
 * so the decoded frame's aspect ratio says nothing about what is on screen and the surface must
 * fill.
 */
enum class ActiveRenderer { None, Immersive, ControlRoom, Direct }

/**
 * The `VideoContentViewModel` manages the data and logic behind the video content list.
 *
 * SDK initialization ([com.ybvr.sdk.core.YbConfig.initialize]) happens once in
 * [com.ybvr.ybvrmobiledemoapp.YbvrMobileDemoApp]; this ViewModel only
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

    /** The video chosen in the library; the player screen builds its configuration from it. */
    var selectedVideo: Video? = null
        private set

    /**
     * The [ImmersiveRenderer] in the pipeline [buildPlaybackConfig] built last, or `null` for
     * streams that open on the flat pass-through path.
     *
     * The player screen needs it to reach [ImmersiveRenderer.camera] — the drag, fling and pinch
     * handlers drive the view through that camera. The SDK owns the renderer's
     * lifetime: `YbVideo.destroyPlayer` calls `RendererPipeline.releaseAll()` → `release()`.
     */
    var activeImmersiveRenderer: ImmersiveRenderer? = null
        private set

    /** The pipeline handed to the SDK, kept so the host can ask which renderer went active. */
    private var activePipeline: RendererPipeline? = null

    /**
     * Whether the open stream was given signaling to parse.
     *
     * This decides where the audio and subtitle menus get their languages, and the two sources
     * behave differently enough that they must not be mixed. Signaling is a declaration by the
     * content author: if it names no tracks, there are none to offer, and falling back to whatever
     * the manifest happens to contain would present tracks the author did not publish. Only a
     * stream with no signaling at all uses the manifest as its source.
     */
    var usesSignaling: Boolean = false
        private set

    /**
     * Whether the open stream carries YBVR stamp pixels.
     *
     * The player screen needs this because the stamp is a border baked into every frame. A GL
     * renderer reads it and then samples inside it, but flat content is handed to the output
     * surface untouched, so on that path the band reaches the screen and has to be cropped away.
     */
    var isStamped: Boolean = false
        private set

    /**
     * Which renderer the SDK currently has bound, read from [RendererPipeline.active].
     *
     * This is the authoritative answer to "what is drawing the picture", and several things hang
     * on it: how the surface is sized, whether pan/zoom/Recenter mean anything, and whether
     * the control-room drawer applies.
     *
     * Read rather than inferred from the geometry list, because inference is unreliable. A camera
     * can declare several geometries, and the SDK's own selection matches on **any** of them in
     * registration order — so a camera declaring both a flat and a 360 projection gets the
     * immersive renderer, which a first-geometry test would miss and an any-geometry test would
     * only get right by coincidence of pipeline ordering.
     */
    fun activeRenderer(): ActiveRenderer = when (activePipeline?.active) {
        null -> ActiveRenderer.None
        activeImmersiveRenderer -> ActiveRenderer.Immersive
        is ControlRoomRenderer -> ActiveRenderer.ControlRoom
        else -> ActiveRenderer.Direct
    }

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

    /** Records the [video] chosen in the library; [buildPlaybackConfig] opens it. */
    fun selectVideo(video: Video) {
        selectedVideo = video
    }

    /**
     * Builds a new [PlaybackConfig] for [selectedVideo], or returns `null` when there is none.
     *
     * Call it once per player. Destroying a player releases the renderers in its pipeline, so a
     * configuration must not be handed to a second player; each call builds new renderers. Not
     * called at selection time, because a renderer starts its render thread when constructed:
     * one built for a configuration no player opens would never be released.
     *
     * Signaling is only requested for YBVR-hosted manifests:
     * [SignalingConfig.Auto] downloads signaling unconditionally and fails the open on a stream
     * that publishes none, so non-YBVR streams get [SignalingConfig.None].
     *
     */
    fun buildPlaybackConfig(): PlaybackConfig? {
        val video = selectedVideo ?: return null
        val url = video.url ?: ""
        val signaling =
            if (publishesSignaling(url)) SignalingConfig.Auto else SignalingConfig.None

        // YBVR V4 streams carry the stamp pixels ImmersiveRenderer's stamped shader reads; plain
        // DASH/HLS does not. Mirrors the legacy sdksupport rule, VideoContent.isStamped().
        val stamped = video.signalingVersion.equals("stamped", ignoreCase = true)

        // Renderer pipeline. Order matters more than capability here: RendererPipeline
        // .bestEntryFor(emptyList()) returns the FIRST registered entry, and a stream opened with
        // SignalingConfig.None reports no geometry at open time. So a no-signaling clip must meet
        // the flat pass-through first — handing it to ImmersiveRenderer would reproject a flat
        // 16:9 frame onto a sphere.
        //
        // For signaling streams the order is immersive → control room → direct: ImmersiveRenderer
        // claims every immersive projection (including the CubeMap32 variants DirectRenderer
        // would render wrong, not blank), ControlRoomRenderer claims only the two ControlRoom
        // geometries, and DirectRenderer catches flat plus anything custom.
        val immersive = if (signaling === SignalingConfig.None) null
                        else ImmersiveRenderer(context, stamped = stamped)
        activeImmersiveRenderer = immersive

        val pipeline = if (immersive == null) {
            RendererPipeline("direct" to DirectRenderer())
        } else {
            RendererPipeline(
                "immersive" to immersive,
                "controlroom" to ControlRoomRenderer(),
                "direct" to DirectRenderer(),
            )
        }

        usesSignaling = signaling !== SignalingConfig.None
        isStamped = stamped
        activePipeline = pipeline
        return PlaybackConfig(
            ContentConfig(
                videoUrl = url,
                isLive = video.isLive ?: false,
            ),
            signaling,
            pipeline,
        )
    }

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
