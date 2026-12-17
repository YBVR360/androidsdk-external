package com.ybvr.ybvrquestdemoapp.screens.playbackControls

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ybvr.ybvrquestdemoapp.ui.theme.Inter
import com.ybvr.ybvrquestdemoapp.ui.theme.Montserrat
import com.ybvr.ybvrquestdemoapp.ui.theme.Roboto

/**
 * Colour and type tokens for the YBVR playback controls — **Meta Quest** palette.
 *
 * Same token names as ybvrmobiledemoapp's `PbcTokens`, so the components shared with it resolve
 * unchanged; the values come from the Figma "Meta Quest" section (SDKs – Playback Controls –
 * DevHandover, node 537:10667), which is a neutral grey scale where mobile's is Material purple.
 * Tokens the mobile palette has no use for (Lvl 2, hover/pressed, the map grid) are added below.
 *
 * **Prefer the semantic names in new code** — they say what the colour is for. The Material
 * aliases remain for components shared with the other sample apps.
 */
object PbcTokens {

    // ── Semantic names ──────────────────────────────────────────────────────────

    /** `color-usage/customizable/background/lvl-1` — control panel, toggle bar, menus, camera map. */
    val BackgroundLvl1 = Color(0xFF222222)

    /** `color-usage/customizable/background/lvl-2` — video cards, unplayed track, volume popover. */
    val BackgroundLvl2 = Color(0xFF444444)

    /** `color-usage/customizable/background/lvl-3` — card tags, volume slider track. */
    val BackgroundLvl3 = Color(0xFF666666)

    /** `color-usage/customizable/primary/active` — selected button / toggle / menu row fill. */
    val PrimaryActive = Color(0xFFEEEEEE)

    /** `color-usage/customizable/primary/stroke` — outlines on inactive toggles and the map field. */
    val PrimaryStroke = Color(0xFF666666)

    /** `color-usage/customizable/primary/icons` — the LIVE NOW badge fill. */
    val PrimaryIcons = Color(0xFFF5F5F5)

    /** `color-usage/text/title-on-background` — titles, labels and glyphs over a dark surface. */
    val TitleOnBackground = Color(0xFFE6E0E9)

    /** `color-usage/text/title-on-primary` — label and glyph inside a filled (selected) control. */
    val TitleOnPrimary = Color(0xFF222222)

    /** `color-usage/text/title-on-light` — text on the light LIVE NOW badge. */
    val TitleOnLight = Color(0xFF1D1B20)

    /** `color-usage/text/body-on-background` — timeline time labels, camera-map captions. */
    val BodyOnBackground = Color(0xFFC4C4C4)

    /**
     * `color-usage/states/disabled` — white at 12%, used to dim the content of a control that has
     * nothing to do. Over [BackgroundLvl1] it reads as a dimmed glyph.
     */
    val StateDisabled = Color(0x1FFFFFFF)

    /** `color-usage/states/hover` — white at 12%, laid over a control under the pointer ray. */
    val StateHover = Color(0x1FFFFFFF)

    /** `color-usage/states/pressing` — white at 32%, laid over a control while pressed. */
    val StatePressed = Color(0x52FFFFFF)

    /** `color-usage/semantic/live` — the live indicator, and the timeline on a live stream. */
    val SemanticLive = Color(0xFFFF1405)

    /**
     * `color-usage/semantic/live - off` — the live indicator while playback sits behind the live
     * edge, which is also the cue that tapping it will catch up. Not drawn in the Quest section;
     * kept from the mobile palette so the behind-the-edge state stays distinguishable.
     */
    val SemanticLiveOff = Color(0xFF888888)

    /** Played portion of the on-demand timeline. A literal in the design, not a variable. */
    val TrackPlayed = Color(0xFFF2F2F2)

    /** Ruled lines on the camera-map field. A literal in the design, not a variable. */
    val MapGrid = Color(0xFF2D2D2D)

    // ── Material 3 role aliases ─────────────────────────────────────────────────

    val OnSurface = TitleOnBackground
    val Primary = PrimaryActive
    val OnPrimary = TitleOnPrimary
    val InversePrimary = PrimaryStroke
    val SurfaceContainerLow = BackgroundLvl1
    val SurfaceContainerHigh = BackgroundLvl2
    val SurfaceVariant = BackgroundLvl3
    val SurfaceContainerHighest = BodyOnBackground
    val SecondaryContainer = PrimaryActive
    val PinFrameBackground = BackgroundLvl1
    val RecordDot = SemanticLive
    /** Toasts and notices: darker than the library background and its cards, so they stand out. */
    val ToastBackground = Color(0xFF0B0A0D)
}

/**
 * Roboto Medium 14sp / 20 line-height / 0.1 tracking — **Label Large** (and **Title Small**, which
 * is the same style): the panel title, timeline labels, toggle labels, the LIVE pill.
 */
val PbcLabelLarge = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.1.sp,
)

/** Roboto Medium 16sp / 20 — the camera-map captions ("IMMERSIVE VIEWS", "MULTIVIEW"). */
val PbcMapCaption = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.1.sp,
)

/** **Body 1** — Inter Medium 14sp / 20. Menu rows. */
val PbcBody1 = TextStyle(
    fontFamily = Inter,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.sp,
)

/** **Body 2 Emphasized** — Inter Bold 12sp / 16. Menu section headers ("Languages"). */
val PbcBody2Emphasized = TextStyle(
    fontFamily = Inter,
    fontWeight = FontWeight.Bold,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.sp,
)

/** **M3 Headline Large** — Roboto Regular 32sp / 40. Video card titles. */
val PbcHeadlineLarge = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Normal,
    fontSize = 32.sp,
    lineHeight = 40.sp,
    letterSpacing = 0.sp,
)

/** **M3 Headline Small emphasized** — Roboto Medium 24sp / 32. Card tags and the LIVE NOW badge. */
val PbcHeadlineSmallEmphasized = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Medium,
    fontSize = 24.sp,
    lineHeight = 32.sp,
    letterSpacing = 0.sp,
)

/** **Montserrat Display Bold** — Montserrat ExtraBold 48sp / 56 / 2 tracking. Library title. */
val PbcDisplay = TextStyle(
    fontFamily = Montserrat,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 48.sp,
    lineHeight = 56.sp,
    letterSpacing = 2.sp,
)

/**
 * Montserrat SemiBold 27.5sp / 36.7 / 1.65 tracking — the library strapline. Not a named style in
 * the design; the values are the design's literals.
 */
val PbcDisplaySubtitle = TextStyle(
    fontFamily = Montserrat,
    fontWeight = FontWeight.SemiBold,
    fontSize = 27.5.sp,
    lineHeight = 36.7.sp,
    letterSpacing = 1.65.sp,
)
