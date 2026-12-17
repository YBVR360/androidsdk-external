package com.ybvr.ybvrxrdemoapp.screens.playbackControls

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.xr.compose.spatial.SpatialElevationLevel
import androidx.compose.ui.window.PopupProperties
import androidx.xr.compose.spatial.SpatialPopup
import com.ybvr.ybvrxrdemoapp.ui.theme.Roboto
import kotlinx.coroutines.delay
import kotlin.math.abs

/** How long the volume popover stays open after the last interaction before auto-dismissing. */
private const val VOLUME_IDLE_MS = 3000L
/**
 * Which of the mutually exclusive track menus beside the panel is open. Held by the host, which
 * pauses the controls' auto-hide while a menu is open and closes it on a tap outside the controls,
 * on Back, and when the player is out of view.
 */
enum class TrackMenu { None, Audio, Subtitles }

// Room around the language menu inside its popup window so the menu's 6dp shadow isn't clipped.
private const val MENU_SHADOW_PAD = 8

/** The panel's width, the design's native size. The track menus are placed from its right edge. */
private const val PANEL_WIDTH = 640

// A track menu hangs beside the panel: this far to its right, its top this far below the panel's.
// The Quest sample's values (Figma PlayBackControls with Menu, Meta Quest).
private const val MENU_GAP = 8
private const val MENU_TOP_OFFSET = 56

/** Roboto Medium 14sp / 20 line-height / 0.1 tracking — the design's Label Large. */
internal val PbcLabelLarge = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.1.sp,
)

/**
 * Core immersive playback-control panel from the Android XR mockups (Figma node 84:7984 /
 * 122:11979). A rounded surface carrying the video title, a timeline slider, and the transport
 * button row (back / volume · rewind-10 / play-pause / forward-10 · captions / language).
 *
 * Built as a plain Compose panel (640 × 194 dp, the design's native size). It is preview-able
 * today and later drops into a SpatialPanel over the XR player surface.
 *
 * ## Live
 *
 * On a live stream ([isLive]) the duration label becomes the [LivePill] and the played timeline
 * turns red. The rest depends on the stream:
 *
 * - **Without timeshift** there is one position, now: the timeline is locked to its end, seeking
 *   and pausing are disabled, and no time is shown at all — elapsed or total.
 * - **With timeshift** it seeks like on-demand content within its window, except that +10 s is
 *   disabled at the live edge, where there is nothing ahead. A pill behind the edge returns to it.
 * - **Continuous live** ([isContinuousLive]) has no start to count from, so no elapsed time.
 */
