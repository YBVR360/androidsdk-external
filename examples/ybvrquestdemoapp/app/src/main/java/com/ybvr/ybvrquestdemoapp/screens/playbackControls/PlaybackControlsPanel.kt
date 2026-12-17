package com.ybvr.ybvrquestdemoapp.screens.playbackControls

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ybvr.ybvrquestdemoapp.screens.formatTime

/**
 * The Meta Quest playback-control panel (Figma `PlayBackControls`, Meta Quest section).
 *
 * A 656dp rounded panel in two tiers — the title and timeline above, the buttons below:
 *
 * ```
 * ┌────────────────────────────────────────────────────────┐
 * │  Title - Camera                                        │
 * │  02:15 ━━━━━━━━━──────────────────────────────── 04:24 │
 * │  ←  🔊            ⟲10   ▶   ⟳10              CC   🌐   │
 * └────────────────────────────────────────────────────────┘
 *    └ volume popover (while the volume button is selected)
 * ```
 *
 * The volume button opens a slider popover tucked under the panel, rather than toggling mute as
 * on mobile — the design pairs the selected volume button with that slider. Dragging it to zero
 * mutes, and the glyph follows.
 *
 * Only presentation lives here. Everything it shows and every action it takes comes from the
 * caller, the immersive controls panel.
 *
 * @param cameraName the active camera, appended to the title ("Title - 360") as in the design.
 * @param captionsMenuOpen / languageMenuOpen whether the menu that button opens is showing —
 *   the button renders selected while it is.
 */
@Composable
fun PlaybackControlsPanel(
    title: String,
    cameraName: String?,
    currentTime: String,
    duration: String,
    progress: Float,
    /** Total length in ms, so a scrub in progress can label the position it will land on. */
    durationMs: Long,
    isPlaying: Boolean,
    isBuffering: Boolean,
    /** Current level in [0,1]. Zero reads as muted. */
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onSeek: (Float) -> Unit,
    onCaptions: () -> Unit,
    onLanguage: () -> Unit,
    /** The volume button: opens or closes the volume popover, whose state the caller keeps. */
    onVolume: () -> Unit,
    modifier: Modifier = Modifier,
    captionsEnabled: Boolean = false,
    /** Whether the volume popover is showing; the volume button renders selected while it is. */
    volumeOpen: Boolean = false,
    captionsMenuOpen: Boolean = false,
    languageMenuOpen: Boolean = false,
    /** False when the stream offers no subtitle track to choose — the button is dimmed and inert. */
    subtitlesAvailable: Boolean = true,
    /** False when the stream offers no audio track to choose. */
    audioAvailable: Boolean = true,
    /** True for a live stream: the total-time label becomes the LIVE pill and the timeline turns red. */
    isLive: Boolean = false,
    /** True when a live stream may be seeked within its DVR window. Meaningless unless [isLive]. */
    timeshiftAllowed: Boolean = false,
    /** Whether live playback is at the edge. Drives the pill's colour and the forward button. */
    atLiveEdge: Boolean = true,
    /** True when a live stream has no start to count from, so the elapsed label is omitted. */
    isContinuousLive: Boolean = false,
    /** Invoked when the pill is tapped while behind the live edge. */
    onGoLive: () -> Unit = {},
    /**
     * The volume popover's bounds in the root, or null once it closes. It hangs outside the
     * panel's own bounds, so a caller tracking where the panel draws needs these too.
     */
    onVolumePopoverPlaced: (Rect?) -> Unit = {},
) {
    // A live stream without timeshift has nowhere to seek to, so the transport is inert and the
    // scrubber is locked. Live *with* timeshift behaves as on-demand does — except that at the
    // edge there is nothing ahead to skip to, which is why forward alone disables there.
    val canSeek = !isLive || timeshiftAllowed
    val canForward = canSeek && !(isLive && atLiveEdge)
    // Elapsed time needs a reference point and a position worth knowing: not on a continuous
    // stream, and not on an edge-only one, which shows no time at all.
    val showElapsed = !isLive || (timeshiftAllowed && !isContinuousLive)

    LaunchedEffect(volumeOpen) { if (!volumeOpen) onVolumePopoverPlaced(null) }

    Box(modifier = modifier.width(PANEL_WIDTH)) {
        Column {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PANEL_RADIUS))
                    .background(PbcTokens.BackgroundLvl1)
                    .padding(horizontal = PANEL_PADDING_H, vertical = PANEL_PADDING_V),
                verticalArrangement = Arrangement.spacedBy(TIER_GAP),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Upper tier: title and timeline.
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = UPPER_INSET),
                    verticalArrangement = Arrangement.spacedBy(TIER_GAP),
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(TITLE_HEIGHT),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = if (cameraName != null) "$title - $cameraName" else title,
                            style = PbcLabelLarge,
                            color = PbcTokens.TitleOnBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TimeSlider(
                        currentTime = currentTime,
                        duration = duration,
                        // Locked to the end: an edge-only live stream has one position, and it is now.
                        progress = if (isLive && !timeshiftAllowed) 1f else progress,
                        durationMs = durationMs,
                        onSeek = onSeek,
                        isLive = isLive,
                        timeshiftAllowed = timeshiftAllowed,
                        atLiveEdge = atLiveEdge,
                        onGoLive = onGoLive,
                        canSeek = canSeek,
                        showElapsed = showElapsed,
                    )
                }

                // Lower tier: "Back and Volume", "Play and 10s", "CC and Languages".
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(SIDE_BUTTON_GAP)) {
                        PbcButtonIcon(PbcIcon.Back, onClick = onBack)
                        PbcButtonIcon(
                            if (volume <= 0f) PbcIcon.VolumeOff else PbcIcon.VolumeOn,
                            onClick = onVolume,
                            selected = volumeOpen,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(TRANSPORT_GAP),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PbcButtonIcon(PbcIcon.Backward10, onClick = onRewind, enabled = canSeek)
                        if (isBuffering) {
                            Box(Modifier.size(BUTTON_SIZE), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(
                                    color = PbcTokens.PrimaryActive,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(ICON_SIZE),
                                )
                            }
                        } else {
                            // Still shows the state it is in — a live stream that cannot be paused
                            // is playing, so the pause glyph is correct, just unavailable.
                            PbcButtonIcon(
                                if (isPlaying) PbcIcon.Pause else PbcIcon.Play,
                                onClick = onPlayPause,
                                enabled = canSeek,
                            )
                        }
                        PbcButtonIcon(PbcIcon.Forward10, onClick = onForward, enabled = canForward)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(SIDE_BUTTON_GAP)) {
                        PbcButtonIcon(
                            if (captionsEnabled) PbcIcon.ClosedCaptionsFilled else PbcIcon.ClosedCaptions,
                            onClick = onCaptions,
                            enabled = subtitlesAvailable,
                            selected = captionsMenuOpen,
                        )
                        PbcButtonIcon(
                            PbcIcon.Globe,
                            onClick = onLanguage,
                            enabled = audioAvailable,
                            selected = languageMenuOpen,
                        )
                    }
                }
            }
        }

        if (volumeOpen) {
            // Declared after the panel so it draws over the panel's lower edge, as designed. It
            // hangs below the panel by an offset, which takes no layout space: making room for it
            // would grow the panel and shift a stack anchored by its bottom or centre.
            VolumePopover(
                volume = volume,
                onVolumeChange = onVolumeChange,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(y = VOLUME_POPOVER_OVERHANG)
                    .padding(start = POPOVER_INSET)
                    .onGloballyPositioned { onVolumePopoverPlaced(it.boundsInRoot()) },
            )
        }
    }
}

