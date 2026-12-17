package com.ybvr.ybvrmobiledemoapp.screens.playbackControls

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ybvr.ybvrmobiledemoapp.screens.formatTime

/**
 * The mobile playback-control bar.
 *
 * A single fully-rounded row, 64dp tall, holding three groups: transport on the left, the timeline
 * in the middle, and volume / captions / language on the right.
 *
 * ```
 * ┌──────────────────────────────────────────────────────────────────┐
 * │ ⟲10  ▶  ⟳10    02:15 ━━━━━●───────── 04:24    🔊   CC   🌐       │
 * └──────────────────────────────────────────────────────────────────┘
 * ```
 *
 * **Width.** The bar has a natural width of 968dp. Many phones are narrower than that in
 * landscape, so it fills the available width up to that cap and the timeline is the element that
 * flexes; the two button groups keep their intrinsic widths.
 */
@Composable
fun PlaybackControlsBarMobile(
    currentTime: String,
    duration: String,
    progress: Float,
    /** Total length in ms, so a scrub in progress can label the position it will land on. */
    durationMs: Long,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isMuted: Boolean,
    onPlayPause: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onCaptions: () -> Unit,
    onLanguage: () -> Unit,
    modifier: Modifier = Modifier,
    captionsEnabled: Boolean = false,
    /** False when the stream offers no subtitle track to choose — the button is dimmed and inert. */
    subtitlesAvailable: Boolean = true,
    /** False when the stream offers no audio track to choose. */
    audioAvailable: Boolean = true,
    /** True while the subtitles menu is open: the CC button shows as selected. */
    captionsMenuOpen: Boolean = false,
    /** True while the audio-language menu is open: the globe button shows as selected. */
    languageMenuOpen: Boolean = false,
    /** True for a live stream: the total-time label becomes the LIVE pill and the timeline turns red. */
    isLive: Boolean = false,
    /** True when a live stream may be seeked within its DVR window. Meaningless unless [isLive]. */
    timeshiftAllowed: Boolean = false,
    /** Whether live playback is at the edge. Drives the pill's colour. */
    atLiveEdge: Boolean = true,
    /**
     * True when a live stream runs continuously rather than being a bounded event. A continuous
     * stream has no start to count from, so the elapsed label is omitted.
     */
    isContinuousLive: Boolean = false,
    /** Invoked when the pill is tapped while behind the live edge. */
    onGoLive: () -> Unit = {},
) {
    // A live stream without timeshift has nowhere to seek to, so the transport is inert and the
    // scrubber is locked. Live *with* timeshift behaves exactly as on-demand does.
    val canSeek = !isLive || timeshiftAllowed

    // Elapsed time needs a reference point and a position worth knowing: always on demand, and on
    // a live event that can be seeked. A continuous stream has no start to count from, and an
    // edge-only one shows no time at all.
    val showElapsed = !isLive || (timeshiftAllowed && !isContinuousLive)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = BAR_WIDTH)
            .height(BAR_HEIGHT)
            .clip(RoundedCornerShape(FULL_RADIUS))
            .background(PbcTokens.BackgroundLvl1)
            .padding(horizontal = BAR_PADDING_H, vertical = BAR_PADDING_V),
        horizontalArrangement = Arrangement.spacedBy(GROUP_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Transport — "Play and 10s".
        Row(
            horizontalArrangement = Arrangement.spacedBy(BUTTON_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ButtonIcon(PbcIcon.Backward10, onClick = onRewind, enabled = canSeek)
            if (isBuffering) {
                Box(Modifier.size(BUTTON_SIZE), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = PbcTokens.PrimaryActive,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(ICON_SIZE),
                    )
                }
            } else {
                // Still shows the state it is in — a live stream that cannot be paused is
                // playing, so the pause glyph is correct, just unavailable.
                ButtonIcon(
                    if (isPlaying) PbcIcon.Pause else PbcIcon.Play,
                    onClick = onPlayPause,
                    enabled = canSeek,
                )
            }
            ButtonIcon(PbcIcon.Forward10, onClick = onForward, enabled = canSeek)
        }

        // Timeline — "Time Slider". Takes all the space the two button groups leave.
        TimeSlider(
            currentTime = currentTime,
            duration = duration,
            // Locked to the end: there is one position on an edge-only live stream, and it is now.
            progress = if (isLive && !timeshiftAllowed) 1f else progress,
            durationMs = durationMs,
            onSeek = onSeek,
            isLive = isLive,
            atLiveEdge = atLiveEdge,
            onGoLive = onGoLive,
            canSeek = canSeek,
            showElapsed = showElapsed,
            modifier = Modifier.weight(1f),
        )

        // "Volume and CC and Languages".
        Row(
            horizontalArrangement = Arrangement.spacedBy(BUTTON_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ButtonIcon(
                if (isMuted) PbcIcon.VolumeOff else PbcIcon.VolumeOn,
                onClick = onToggleMute,
            )
            ButtonIcon(
                if (captionsEnabled) PbcIcon.ClosedCaptionsFilled else PbcIcon.ClosedCaptions,
                onClick = onCaptions,
                enabled = subtitlesAvailable,
                selected = captionsMenuOpen,
            )
            ButtonIcon(
                PbcIcon.Globe,
                onClick = onLanguage,
                enabled = audioAvailable,
                selected = languageMenuOpen,
            )
        }
    }
}