@Composable
fun PlaybackControlsPanel(
    modifier: Modifier = Modifier,
    title: String = "Immersive Video Title - 360",
    currentTime: String = "00:03",
    duration: String = "02:23",
    progress: Float = 0.44f,
    isPlaying: Boolean = false,
    isBuffering: Boolean = false,
    showVolumeSlider: Boolean = true,
    volume: Float = 1f,
    onVolumeChange: (Float) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onBack: () -> Unit = {},
    onVolume: () -> Unit = {},
    onRewind: () -> Unit = {},
    onPlayPause: () -> Unit = {},
    onForward: () -> Unit = {},
    onCaptions: () -> Unit = {},
    onLanguage: () -> Unit = {},
    /** Available audio languages as BCP-47 tags; the language button opens a menu of these. */
    languages: List<String> = emptyList(),
    /** False when the stream offers no audio track to choose — the language button is dimmed and inert. */
    audioAvailable: Boolean = true,
    selectedLanguage: String? = null,
    onSelectLanguage: (String) -> Unit = {},
    /** Subtitle tracks as BCP-47 tags. One track makes the CC button an on/off switch; more open a menu. */
    subtitleLanguages: List<String> = emptyList(),
    /** False when the stream offers no subtitle track to choose — the CC button is dimmed and inert. */
    subtitlesAvailable: Boolean = true,
    /** The active subtitle track, or null when subtitles are off — they are opt-in. */
    selectedSubtitle: String? = null,
    /** Selects a subtitle track, or turns subtitles off when passed null. */
    onSelectSubtitle: (String?) -> Unit = {},
    /** Called with a target fraction in [0,1] when the user taps or drags the timeline. */
    onSeek: (Float) -> Unit = {},
    /** True for a live stream: the duration label becomes the LIVE pill. */
    isLive: Boolean = false,
    /** True when a live stream may be seeked within its DVR window. Meaningless unless [isLive]. */
    timeshiftAllowed: Boolean = false,
    /** Whether live playback is at the live edge. Meaningless unless [isLive]. */
    atLiveEdge: Boolean = true,
    /** True when a live stream runs continuously rather than being a bounded event. */
    isContinuousLive: Boolean = false,
    /** Returns live playback to the edge, from the LIVE pill. */
    onGoLive: () -> Unit = {},
    /**
     * Refreshes the controls' idle timer. Called on any pointer event over the track menus, which
     * open in a popup window of their own, out of reach of the host's [keepControlsAlive].
     */
    onInteract: () -> Unit = {},
    /** The open track menu. Selecting a track leaves it open, so several can be tried in a row. */
    openMenu: TrackMenu = TrackMenu.None,
    /** Opens, swaps or closes the track menu. */
    onOpenMenuChange: (TrackMenu) -> Unit = {},
) {
    // A live stream without timeshift has nowhere to seek to; with timeshift it behaves as on
    // demand, except that there is nothing ahead of the live edge.
    val canSeek = !isLive || timeshiftAllowed
    val canForward = canSeek && !(isLive && atLiveEdge)
    // Elapsed time needs a reference point and a position worth knowing: not on a continuous
    // stream, and not on an edge-only one, which shows no time at all.
    val showElapsed = !isLive || (timeshiftAllowed && !isContinuousLive)
    // Volume popover visibility + an interaction counter that resets the idle auto-dismiss timer.
    var volumeVisible by remember { mutableStateOf(showVolumeSlider) }
    var volumeInteraction by remember { mutableStateOf(0) }
    // Auto-dismiss the slider after VOLUME_IDLE_MS with no interaction.
    LaunchedEffect(volumeVisible, volumeInteraction) {
        if (volumeVisible) {
            delay(VOLUME_IDLE_MS)
            volumeVisible = false
        }
    }
    // Box is not clipped, so the volume popover can overhang the panel edge as designed.
    Box(modifier = modifier.width(PANEL_WIDTH.dp).height(194.dp)) {
        // Rounded surface background. Absorbs taps, so one in a gap between the buttons does not
        // fall through to the host's tap-to-toggle and hide the controls.
        Box(
            Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(40.dp))
                .background(PbcTokens.SurfaceContainerLow)
                .absorbTaps()
        )

        // Title (Frame 35259, y = 34).
        Text(
            text = title,
            style = PbcLabelLarge,
            color = PbcTokens.OnSurface,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = 34.dp)
        )

        // Timeline (Slider-Timeline, y = 81, inset 40 on each side).
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = 81.dp)
                .fillMaxWidth()
                .padding(horizontal = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showElapsed) {
                Text(currentTime, style = PbcLabelLarge, color = PbcTokens.SurfaceContainerHighest)
            }
            TimelineTrack(
                // Locked to the end: there is one position on an edge-only live stream, and it is now.
                progress = if (isLive && !timeshiftAllowed) 1f else progress,
                onSeek = onSeek,
                enabled = canSeek,
                playedColor = if (isLive) PbcTokens.SemanticLive else PbcTokens.Primary,
                modifier = Modifier.weight(1f),
            )
            if (isLive) {
                LivePill(atLiveEdge = atLiveEdge, onGoLive = onGoLive, canGoLive = canSeek)
            } else {
                Text(duration, style = PbcLabelLarge, color = PbcTokens.SurfaceContainerHighest)
            }
        }

        // Transport row (Frame 35263, y = 127, width 576).
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = 127.dp)
                .width(576.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TransportButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = onBack)
                TransportButton(
                    if (volume <= 0f) Icons.AutoMirrored.Filled.VolumeOff
                    else Icons.AutoMirrored.Filled.VolumeUp,
                    if (volume <= 0f) "Unmute" else "Mute",
                    active = volumeVisible,
                    // Tap-to-reveal: the first tap (slider hidden) pops the slider up; while it's
                    // showing, a tap toggles mute. The idle timer hides it again after inactivity.
                    onClick = {
                        onVolume()
                        if (!volumeVisible) volumeVisible = true else onToggleMute()
                        volumeInteraction++
                    },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                TransportButton(
                    Icons.Filled.Replay10, "Rewind 10 seconds", enabled = canSeek, onClick = onRewind,
                )
                if (isBuffering) {
                    // Post-seek/rebuffer: show a spinner in place of play/pause so the brief
                    // network fetch reads as loading rather than a freeze.
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = PbcTokens.OnSurface,
                            strokeWidth = 2.dp,
                        )
                    }
                } else {
                    // Still shows the state it is in — a live stream that cannot be paused is
                    // playing, so the pause glyph is correct, just unavailable.
                    TransportButton(
                        if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (isPlaying) "Pause" else "Play",
                        enabled = canSeek,
                        onClick = onPlayPause,
                    )
                }
                TransportButton(
                    Icons.Filled.Forward10, "Forward 10 seconds", enabled = canForward, onClick = onForward,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                // Filled while a subtitle track is on, outlined while off.
                TransportButton(
                    if (selectedSubtitle != null) Icons.Filled.ClosedCaption else Icons.Outlined.ClosedCaption,
                    "Captions", size = 40.dp,
                    enabled = subtitlesAvailable,
                    active = openMenu == TrackMenu.Subtitles,
                    onClick = {
                        onCaptions()
                        // A single track needs no menu: the button is the on/off switch. The
                        // button is inert when nothing is available, so no empty-list case here.
                        if (subtitleLanguages.size == 1) {
                            onSelectSubtitle(if (selectedSubtitle != null) null else subtitleLanguages.first())
                        } else {
                            // Audio and subtitles share the slot beside the panel, so opening one
                            // closes the other.
                            onOpenMenuChange(
                                if (openMenu == TrackMenu.Subtitles) TrackMenu.None else TrackMenu.Subtitles
                            )
                        }
                    },
                )
                TransportButton(
                    Icons.Filled.Language, "Language", size = 40.dp,
                    enabled = audioAvailable,
                    active = openMenu == TrackMenu.Audio,
                    onClick = {
                        onLanguage()
                        onOpenMenuChange(if (openMenu == TrackMenu.Audio) TrackMenu.None else TrackMenu.Audio)
                    },
                )
            }
        }

        // Language menu (121:8667) — beside the control window, MENU_GAP to the right of its edge
        // and MENU_TOP_OFFSET below its top, the same distance as on Quest. Anchored at the panel's
        // top-start and offset by the panel's width, so the gap does not depend on the menu's own
        // width. Hosted in a SpatialPopup elevated to Level1 (16dp) so on XR it renders in front of
        // the control-room miniscreens (which sit 4dp forward of the controls overlay); off-XR it
        // falls back to a regular Popup. The popup window is padded by MENU_SHADOW_PAD so the
        // menu's shadow isn't clipped, and the offset backs that padding out so the menu itself
        // lands where intended.
        val menuVisible = when (openMenu) {
            TrackMenu.Audio -> languages.isNotEmpty()
            TrackMenu.Subtitles -> subtitleLanguages.isNotEmpty()
            TrackMenu.None -> false
        }
        if (menuVisible) {
            val density = LocalDensity.current
            val menuOffset = with(density) {
                IntOffset(
                    (PANEL_WIDTH + MENU_GAP - MENU_SHADOW_PAD).dp.roundToPx(),
                    (MENU_TOP_OFFSET - MENU_SHADOW_PAD).dp.roundToPx(),
                )
            }
            SpatialPopup(
                alignment = Alignment.TopStart,
                offset = menuOffset,
                // Back closes the menu. A tap outside it is the host's to handle (see
                // closeMenuOnPress): left to the popup, one on the menu's own button closed the
                // menu and the button then opened it again, and one on the video also hid the
                // controls.
                onDismissRequest = { onOpenMenuChange(TrackMenu.None) },
                elevation = SpatialElevationLevel.Level1,
                properties = PopupProperties(dismissOnClickOutside = false),
            ) {
                if (openMenu == TrackMenu.Subtitles) {
                    LanguageMenu(
                        languages = subtitleLanguages,
                        selected = selectedSubtitle,
                        onSelect = { tag -> onSelectSubtitle(tag) },
                        modifier = Modifier.keepControlsAlive(onInteract).padding(MENU_SHADOW_PAD.dp),
                        title = "Subtitles",
                        offLabel = "Off",
                        onSelectOff = { onSelectSubtitle(null) },
                    )
                } else {
                    LanguageMenu(
                        languages = languages,
                        selected = selectedLanguage,
                        onSelect = { tag -> onSelectLanguage(tag) },
                        modifier = Modifier.keepControlsAlive(onInteract).padding(MENU_SHADOW_PAD.dp),
                    )
                }
            }
        }

        // Volume popover (116:7460) — overhangs the bottom-left, just under the control window,
        // as in the design. The host stages reserve room below the panel so it isn't clipped.
        if (volumeVisible) {
            VolumePopover(
                volume = volume,
                // Each change keeps the popover open (resets the idle timer).
                onVolumeChange = { v -> onVolumeChange(v); volumeInteraction++ },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = 12.dp, y = 60.dp)
            )
        }
    }
}