/**
 * The timeline: elapsed label, scrubbable track, and the duration label or LIVE pill.
 *
 * On demand the track is a neutral bar with the played part in [PbcTokens.TrackPlayed] and no
 * visible thumb at rest; a [SliderHead] dot shows while the ray is on it or holding it. Live, it turns red; with timeshift a 4×32 red thumb marks the playhead, and
 * without it the bar is solid to the edge, because there is only one position to be at.
 *
 * Scrubbing is the mobile behaviour: a tap seeks at once, a drag only moves a local position and
 * seeks once on release, so the player is not asked to re-buffer every frame of the sweep.
 */
@Composable
private fun TimeSlider(
    currentTime: String,
    duration: String,
    progress: Float,
    durationMs: Long,
    onSeek: (Float) -> Unit,
    isLive: Boolean,
    timeshiftAllowed: Boolean,
    atLiveEdge: Boolean,
    onGoLive: () -> Unit,
    canSeek: Boolean,
    showElapsed: Boolean,
) {
    var scrub by remember { mutableStateOf<Float?>(null) }
    val shown = scrub ?: progress.coerceIn(0f, 1f)
    val pointer = remember { PointerStates() }
    // The gesture handlers below outlive recompositions (they restart only when canSeek changes),
    // so they must call the latest onSeek. The first one can come from before the duration was
    // known, and it ignores every seek.
    val seek by rememberUpdatedState(onSeek)

    Row(
        modifier = Modifier.fillMaxWidth().height(SLIDER_HEIGHT),
        horizontalArrangement = Arrangement.spacedBy(if (isLive) LIVE_SLIDER_GAP else SLIDER_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showElapsed) {
            Text(
                text = scrub?.let { formatTime((it * durationMs).toLong()) } ?: currentTime,
                style = PbcLabelLarge,
                color = PbcTokens.BodyOnBackground,
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(SLIDER_HEIGHT)
                .trackPointer(pointer)
                .pointerInput(canSeek) {
                    if (!canSeek) return@pointerInput
                    detectTapGestures { offset ->
                        seek((offset.x / size.width).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(canSeek) {
                    if (!canSeek) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            scrub = (offset.x / size.width).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            scrub?.let(seek)
                            scrub = null
                        },
                        onDragCancel = { scrub = null },
                    ) { change, _ ->
                        scrub = (change.position.x / size.width).coerceIn(0f, 1f)
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            if (!isLive) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(TRACK_HEIGHT)
                        .clip(RoundedCornerShape(TRACK_RADIUS))
                        .background(PbcTokens.BackgroundLvl2),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(shown)
                            .height(TRACK_HEIGHT)
                            .clip(RoundedCornerShape(TRACK_RADIUS))
                            .background(PbcTokens.TrackPlayed)
                    )
                    if (canSeek) {
                        SliderHead(
                            fraction = shown,
                            pointer = pointer,
                            hoverColor = PbcTokens.BackgroundLvl3,
                            pressedColor = PbcTokens.BackgroundLvl2,
                        )
                    }
                }
            } else if (!timeshiftAllowed) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(TRACK_HEIGHT)
                        .clip(RoundedCornerShape(TRACK_RADIUS))
                        .background(PbcTokens.SemanticLive)
                )
            } else {
                // Compose rejects a zero weight, so keep both sides fractionally non-zero.
                val played = shown.coerceIn(0.001f, 0.999f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TRACK_GAP),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .weight(played)
                            .height(TRACK_HEIGHT)
                            .clip(RoundedCornerShape(TRACK_RADIUS))
                            .background(PbcTokens.SemanticLive)
                    )
                    Box(
                        Modifier
                            .width(THUMB_WIDTH)
                            .height(SLIDER_HEIGHT)
                            .clip(RoundedCornerShape(THUMB_RADIUS))
                            .background(PbcTokens.SemanticLive)
                    )
                    Box(
                        Modifier
                            .weight(1f - played)
                            .height(TRACK_HEIGHT)
                            .clip(RoundedCornerShape(TRACK_RADIUS))
                            .background(PbcTokens.BackgroundLvl2)
                    )
                }
            }
        }

        if (isLive) {
            LivePill(atLiveEdge = atLiveEdge, onGoLive = onGoLive, canGoLive = canSeek)
        } else {
            Text(duration, style = PbcLabelLarge, color = PbcTokens.BodyOnBackground)
        }
    }
}

