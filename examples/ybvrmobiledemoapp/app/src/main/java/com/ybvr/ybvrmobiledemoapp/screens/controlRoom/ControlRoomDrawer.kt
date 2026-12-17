package com.ybvr.ybvrmobiledemoapp.screens.controlRoom

import android.util.Log
import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ybvr.sdk.common.Camera
import com.ybvr.sdk.common.PlayerHandle
import com.ybvr.sdk.common.YbResult
import com.ybvr.sdk.core.YbVideo
import com.ybvr.ybvrmobiledemoapp.R
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.PbcIcon
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.PbcIconImage
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.PbcLabelLarge
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.PbcTokens

private const val TAG = "ControlRoomDrawer"

/**
 * The multicamera drawer for control-room streams.
 *
 * A control-room stream is a single composite frame: the server tiles the main programme and every
 * camera into one picture, and the SDK's `ControlRoomRenderer` crops each region onto its own
 * output surface. This drawer hosts the per-camera crops as a scrollable column of live
 * miniscreens along the right edge, over the main video.
 *
 * ```
 *  ┌───────────────────────────┬──┬───────┐
 *  │                           │  │ CAM 1 │
 *  │        main video         │ ‹│ CAM 2 │
 *  │                           │  │ CAM 3 │
 *  └───────────────────────────┴──┴───────┘
 *                           rail  tiles
 * ```
 *
 * Collapsed it is just the [RAIL_W]dp rail with its chevron; expanded it adds the [TILES_W]dp tile
 * column. The host reads [DRAWER_EXPANDED_W] to inset its controls so the bar does not run
 * underneath.
 *
 * ## Crop slots
 *
 * The renderer assigns crop slot 0 to `MAIN_SURFACE` and slots 1..N to the other surfaces in
 * registration order — so the minis are registered here in signaling camera order, keyed
 * `cam-<id>`. Once every mini has a slot, [YbVideo.refreshVideoFormat] re-derives the crop rects.
 *
 * The main surface is *not* owned here: the host's `YbVideoView` already registers it under
 * `MAIN_SURFACE`, which is keyed rather than positional, so it takes slot 0 whenever it arrives.
 * The refresh below fires on the mini count alone, assuming the main is attached by then — it is
 * in practice, because the view attaches before this drawer first composes. If crops ever come out
 * shifted on a slow device, this is the assumption to check first.
 */
@Composable
fun ControlRoomDrawer(
    handle: PlayerHandle,
    cameras: List<Camera>,
    activeCameraId: Int?,
    expanded: Boolean,
    onToggle: () -> Unit,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Re-derive crop rects once every miniscreen has claimed a slot.
    var registered by remember(handle, cameras.size) { mutableStateOf(0) }
    LaunchedEffect(registered, cameras.size, handle) {
        if (cameras.isNotEmpty() && registered >= cameras.size) {
            YbVideo.refreshVideoFormat(handle)
        }
    }

    val width by animateDpAsState(
        targetValue = if (expanded) DRAWER_EXPANDED_W else RAIL_W,
        label = "controlRoomDrawerWidth",
    )

    // Clipped: the tiles below are laid out at full width from the start and the animated width
    // reveals them, rather than squeezing them.
    Row(modifier = modifier.fillMaxHeight().width(width).clipToBounds()) {
        // Rail: the always-visible grab edge, with the design's side-panel open or close icon
        // (UX-M2).
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(RAIL_W)
                .background(PbcTokens.BackgroundLvl1.copy(alpha = RAIL_ALPHA))
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            PbcIconImage(
                icon = if (expanded) PbcIcon.SidePanelClose else PbcIcon.SidePanelOpen,
                tint = PbcTokens.TitleOnBackground,
            )
        }

        if (expanded) {
            // Fixed at TILES_W whatever room the animating drawer gives it. Squeezed to that room
            // instead, every tile's TextureView would be resized on each frame of the animation,
            // and every resize re-registers its surface with the renderer.
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                    .width(TILES_W)
                    .background(PbcTokens.BackgroundLvl1)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(TILE_GAP),
            ) {
                cameras.forEach { camera ->
                    ControlRoomTile(
                        handle = handle,
                        camera = camera,
                        selected = camera.id == activeCameraId,
                        onClick = { onSelect(camera.id) },
                        onRegistered = { registered++ },
                        onUnregistered = { registered-- },
                    )
                }
            }
        }
    }
}

