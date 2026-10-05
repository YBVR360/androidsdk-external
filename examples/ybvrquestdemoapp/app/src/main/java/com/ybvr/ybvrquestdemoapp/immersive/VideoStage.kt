package com.ybvr.ybvrquestdemoapp.immersive

import com.meta.spatial.runtime.StereoMode
import com.ybvr.sdk.common.Geometry
import com.ybvr.sdk.common.StereoMode as SdkStereoMode

/**
 * How a camera is staged in the scene — the Meta compositor layer its pixels go to.
 *
 * On the immersive side the compositor does the projecting, so unlike the 2D player there is no
 * `ImmersiveRenderer` in the pipeline: the decoded frame goes straight onto a layer shaped for it.
 */
enum class VideoStage {
    /** A screen in the room: flat content. */
    Quad,
    /** A hemisphere around the viewer: 180° equirect and equidome. */
    Equirect180,
    /** A full sphere around the viewer. */
    Equirect360,
    /** A screen in the room showing the main-screen crop of a control-room mosaic. */
    ControlRoom;

    /** Whether this staging sits in the room (grabbable) rather than surrounding the viewer. */
    val isScreen: Boolean get() = this == Quad || this == ControlRoom
}

/**
 * The staging for a camera's projections, or `null` when none of them has a compositor shape.
 * Cameras list alternative encodings, so the first recognised one wins.
 *
 * Cube maps and the adaptive projections return `null`: they are not supported on the XR apps.
 */
fun stageFor(geometries: List<Geometry>): VideoStage? {
    for (geometry in geometries) {
        when (geometry) {
            Geometry.ControlRoom,
            Geometry.ControlRoomV2 -> return VideoStage.ControlRoom

            Geometry.EquidomeMono,
            Geometry.EquidomeStereoBothEyes,
            Geometry.Equirectangular180Mono,
            Geometry.Equirectangular180StereoTopBottom,
            Geometry.Equirectangular180StereoLeftRight -> return VideoStage.Equirect180

            Geometry.Equirectangular360Mono,
            Geometry.Equirectangular360StereoTopBottom,
            Geometry.Equirectangular360StereoLeftRight,
            Geometry.Globe -> return VideoStage.Equirect360

            Geometry.FlatMono,
            Geometry.FlatStereoTopBottom,
            Geometry.FlatStereoLeftRight -> return VideoStage.Quad

            else -> Unit
        }
    }
    return null
}

/** The compositor's name for the SDK's stereo packing. */
fun SdkStereoMode.toCompositor(): StereoMode = when (this) {
    SdkStereoMode.Mono -> StereoMode.None
    SdkStereoMode.TopBottom -> StereoMode.UpDown
    SdkStereoMode.LeftRight -> StereoMode.LeftRight
}
