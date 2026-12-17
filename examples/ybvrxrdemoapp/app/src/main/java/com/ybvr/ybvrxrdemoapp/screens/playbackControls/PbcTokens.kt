package com.ybvr.ybvrxrdemoapp.screens.playbackControls

import androidx.compose.ui.graphics.Color

/**
 * Material 3 (dark) design tokens used by the Android XR playback-control mockups.
 *
 * Values come straight from the Figma file "SDKs - Playback Controls"
 * (fileKey myrudsDpX6vBjPHJibXHY8) — the M3/sys/dark styles reported by the design.
 */
object PbcTokens {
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
    /** Live: the LIVE pill's dot at the live edge, and the played timeline of a live stream. */
    val SemanticLive = RecordDot
    /** The LIVE pill's dot once playback has fallen behind the live edge. */
    val SemanticLiveOff = Color(0xFF888888)
    /** Toasts and notices: darker than the library background and its cards, so they stand out. */
    val ToastBackground = Color(0xFF0B0A0D)
}