/**
 * One miniscreen: a [TextureView] whose surface is handed to the SDK under `cam-<id>`, so the
 * control-room renderer blits that camera's crop into it, with the camera name and selection state
 * over the top.
 *
 * ## Why a TextureView and not a SurfaceView
 *
 * A [SurfaceView] is not drawn into the app window at all — it gets its own compositor layer, and
 * the window is punched transparent where it sits so that layer shows through. Anything the app
 * draws inside that hole can be erased by the punch, which is why the camera name, the selection
 * border and the scrim never appeared over these tiles. `setZOrderMediaOverlay` only orders the
 * surface against *other surfaces*; it does not put window content back on top of it.
 *
 * A [TextureView] is an ordinary view: it renders into the window like any other, so Compose
 * content layered over it composites normally and no z-ordering games are needed. The cost is an
 * extra copy per frame, which is irrelevant at thumbnail size — and the main video keeps its
 * SurfaceView, where the efficiency actually matters and nothing is drawn inside its bounds.
 *
 * ## Why the buffer is the size of the view
 *
 * The renderer's `glViewport` is the size given to `setOutputSurface`, so that has to match the
 * buffer. Do not pin the buffer to another size with [SurfaceTexture.setDefaultBufferSize]: coming
 * back from the background, a [TextureView] rebuilds its layer around the same texture and resets
 * the buffer to the view's size, without calling any listener. A pinned size is lost, and the
 * picture is drawn into one corner of the larger buffer.
 */
@Composable
private fun ControlRoomTile(
    handle: PlayerHandle,
    camera: Camera,
    selected: Boolean,
    onClick: () -> Unit,
    onRegistered: () -> Unit,
    onUnregistered: () -> Unit,
) {
    val key = "cam-${camera.id}"
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clickable(onClick = onClick),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    // The Surface wrapping the texture is ours to close once the SDK has let go.
                    var surface: Surface? = null
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            texture: SurfaceTexture, width: Int, height: Int,
                        ) {
                            val s = Surface(texture).also { surface = it }
                            val result = YbVideo.setOutputSurface(handle, s, width, height, key)
                            if (result != YbResult.SUCCESS) {
                                Log.w(TAG, "setOutputSurface($key): $result")
                            }
                            onRegistered()
                        }

                        override fun onSurfaceTextureSizeChanged(
                            texture: SurfaceTexture, width: Int, height: Int,
                        ) {
                            // Registering the same key again is how a resize is signalled.
                            surface?.let { YbVideo.setOutputSurface(handle, it, width, height, key) }
                        }

                        override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                            YbVideo.removeOutputSurface(handle, key)
                            onUnregistered()
                            surface?.release()
                            surface = null
                            // Let the platform release the texture: the SDK has been told to stop
                            // drawing into it above.
                            return true
                        }

                        override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                    }
                }
            },
        )

        // Scrim so the name stays readable over arbitrary video.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))
            )
        )

        Text(
            text = camera.name,
            style = PbcLabelLarge,
            color = PbcTokens.TitleOnBackground,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = LABEL_BOTTOM_PADDING),
        )

        // Active camera (Figma node 769:8816): a white stroke and a pin badge top-left, as in
        // the XR app, instead of the bottom underline (UX-M3).
        if (selected) {
            Box(Modifier.fillMaxSize().border(SELECTED_STROKE, Color.White))
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(PIN_INSET)
                    .size(PIN_BADGE)
                    .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_pin),
                    contentDescription = "Active camera",
                    tint = Color.Black,
                    modifier = Modifier.size(PIN_ICON),
                )
            }
        }
    }
}

// ── Layout constants ──────────────────────────────────────────────────────────

/** The rail that stays on screen when the drawer is closed. */
val RAIL_W = 32.dp

/** The tile column revealed when the drawer opens. */
val TILES_W = 192.dp

/** Total width when expanded; the host insets its controls by this much. */
val DRAWER_EXPANDED_W = RAIL_W + TILES_W

private val TILE_GAP = 0.dp
private val LABEL_BOTTOM_PADDING = 26.dp
private val SELECTED_STROKE = 3.dp
private val PIN_INSET = 8.dp
private val PIN_BADGE = 32.dp
private val PIN_ICON = 19.2.dp
private const val RAIL_ALPHA = 0.85f
