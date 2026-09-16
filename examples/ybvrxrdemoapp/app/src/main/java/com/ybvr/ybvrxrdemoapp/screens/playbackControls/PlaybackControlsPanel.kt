package com.ybvr.ybvrxrdemoapp.screens.playbackControls

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ybvr.ybvrxrdemoapp.ui.theme.Roboto
import kotlinx.coroutines.delay
import kotlin.math.abs

/** How long the volume popover stays open after the last interaction before auto-dismissing. */
private const val VOLUME_IDLE_MS = 3000L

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
    selectedLanguage: String? = null,
    onSelectLanguage: (String) -> Unit = {},
    /** Called with a target fraction in [0,1] when the user taps or drags the timeline. */
    onSeek: (Float) -> Unit = {},
) {
    // Language menu visibility (opened by the language button).
    var languageVisible by remember { mutableStateOf(false) }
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
    Box(modifier = modifier.width(640.dp).height(194.dp)) {
        // Rounded surface background.
        Box(
            Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(40.dp))
                .background(PbcTokens.SurfaceContainerLow)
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
            Text(currentTime, style = PbcLabelLarge, color = PbcTokens.SurfaceContainerHighest)
            TimelineTrack(
                progress = progress,
                onSeek = onSeek,
                modifier = Modifier.weight(1f),
            )
            Text(duration, style = PbcLabelLarge, color = PbcTokens.SurfaceContainerHighest)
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
                TransportButton(Icons.Filled.Replay10, "Rewind 10 seconds", onClick = onRewind)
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
                    TransportButton(
                        if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (isPlaying) "Pause" else "Play",
                        onClick = onPlayPause,
                    )
                }
                TransportButton(Icons.Filled.Forward10, "Forward 10 seconds", onClick = onForward)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TransportButton(Icons.Filled.ClosedCaption, "Captions", size = 40.dp, onClick = onCaptions)
                TransportButton(
                    Icons.Filled.Language, "Language", size = 40.dp,
                    onClick = { onLanguage(); languageVisible = !languageVisible },
                )
            }
        }

        // Language menu (121:8667) — to the right of the control window, top-aligned with the
        // panel, as in the design (menu left edge just past the panel's right edge). The Box is
        // un-clipped, so the overhang isn't cut off. Menu width 200dp + a 6dp gap → x offset 206dp.
        if (languageVisible && languages.isNotEmpty()) {
            LanguageMenu(
                languages = languages,
                selected = selectedLanguage,
                onSelect = { tag -> onSelectLanguage(tag); languageVisible = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 206.dp, y = 0.dp),
            )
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
 * [onSeek] receives a fraction in [0, 1].
 */
@Composable
private fun TimelineTrack(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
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
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    pending = f
                    onSeek(f)
                }
            }
            .pointerInput(Unit) {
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
                    .background(PbcTokens.Primary)
            )
            Box(
                Modifier
                    .width(4.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(PbcTokens.Primary)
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
@Composable
private fun TransportButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 48.dp,
    onClick: () -> Unit = {},
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(100.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = PbcTokens.OnSurface,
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