/**
 * The volume popover (Figma `Slider`): a Lvl 2 pill holding a 187dp slider. A tap or drag sets the
 * level straight away — unlike a seek, a volume change is free to apply every frame.
 */
@Composable
private fun VolumePopover(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pointer = remember { PointerStates() }
    // As in the timeline: the gesture handlers outlive recompositions, so call the latest callback.
    val setVolume by rememberUpdatedState(onVolumeChange)
    Box(
        modifier = modifier
            .height(POPOVER_HEIGHT)
            .clip(RoundedCornerShape(POPOVER_RADIUS))
            .background(PbcTokens.BackgroundLvl2)
            .padding(horizontal = POPOVER_PADDING_H, vertical = POPOVER_PADDING_V),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(VOLUME_TRACK_WIDTH)
                .height(SLIDER_HEIGHT)
                .trackPointer(pointer)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        setVolume((offset.x / size.width).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        setVolume((change.position.x / size.width).coerceIn(0f, 1f))
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(TRACK_HEIGHT)
                    .clip(RoundedCornerShape(TRACK_RADIUS))
                    .background(PbcTokens.BackgroundLvl3)
            )
            Box(
                Modifier
                    .fillMaxWidth(volume.coerceIn(0f, 1f))
                    .height(TRACK_HEIGHT)
                    .clip(RoundedCornerShape(TRACK_RADIUS))
                    .background(PbcTokens.PrimaryActive)
            )
            SliderHead(
                fraction = volume.coerceIn(0f, 1f),
                pointer = pointer,
                hoverColor = PbcTokens.BackgroundLvl3,
                pressedColor = PbcTokens.BackgroundLvl1,
            )
        }
    }
}

/**
 * The design's slider head: a 4dp dot on the end of a track's filled part, shown only while the
 * pointer is over the slider or holding it (UX-Q1). The resting slider has none. The colours differ
 * per slider, so the caller passes them. Never closer to the start than a dot's width, so it stays
 * visible on an empty track.
 */
