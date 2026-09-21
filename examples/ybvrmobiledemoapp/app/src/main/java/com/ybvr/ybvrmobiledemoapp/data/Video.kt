package com.ybvr.ybvrmobiledemoapp.data
import java.io.Serializable
import java.math.BigInteger
/**
 * Data class that represents a video and all the data that a video Has, this way once we download the config we can
 * use any video correctly.
 * @property videoIndex the index number of the video.
 * @property categoryIndex the index of the main category of the video.
 * @property id the unique identification number of the video.
 * @property name the name of the video.
 * @property description the description of the video.
 * @property visibility if the video is visible for the user or not.
 * @property signalingVersion this decides which geometry will be used in the video rendering.
 * @property playerVersion this shows the player version that the video made for.
 * @property duration how much time the video lasts.
 * @property isHighQuality if the video is High Quality or not.
 * @property activationEpoch In which Epoch the video will be activated (an Epoch is a number that represents all the milliseconds that have passed since January 1st, 1970, at 00:00:00 UTC.)
 * @property expirationEpoch In which Epoch the video will be expire (an Epoch is a number that represents all the milliseconds that have passed since January 1st, 1970, at 00:00:00 UTC.)
 * @property categories All the categories the video belongs to
 * @property url URL of the video in order to download it once the videoPlayer screen is instantiated.
 */
data class Video(
    val videoIndex: Int,
    val categoryIndex: Int,
    val id: Int? = null,
    val name: String? = null,
    val description: String? = null,
    val visibility: String? = null,
    val signalingVersion: String? = null,
    val playerVersion: String? = null,
    val graphicsManifestURL: String? = null,
    val type: String? = null,
    val isAudioRecordingAllowed: Boolean? = null,
    val isLive: Boolean? = null,
    val poster: String? = null,
    val posterTablet: String? = null,
    val largePoster: String? = null,
    val largePosterPortrait: String? = null,
    val largePosterLandscape: String? = null,
    val descriptionPoster: String? = null,
    val descriptionPosterLargePortrait: String? = null,
    val descriptionPosterLargeLandscape: String? = null,
    val producers: String? = null,
    val duration: String? = null,
    val isHighQuality: Boolean? = null,
    val sortingIndex: Int? = null,
    val activationEpoch: BigInteger? = null,
    val expirationEpoch: BigInteger? = null,
    val xlVertical: Any? = null,
    val xlHorizontal: Any? = null,
    val lVertical: Any? = null,
    val lHorizontal: Any? = null,
    val sVertical: Any? = null,
    val sHorizontal: Any? = null,
    val xxl: Any? = null,
    val m: Any? = null,
    val xs: Any? = null,
    val tags: Any? = null,
    val isLiveOngoing: Boolean? = null,
    val isLiveEnded: Boolean? = null,
    val startEpoch: BigInteger? = null,
    val config: String? = null,
    val url: String? = null,
    val additionalMetadata: List<Any>? = null,
    /**
     * Whether a live stream may be seeked within its DVR window.
     *
     * Content metadata, not a property the SDK reports: there is no seekability or live-edge API
     * to read, so the catalogue states it. Ignored unless [isLive] is true. When false, a live
     * stream is edge-only — the transport controls and the scrubber lock.
     */
    val allowsTimeshift: Boolean? = null,
    /**
     * How the content is presented, shown as a tag on its card in the selector: `"immersive"`,
     * `"single-view"` or `"multiview"`.
     *
     * Catalogue metadata. The real projection is only known once signaling resolves and a renderer
     * is chosen — which happens after the viewer has already picked something — so the selector
     * cannot derive it and the catalogue states it instead.
     */
    val contentType: String? = null,
    /**
     * Whether a live stream runs continuously rather than being a bounded event.
     *
     * A match or a session has a start, so "how far in are we" means something and the player
     * shows the elapsed time. A channel that simply runs has no such reference point, so the
     * elapsed label is omitted. Ignored unless [isLive] is true; absent is treated as an event.
     *
     * Catalogue metadata — the SDK reports nothing equivalent.
     */
    val isContinuousLive: Boolean? = null
): Serializable {
    constructor(video: Video) : this(
        video.videoIndex,
        video.categoryIndex,
        video.id,
        video.name,
        video.description,
        video.visibility,
        video.signalingVersion,
        video.playerVersion,
        video.graphicsManifestURL,
        video.type,
        video.isAudioRecordingAllowed,
        video.isLive,
        video.poster,
        video.posterTablet,
        video.largePoster,
        video.largePosterPortrait,
        video.largePosterLandscape,
        video.descriptionPoster,
        video.descriptionPosterLargePortrait,
        video.descriptionPosterLargeLandscape,
        video.producers,
        video.duration,
        video.isHighQuality,
        video.sortingIndex,
        video.activationEpoch,
        video.expirationEpoch,
        video.xlVertical,
        video.xlHorizontal,
        video.lVertical,
        video.lHorizontal,
        video.sVertical,
        video.sHorizontal,
        video.xxl,
        video.m,
        video.xs,
        video.tags,
        video.isLiveOngoing,
        video.isLiveEnded,
        video.startEpoch,
        video.config,
        video.url,
        video.additionalMetadata,
        video.allowsTimeshift,
        video.contentType,
        video.isContinuousLive
    )
    fun isPremiumContent() : Boolean{
        return this.visibility.equals("Blocked", ignoreCase = true)
    }
}