/**
 * The timeline: elapsed label, scrubbable track, duration label.
 *
 * The track is split into the played portion, the thumb, and the remaining portion, weighted by
 * [progress] — so the thumb sits at the playhead without any manual offset maths. Tapping or
 * dragging anywhere on the track seeks; the fraction comes from the pointer's x position over the
 * track's own width.
 */
@Composable
private fun TimeSlider(
    currentTime: String,
    duration: String,
    progress: Float,
    durationMs: Long,
    onSeek: (Float) -> Unit,
    isLive: Boolean,
    atLiveEdge: Boolean,
    onGoLive: () -> Unit,
    canSeek: Boolean,
    showElapsed: Boolean,
    modifier: Modifier = Modifier,
) {
    // Live turns the played track red; the unplayed remainder keeps its neutral colour either way.
    val playedColor = if (isLive) PbcTokens.SemanticLive else PbcTokens.PrimaryActive
    // Position being dragged to, or null when not scrubbing.
    //
    // A drag emits a pointer event per frame. Seeking on each one asks the player to re-buffer
    // dozens of times a second, which is what makes scrubbing feel like wading — and the thumb
    // fights the caller's polled position between seeks. So a drag only moves this local value,
    // and the seek is issued once, on release. A tap still seeks immediately: it is a single
    // destination, not a sweep.
    var scrub by remember { mutableStateOf<Float?>(null) }
    val shown = scrub ?: progress.coerceIn(0f, 1f)
    // The gesture handlers below outlive recompositions (they restart only when canSeek changes),
    // so they must call the latest onSeek. The first one can come from before the duration was
    // known, and it ignores every seek.
    val seek by rememberUpdatedState(onSeek)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(SLIDER_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showElapsed) {
            Text(
                text = scrub?.let { formatTime((it * durationMs).toLong()) } ?: currentTime,
                style = PbcLabelLarge,
                color = PbcTokens.BodyOnBackground,
            )
        }

        // Compose rejects a zero weight, so keep both sides fractionally non-zero. The visual
        // difference at the extremes is under a pixel.
        val played = shown.coerceIn(0.001f, 0.999f)

        Row(
            modifier = Modifier
                .weight(1f)
                .height(THUMB_HEIGHT)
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
            horizontalArrangement = Arrangement.spacedBy(TRACK_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Played portion.
            Box(
                Modifier
                    .weight(played)
                    .height(TRACK_HEIGHT)
                    .clip(RoundedCornerShape(TRACK_RADIUS))
                    .background(playedColor)
            )
            // Thumb.
            Box(
                Modifier
                    .width(THUMB_WIDTH)
                    .height(THUMB_HEIGHT)
                    .clip(RoundedCornerShape(THUMB_RADIUS))
                    .background(playedColor)
            )
            // Remaining portion, with the Material 3 stop indicator at its end.
            Box(
                modifier = Modifier
                    .weight(1f - played)
                    .height(TRACK_HEIGHT)
                    .clip(RoundedCornerShape(TRACK_RADIUS))
                    .background(PbcTokens.BackgroundLvl3),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    Modifier
                        .padding(end = STOP_INSET)
                        .size(STOP_SIZE)
                        .clip(CircleShape)
                        .background(playedColor)
                )
            }
        }

        if (isLive) {
            LivePill(
                atLiveEdge = atLiveEdge,
                onGoLive = onGoLive,
                canGoLive = canSeek,
            )
        } else {
            Text(duration, style = PbcLabelLarge, color = PbcTokens.BodyOnBackground)
        }
    }
}