@Composable
private fun SliderHead(
    fraction: Float,
    pointer: PointerStates,
    hoverColor: Color,
    pressedColor: Color,
) {
    val color = when {
        pointer.pressed -> pressedColor
        pointer.hovered -> hoverColor
        else -> return
    }
    Box(
        modifier = Modifier
            .widthIn(min = TRACK_HEIGHT)
            .fillMaxWidth(fraction)
            .height(TRACK_HEIGHT),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Box(
            Modifier
                .padding(end = HEAD_INSET)
                .size(HEAD_SIZE)
                .clip(CircleShape)
                .background(color)
        )
    }
}

// ── Layout constants (Figma PlayBackControls, Meta Quest) ─────────────────────

/** Natural width of the panel; also what callers lay neighbouring menus out against. */
val PANEL_WIDTH = 656.dp
private val PANEL_RADIUS = 24.dp
private val PANEL_PADDING_H = 40.dp
private val PANEL_PADDING_V = 24.dp
private val UPPER_INSET = 8.dp
private val TIER_GAP = 24.dp
private val TITLE_HEIGHT = 40.dp
private val SIDE_BUTTON_GAP = 20.dp
private val TRANSPORT_GAP = 24.dp
private val BUTTON_SIZE = 40.dp
private val ICON_SIZE = 24.dp
private val SLIDER_HEIGHT = 32.dp
private val SLIDER_GAP = 16.dp
private val LIVE_SLIDER_GAP = 12.dp
private val TRACK_HEIGHT = 6.dp
private val TRACK_RADIUS = 99.dp
private val TRACK_GAP = 6.dp
private val THUMB_WIDTH = 4.dp
private val THUMB_RADIUS = 30.dp
// Slider head: a 4dp dot centred in a 6dp square at the end of the filled track.
private val HEAD_SIZE = 4.dp
private val HEAD_INSET = 1.dp
private val POPOVER_HEIGHT = 52.dp
/** How much of the popover sits under the panel's lower edge. */
private val POPOVER_TUCK = 16.dp
/**
 * How far the volume popover hangs below the panel. It takes no layout space, so a host that puts
 * the panel near an edge must leave at least this much room beyond it.
 */
val VOLUME_POPOVER_OVERHANG = POPOVER_HEIGHT - POPOVER_TUCK
private val POPOVER_INSET = 16.dp
private val POPOVER_RADIUS = 40.dp
private val POPOVER_PADDING_H = 16.dp
private val POPOVER_PADDING_V = 10.dp
private val VOLUME_TRACK_WIDTH = 187.dp

// ── Previews ──────────────────────────────────────────────────────────────────

@Composable
private fun PreviewPanel(
    isLive: Boolean = false,
    timeshiftAllowed: Boolean = false,
    atLiveEdge: Boolean = true,
    isContinuousLive: Boolean = false,
    languageMenuOpen: Boolean = false,
) {
    Box(Modifier.background(PbcTokens.BackgroundLvl2).padding(24.dp)) {
        PlaybackControlsPanel(
            title = "Immersive Video Title",
            cameraName = "360",
            currentTime = if (isLive) "12:23" else "02:15",
            duration = "04:24",
            progress = if (isLive) 0.999f else 0.31f,
            durationMs = 264_000L,
            isPlaying = false,
            isBuffering = false,
            volume = 0.2f,
            onVolumeChange = {},
            onBack = {}, onPlayPause = {}, onRewind = {}, onForward = {}, onSeek = {},
            onCaptions = {}, onLanguage = {}, onVolume = {},
            isLive = isLive,
            timeshiftAllowed = timeshiftAllowed,
            atLiveEdge = atLiveEdge,
            isContinuousLive = isContinuousLive,
            languageMenuOpen = languageMenuOpen,
        )
    }
}

@Preview(name = "Panel — on demand", widthDp = 720)
@Composable
private fun PanelOnDemandPreview() = PreviewPanel()

@Preview(name = "Panel — live, timeshift, at edge", widthDp = 720)
@Composable
private fun PanelLiveTimeshiftPreview() = PreviewPanel(isLive = true, timeshiftAllowed = true)

@Preview(name = "Panel — live, no timeshift, continuous", widthDp = 720)
@Composable
private fun PanelLiveEdgeOnlyPreview() = PreviewPanel(isLive = true, isContinuousLive = true)

@Preview(name = "Panel — language menu open", widthDp = 720)
@Composable
private fun PanelMenuOpenPreview() = PreviewPanel(languageMenuOpen = true)