/**
 * Interactive timeline: tap anywhere to seek there, or drag the handle to scrub. While dragging,
 * only the handle moves (local scrub state) — a single [onSeek] is issued on release. Seeking a
 * network stream rebuffers, so firing a seek on every drag delta backs the player up with seeks
 * and stalls playback for a long time on release; committing once keeps resume snappy.
 * [onSeek] receives a fraction in [0, 1]. When not [enabled] the track ignores touches.
 */
@Composable
private fun TimelineTrack(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    playedColor: Color = PbcTokens.Primary,
) {
    // scrub: live finger position during a drag. pending: committed seek target held after
    // release until the polled progress catches up, so the handle doesn't snap back to the
    // stale position while the seek buffers.
    var scrub by remember { mutableStateOf<Float?>(null) }
    var pending by remember { mutableStateOf<Float?>(null) }
    val shown = (scrub ?: pending ?: progress).coerceIn(0f, 1f)

    // Release the pin once real playback reaches the target (or a safety timeout elapses).
    LaunchedEffect(pending, progress) {
        val p = pending ?: return@LaunchedEffect
        if (abs(progress - p) < 0.02f) pending = null
    }
    LaunchedEffect(pending) {
        if (pending != null) {
            delay(6000)
            pending = null
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .height(32.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    pending = f
                    onSeek(f)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        scrub = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    },
                    // Move the handle only; do NOT seek per-delta (that thrashes the buffer).
                    onHorizontalDrag = { change, _ ->
                        scrub = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    },
                    // Commit a single seek to the final scrub position and pin the handle there.
                    onDragEnd = {
                        val target = scrub
                        scrub = null
                        if (target != null) {
                            pending = target
                            onSeek(target)
                        }
                    },
                    onDragCancel = { scrub = null },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .weight(shown.coerceIn(0.001f, 0.999f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(playedColor)
            )
            Box(
                Modifier
                    .width(4.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(playedColor)
            )
            Box(
                Modifier
                    .weight((1f - shown).coerceIn(0.001f, 0.999f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(PbcTokens.SurfaceVariant)
            )
        }
    }
}

/** A low-emphasis icon button (M3 standard icon button): 24 dp glyph centered in a tap target. */
// Icon-button state-layer opacities over OnSurface (STREAM-13929). Above the M3 8%/10% defaults,
// which are too faint on the headset.
internal const val HOVER_ALPHA = 0.16f
internal const val PRESSED_ALPHA = 0.24f

@Composable
private fun TransportButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 48.dp,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit = {},
) {
    // Active (Figma 537:4767): the button's popover/menu is open, shown as a Primary fill with an
    // OnPrimary icon. The hover/press layer is drawn in the content colour on top of it.
    val content = if (active) PbcTokens.OnPrimary else PbcTokens.OnSurface
    // State layer drawn here rather than left to the default ripple: that ripple takes its colour
    // from LocalContentColor, which nothing in this tree sets, so it painted black on the dark
    // panel and hover was all but invisible. OnSurface at these alphas reads clearly on XR.
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val stateAlpha = when {
        !enabled -> 0f
        pressed -> PRESSED_ALPHA
        hovered -> HOVER_ALPHA
        else -> 0f
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(100.dp))
            .background(if (active) PbcTokens.Primary else Color.Transparent)
            .background(content.copy(alpha = stateAlpha))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            // M3 disabled content: 38% of the content colour.
            tint = if (enabled) content else content.copy(alpha = 0.38f),
            modifier = Modifier.size(24.dp),
        )
    }
}

/**
 * The volume popover (116:7460): a rounded card holding an interactive horizontal slider.
 * [volume] is a fraction in [0, 1]; [onVolumeChange] fires live as the user taps or drags
 * (volume changes have no buffering cost, so continuous updates are fine).
 */
@Composable
private fun VolumePopover(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .width(212.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(40.dp))
            .background(PbcTokens.SurfaceContainerHigh)
            .absorbTaps()
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        VolumeSlider(volume = volume, onVolumeChange = onVolumeChange, modifier = Modifier.width(180.dp))
    }
}

