package com.ybvr.ybvrmobiledemoapp.screens.contentListScreen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ybvr.ybvrmobiledemoapp.data.Video
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.PbcIcon
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.PbcIconImage
import com.ybvr.ybvrmobiledemoapp.screens.playbackControls.PbcTokens
import com.ybvr.ybvrmobiledemoapp.ui.theme.Roboto

/**
 * How a piece of content is presented, shown as a tag on its card.
 *
 * Parsed from [Video.contentType]; an unrecognised or absent value yields `null` and the card
 * simply carries no tag, rather than guessing.
 */
enum class ContentType(val label: String, val icon: PbcIcon) {
    Immersive("Immersive", PbcIcon.Immersive),
    SingleView("Single-View", PbcIcon.Screen),
    Multiview("Multiview", PbcIcon.Multiview);

    companion object {
        fun from(raw: String?): ContentType? = when (raw?.lowercase()?.replace("_", "-")) {
            "immersive" -> Immersive
            "single-view", "singleview", "flat" -> SingleView
            "multiview", "multicam", "controlroom", "control-room" -> Multiview
            else -> null
        }
    }
}

/**
 * One entry in the content selector: an optional LIVE badge, the title, and a tag saying how the
 * content is presented.
 *
 * Sized for a phone rather than for the headset the design was drawn against — structure, colours,
 * radii and spacing are as designed, while the type steps down to the scale the rest of this app
 * uses (a 32sp title and 24sp tag label would not fit a portrait phone).
 */
@Composable
fun VideoCard(
    video: Video,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentType = ContentType.from(video.contentType)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = CARD_MIN_HEIGHT)
            .clip(RoundedCornerShape(CARD_RADIUS))
            .background(PbcTokens.SurfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(start = CARD_PADDING_START, end = CARD_PADDING_END, top = CARD_PADDING_V, bottom = CARD_PADDING_V),
        verticalArrangement = Arrangement.spacedBy(SECTION_GAP),
    ) {
        if (video.isLive == true) {
            LiveNowBadge()
        }

        Text(
            text = video.name.orEmpty(),
            style = CardTitle,
            color = PbcTokens.TitleOnBackground,
            maxLines = TITLE_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )

        if (contentType != null) {
            ContentTag(contentType)
        }
    }
}

/**
 * The live badge — a filled light pill with dark text, which is the inverse of the player's
 * indicator: on a card it has to carry against a dark surface at a glance, rather than sit quietly
 * inside a control bar.
 */
@Composable
private fun LiveNowBadge() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(BADGE_RADIUS))
            .background(PbcTokens.TitleOnBackground)
            .padding(horizontal = BADGE_PADDING_H, vertical = BADGE_PADDING_V),
        horizontalArrangement = Arrangement.spacedBy(BADGE_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(BADGE_DOT)
                .clip(CircleShape)
                .background(PbcTokens.SemanticLive)
        )
        Text(
            text = "LIVE NOW",
            style = TagLabel,
            color = PbcTokens.BackgroundLvl1,
        )
    }
}

/** The presentation tag: a rounded chip with the content type's glyph and label. */
@Composable
private fun ContentTag(type: ContentType) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(TAG_RADIUS))
            .background(PbcTokens.BackgroundLvl3)
            .padding(horizontal = TAG_PADDING_H, vertical = TAG_PADDING_V),
        horizontalArrangement = Arrangement.spacedBy(TAG_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PbcIconImage(
            icon = type.icon,
            tint = PbcTokens.TitleOnBackground,
            modifier = Modifier.size(TAG_ICON),
        )
        Text(type.label, style = TagLabel, color = PbcTokens.TitleOnBackground)
    }
}

// ── Layout constants ──────────────────────────────────────────────────────────

private val CARD_RADIUS = 24.dp
private val CARD_MIN_HEIGHT = 156.dp
private val CARD_PADDING_START = 20.dp
private val CARD_PADDING_END = 16.dp
private val CARD_PADDING_V = 20.dp
private val SECTION_GAP = 16.dp
private const val TITLE_MAX_LINES = 3

private val BADGE_RADIUS = 8.dp
private val BADGE_PADDING_H = 10.dp
private val BADGE_PADDING_V = 5.dp
private val BADGE_GAP = 6.dp
private val BADGE_DOT = 10.dp

private val TAG_RADIUS = 12.dp
private val TAG_PADDING_H = 12.dp
private val TAG_PADDING_V = 8.dp
private val TAG_GAP = 8.dp
private val TAG_ICON = 18.dp

/** Roboto Regular 22/28 — the card title, stepped down from the design's 32sp headline. */
private val CardTitle = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Normal,
    fontSize = 22.sp,
    lineHeight = 28.sp,
)

/** Roboto Medium 14/20 — tag and badge labels, matching every other chip in the app. */
private val TagLabel = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.1.sp,
)

@Preview(name = "Video card — live immersive", showBackground = true, backgroundColor = 0xFF22222A, widthDp = 360)
@Composable
private fun VideoCardLivePreview() {
    Box(Modifier.padding(16.dp)) {
        VideoCard(
            video = Video(
                videoIndex = 0, categoryIndex = 0,
                name = "South Dakota vs. Iowa: Epic Showdown Highlights with Extended Coverage",
                isLive = true, contentType = "immersive",
            ),
            onClick = {},
        )
    }
}

@Preview(name = "Video card — single view", showBackground = true, backgroundColor = 0xFF22222A, widthDp = 360)
@Composable
private fun VideoCardSingleViewPreview() {
    Box(Modifier.padding(16.dp)) {
        VideoCard(
            video = Video(
                videoIndex = 0, categoryIndex = 0,
                name = "Midwest Classic Championship: Nebraska vs. Minnesota Ultimate Showdown",
                isLive = false, contentType = "single-view",
            ),
            onClick = {},
        )
    }
}