/**
 * A 40dp circular tap target holding a 24dp glyph.
 *
 * [selected] fills the circle with [PbcTokens.PrimaryActive] and darkens the glyph — the state a
 * button takes while the menu it opens is showing, as in the Quest and XR samples. Disabled dims
 * the glyph to [PbcTokens.StateDisabled] and stops taking taps. The dimming is applied to the
 * content because an icon button has no container fill in its resting state to dim instead.
 */
@Composable
private fun ButtonIcon(
    icon: PbcIcon,
    onClick: () -> Unit,
    enabled: Boolean = true,
    selected: Boolean = false,
) {
    Box(
        modifier = Modifier
            .size(BUTTON_SIZE)
            .clip(CircleShape)
            .background(if (selected) PbcTokens.PrimaryActive else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        PbcIconImage(
            icon = icon,
            tint = when {
                !enabled -> PbcTokens.StateDisabled
                selected -> PbcTokens.TitleOnPrimary
                else -> PbcTokens.TitleOnBackground
            },
        )
    }
}

// ── Layout constants ──────────────────────────────────────────────────────────

private val BAR_WIDTH = 968.dp
// 8dp above and below the 40dp buttons: thinner than the original 64dp, same targets (UX-M6).
private val BAR_HEIGHT = 56.dp
private val BAR_PADDING_H = 16.dp
private val BAR_PADDING_V = 8.dp
private val FULL_RADIUS = 999.dp
private val GROUP_GAP = 32.dp
private val BUTTON_GAP = 20.dp
private val BUTTON_SIZE = 40.dp
private val ICON_SIZE = 24.dp
private val SLIDER_GAP = 16.dp
private val TRACK_GAP = 6.dp
private val TRACK_HEIGHT = 6.dp
private val TRACK_RADIUS = 99.dp
private val THUMB_WIDTH = 4.dp
private val THUMB_HEIGHT = 32.dp
private val THUMB_RADIUS = 30.dp
private val STOP_SIZE = 4.dp
private val STOP_INSET = 2.dp

@Preview(name = "Control bar", showBackground = true, backgroundColor = 0xFF101014, widthDp = 1024)
@Composable
private fun PlaybackControlsBarMobilePreview() {
    Box(Modifier.padding(28.dp)) {
        PlaybackControlsBarMobile(
            currentTime = "02:15",
            duration = "04:24",
            progress = 0.44f,
            durationMs = 264_000L,
            isPlaying = false,
            isBuffering = false,
            isMuted = false,
            onPlayPause = {}, onRewind = {}, onForward = {}, onSeek = {},
            onToggleMute = {}, onCaptions = {}, onLanguage = {},
        )
    }
}

@Preview(name = "Control bar — narrow", showBackground = true, backgroundColor = 0xFF101014, widthDp = 740)
@Composable
private fun PlaybackControlsBarMobileNarrowPreview() {
    Box(Modifier.padding(16.dp)) {
        PlaybackControlsBarMobile(
            currentTime = "1:02:15",
            duration = "2:04:24",
            progress = 0.72f,
            durationMs = 7_464_000L,
            isPlaying = true,
            isBuffering = false,
            isMuted = true,
            onPlayPause = {}, onRewind = {}, onForward = {}, onSeek = {},
            onToggleMute = {}, onCaptions = {}, onLanguage = {},
            captionsEnabled = true,
        )
    }
}

@Preview(name = "Control bar — live, timeshift, behind edge", showBackground = true, backgroundColor = 0xFF101014, widthDp = 1024)
@Composable
private fun PlaybackControlsBarMobileLiveTimeshiftPreview() {
    Box(Modifier.padding(28.dp)) {
        PlaybackControlsBarMobile(
            currentTime = "01:12",
            duration = "",
            progress = 0.55f,
            durationMs = 1_800_000L,
            isPlaying = true,
            isBuffering = false,
            isMuted = false,
            onPlayPause = {}, onRewind = {}, onForward = {}, onSeek = {},
            onToggleMute = {}, onCaptions = {}, onLanguage = {},
            isLive = true,
            timeshiftAllowed = true,
            atLiveEdge = false,
        )
    }
}

@Preview(name = "Control bar — live, timeshift, at edge", showBackground = true, backgroundColor = 0xFF101014, widthDp = 1024)
@Composable
private fun PlaybackControlsBarMobileLiveAtEdgePreview() {
    // Where a DVR stream starts: seekable, so the transport and elapsed label are live, but the
    // indicator is still red because there is nothing to catch up to.
    Box(Modifier.padding(28.dp)) {
        PlaybackControlsBarMobile(
            currentTime = "29:58",
            duration = "",
            progress = 0.99f,
            durationMs = 1_800_000L,
            isPlaying = true,
            isBuffering = false,
            isMuted = false,
            onPlayPause = {}, onRewind = {}, onForward = {}, onSeek = {},
            onToggleMute = {}, onCaptions = {}, onLanguage = {},
            isLive = true,
            timeshiftAllowed = true,
            atLiveEdge = true,
        )
    }
}

@Preview(name = "Control bar — live event, no timeshift", showBackground = true, backgroundColor = 0xFF101014, widthDp = 1024)
@Composable
private fun PlaybackControlsBarMobileLiveEdgeOnlyPreview() {
    // A bounded event that cannot be seeked: the transport and scrubber lock, but the elapsed
    // label still shows, because the event has a start to count from.
    Box(Modifier.padding(28.dp)) {
        PlaybackControlsBarMobile(
            currentTime = "42:07",
            duration = "",
            progress = 1f,
            durationMs = 0L,
            isPlaying = true,
            isBuffering = false,
            isMuted = false,
            onPlayPause = {}, onRewind = {}, onForward = {}, onSeek = {},
            onToggleMute = {}, onCaptions = {}, onLanguage = {},
            isLive = true,
            timeshiftAllowed = false,
            atLiveEdge = true,
        )
    }
}

@Preview(name = "Control bar — continuous live", showBackground = true, backgroundColor = 0xFF101014, widthDp = 1024)
@Composable
private fun PlaybackControlsBarMobileContinuousLivePreview() {
    // A channel that simply runs: no start, so no elapsed label at all.
    Box(Modifier.padding(28.dp)) {
        PlaybackControlsBarMobile(
            currentTime = "",
            duration = "",
            progress = 1f,
            durationMs = 0L,
            isPlaying = true,
            isBuffering = false,
            isMuted = false,
            onPlayPause = {}, onRewind = {}, onForward = {}, onSeek = {},
            onToggleMute = {}, onCaptions = {}, onLanguage = {},
            isLive = true,
            timeshiftAllowed = false,
            atLiveEdge = true,
            isContinuousLive = true,
        )
    }
}

@Preview(name = "Control bar — no tracks", showBackground = true, backgroundColor = 0xFF101014, widthDp = 1024)
@Composable
private fun PlaybackControlsBarMobileNoTracksPreview() {
    Box(Modifier.padding(28.dp)) {
        PlaybackControlsBarMobile(
            currentTime = "00:12",
            duration = "03:40",
            progress = 0.06f,
            durationMs = 220_000L,
            isPlaying = true,
            isBuffering = false,
            isMuted = false,
            onPlayPause = {}, onRewind = {}, onForward = {}, onSeek = {},
            onToggleMute = {}, onCaptions = {}, onLanguage = {},
            subtitlesAvailable = false,
            audioAvailable = false,
        )
    }
}
