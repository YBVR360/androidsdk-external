package com.ybvr.ybvrquestdemoapp.data

/**
 * Fraction of each edge of a stamped frame taken up by the YBVR stamp.
 *
 * The stamp is a border of data pixels baked into every frame of a stamped stream, which the GL
 * renderers read to detect the active geometry. `ImmersiveRenderer` samples inside it, but every
 * path that shows the decoded frame as it is — the 2D window's flat pass-through, and every layer
 * in the immersive scene — would put the band on screen, so each of those crops this much off
 * every edge. Matches the UV inset the legacy sdksupport renderer applied to its flat quad
 * (PlaneGeometryBuilder.uvPadding).
 */
const val STAMP_EDGE_FRACTION = 0.015f

/** How much larger the frame must be drawn for [STAMP_EDGE_FRACTION] to fall outside its frame. */
const val STAMP_CROP_SCALE = 1f / (1f - 2f * STAMP_EDGE_FRACTION)
