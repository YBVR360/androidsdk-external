package com.ybvr.ybvrquestdemoapp.screens.contentListScreen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ybvr.ybvrquestdemoapp.data.Video
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcHeadlineLarge
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcHeadlineSmallEmphasized
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcIcon
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcIconImage
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.PbcTokens
import com.ybvr.ybvrquestdemoapp.screens.playbackControls.pbcClickable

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
 * One entry in the content selector (Figma `Video Card`, Meta Quest section): an optional LIVE NOW
 * badge and the title at the top, and a tag saying how the content is presented at the bottom.
 *
 * At the design's own scale — a 32sp title and 24sp tag on a 272dp card — because on Quest both
 * the 2D window and the spatial panel are read from arm's length, which is what the design was
 * drawn for. (ybvrmobiledemoapp steps the type down to fit a portrait phone.)
 */
@Composable
fun VideoCard(
    video: Video,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentType = ContentType.from(video.contentType)
    val isLive = video.isLive == true
    val shape = RoundedCornerShape(CARD_RADIUS)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(CARD_HEIGHT)
            .clip(shape)
            .background(PbcTokens.BackgroundLvl2)
            .pbcClickable(shape = shape, onClick = onClick)
            .padding(
                start = CARD_PADDING_START,
                end = CARD_PADDING_END,
                top = CARD_PADDING_V,
                bottom = CARD_PADDING_V,
            ),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SECTION_GAP)) {
            if (isLive) LiveNowBadge()
            Text(
                text = video.name.orEmpty(),
                style = PbcHeadlineLarge,
                color = PbcTokens.TitleOnBackground,
                // The badge takes a line's worth of room, so a live card's title gets one fewer.
                maxLines = if (isLive) 2 else 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (contentType != null) {
            ContentTag(contentType)
        }
    }
}

/**
 * The LIVE NOW badge — a filled light pill with dark text, the inverse of the player's indicator:
 * on a card it has to carry against a dark surface at a glance.
 */
@Composable
private fun LiveNowBadge() {
    Row(
        modifier = Modifier
            .height(TAG_HEIGHT)
            .clip(RoundedCornerShape(BADGE_RADIUS))
            .background(PbcTokens.PrimaryIcons)
            .padding(horizontal = BADGE_PADDING_H),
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
            style = PbcHeadlineSmallEmphasized,
            color = PbcTokens.TitleOnLight,
        )
    }
}

/** The presentation tag: a rounded Lvl 3 chip with the content type's glyph and label. */
@Composable
private fun ContentTag(type: ContentType) {
    Row(
        modifier = Modifier
            .height(TAG_HEIGHT)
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
        Text(type.label, style = PbcHeadlineSmallEmphasized, color = PbcTokens.TitleOnBackground)
    }
}

// ── Layout constants (Figma Video Card, Meta Quest) ───────────────────────────

/** Natural card width in the design; the library grid is laid out from it. */
val CARD_WIDTH = 512.dp
private val CARD_HEIGHT = 272.dp
private val CARD_RADIUS = 24.dp
private val CARD_PADDING_START = 24.dp
private val CARD_PADDING_END = 16.dp
private val CARD_PADDING_V = 24.dp
private val SECTION_GAP = 24.dp

private val TAG_HEIGHT = 48.dp
private val BADGE_RADIUS = 8.dp
private val BADGE_PADDING_H = 15.28.dp
private val BADGE_GAP = 9.17.dp
private val BADGE_DOT = 21.39.dp

private val TAG_RADIUS = 12.dp
private val TAG_PADDING_H = 12.dp
private val TAG_PADDING_V = 8.dp
private val TAG_GAP = 8.dp
private val TAG_ICON = 33.11.dp

@Preview(name = "Video card — live immersive", showBackground = true, backgroundColor = 0xFF222222)
@Composable
private fun VideoCardLivePreview() {
    Box(Modifier.width(CARD_WIDTH + 32.dp).padding(16.dp)) {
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

@Preview(name = "Video card — single view", showBackground = true, backgroundColor = 0xFF222222)
@Composable
private fun VideoCardSingleViewPreview() {
    Box(Modifier.width(CARD_WIDTH + 32.dp).padding(16.dp)) {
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