/** Interactive horizontal volume slider: tap or drag to set the level; updates live. */
@Composable
private fun VolumeSlider(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val level = volume.coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier = modifier
            .height(32.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onVolumeChange((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    onVolumeChange((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .weight(level.coerceIn(0.001f, 0.999f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(PbcTokens.Primary)
            )
            Box(
                Modifier
                    .width(4.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(PbcTokens.Primary)
            )
            Box(
                Modifier
                    .weight((1f - level).coerceIn(0.001f, 0.999f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(PbcTokens.SurfaceVariant)
            )
        }
    }
}

/**
 * Keeps the controls from auto-hiding while they are being used: any pointer event over this
 * element — a hover of the ray as much as a press or a drag — refreshes their idle timer.
 *
 * Observes on the [PointerEventPass.Initial] pass without consuming, so the buttons, slider, pins
 * and menu items inside still get the same events. Each spatial panel and popup is a window of its
 * own, so every one that is part of the controls (the controls column, the camera map, the track
 * menus) needs it separately. Ported from the Quest sample.
 */
internal fun Modifier.keepControlsAlive(onInteract: () -> Unit): Modifier =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                onInteract()
            }
        }
    }

/**
 * Closes the open track menu when a press on this element, a part of the controls other than the
 * menu, is released, so a tap on another control closes the menu and does its own job at once.
 *
 * Observes without consuming, so the control still gets the tap. Closes only if the menu is still
 * the one open at the press: a tap on the menu's own button has toggled it shut already, and one on
 * the other menu's button has swapped it, and neither must be undone. Ported from the Quest sample.
 */
internal fun Modifier.closeMenuOnPress(menu: () -> TrackMenu, close: () -> Unit): Modifier =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val press = awaitPointerEvent(PointerEventPass.Initial)
                if (press.type != PointerEventType.Press) continue
                val openAtPress = menu()
                if (openAtPress == TrackMenu.None) continue
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                } while (event.changes.any { it.pressed })
                if (menu() == openAtPress) close()
            }
        }
    }

/**
 * Absorbs taps on this element, so a tap on a part of the controls with no action of its own — a
 * gap between buttons, the panel's margin — does not fall through to the host's tap-to-toggle and
 * hide them. Only a tap outside the controls toggles them.
 *
 * Children with their own handlers see taps first and are unaffected; this only takes the ones
 * nothing inside wanted. No semantics are added: it is not a button.
 */
internal fun Modifier.absorbTaps(): Modifier =
    pointerInput(Unit) { detectTapGestures(onTap = {}) }
