package com.ybvr.ybvrmobiledemoapp.screens.playbackControls

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ybvr.ybvrmobiledemoapp.ui.theme.Roboto

/**
 * Colour and type tokens for the YBVR playback controls.
 *
 * The same palette serves the mobile and Android XR players, under two naming schemes: semantic
 * names (`color-usage/...`) and the Material 3 roles they correspond to. Both are defined here.
 *
 * **Prefer the semantic names in new code** — they say what the colour is for. The Material
 * aliases remain for components shared with the XR player.
 */
object PbcTokens {

    // ── Semantic names ──────────────────────────────────────────────────────────

    /** `color-usage/customizable/background/lvl-1` — control bar, toggle row, camera map. */
    val BackgroundLvl1 = Color(0xFF1D1B20)

    /** `color-usage/customizable/background/lvl-3` — inactive slider track. */
    val BackgroundLvl3 = Color(0xFF49454F)

    /** `color-usage/customizable/primary/active` — active track, thumb, selected toggle fill. */
    val PrimaryActive = Color(0xFFD0BCFE)

    /** `color-usage/customizable/primary/stroke` — outlines on inactive toggles and the map field. */
    val PrimaryStroke = Color(0xFF6750A4)

    /** `color-usage/text/title-on-background` — titles and labels over a dark surface. */
    val TitleOnBackground = Color(0xFFE6E0E9)

    /** `color-usage/text/title-on-primary` — label inside a filled (active) toggle. */
    val TitleOnPrimary = Color(0xFF381E72)

    /**
     * `color-usage/text/body-on-background` — timeline time labels, camera-map caption.
     *
     * Note this is `#C4C4C4`, not the `#C7C7C9` of [SurfaceContainerHighest]. The two are
     * near-identical but distinct; do not collapse them.
     */
    val BodyOnBackground = Color(0xFFC4C4C4)

    /**
     * `color-usage/states/disabled` — white at 12%, used to dim the content of a control that has
     * nothing to do. Intentionally faint: over [BackgroundLvl1] it reads as a dimmed glyph.
     */
    val StateDisabled = Color(0x1FFFFFFF)

    /** `color-usage/states/pressing` — white at 32%, laid over a control while pressed. */
    val StatePressed = Color(0x52FFFFFF)

    /**
     * `color-usage/semantic/live` — the live indicator, and the timeline on a live stream.
     *
     * The same red as [RecordDot] by value, kept separate because they mean different things: one
     * marks the camera that is on air, this one marks the stream as live.
     */
    val SemanticLive = Color(0xFFFF1405)

    /**
     * `color-usage/semantic/live - off` — the live indicator while playback sits behind the live
     * edge, which is also the cue that tapping it will catch up.
     */
    val SemanticLiveOff = Color(0xFF888888)

    // ── Material 3 role aliases ─────────────────────────────────────────────────

    val OnSurface = Color(0xFFE6E0E9)               // M3/sys/dark/on-surface
    val Primary = Color(0xFFD0BCFE)                 // M3/sys/dark/primary
    val OnPrimary = Color(0xFF381E72)               // M3/sys/dark/on-primary
    val InversePrimary = Color(0xFF6750A4)          // M3/sys/dark/inverse-primary (outlines)
    val SurfaceContainerLow = Color(0xFF1D1B20)     // panel / toggle-bar / map background
    val SurfaceContainerHigh = Color(0xFF2B2930)    // volume popover background
    val SurfaceVariant = Color(0xFF49454F)          // inactive track
    val SurfaceContainerHighest = Color(0xFFC7C7C9) // timeline time labels
    val SecondaryContainer = Color(0xFF4A4458)      // M3/sys/dark/secondary-container
    val PinFrameBackground = Color(0xFF1E1C22)      // customizable/background/2-low
    val RecordDot = Color(0xFFFF1405)               // live/record indicator on the selected pin
    /** Toasts and notices: darker than the library background and its cards, so they stand out. */
    val ToastBackground = Color(0xFF0B0A0D)
}

/**
 * Roboto Medium 14sp / 20 line-height / 0.1 tracking — **Label Large**, and the only text style
 * the mobile control components use (timeline labels, toggle labels, tile names).
 */
val PbcLabelLarge = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.1.sp,
)

/**
 * Roboto Medium 16sp / 20 line-height — the camera-map caption ("IMMERSIVE VIEWS").
 */
val PbcMapCaption = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.sp,
)

/**
 * Title Large — Roboto SemiBold 18sp / 24 line-height. The video title in the player's top bar,
 * stepped down from 26sp so the header sits small in the corner (UX-M5).
 *
 * **Weight caveat:** `res/font` bundles Roboto Regular, Medium and Bold only — there is no
 * SemiBold (600) face, so Compose's font matching resolves 600 to Bold (700) and this renders
 * slightly heavier than specified. Adding a `robotosemibold.ttf` to `res/font` and to the [Roboto]
 * family is the fix; the same applies to [PbcTitleMedium].
 */
val PbcTitleLarge = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.SemiBold,
    fontSize = 18.sp,
    lineHeight = 24.sp,
    letterSpacing = 0.sp,
)

/**
 * Title Medium — Roboto SemiBold 14sp / 20 line-height. The active camera name under the video
 * title, stepped down from 22sp with it (UX-M5). Same SemiBold caveat as [PbcTitleLarge].
 */
val PbcTitleMedium = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.15.sp,
)
