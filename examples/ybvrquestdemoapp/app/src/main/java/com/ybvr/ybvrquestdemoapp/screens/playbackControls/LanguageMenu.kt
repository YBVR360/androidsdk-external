package com.ybvr.ybvrquestdemoapp.screens.playbackControls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.util.Locale

/**
 * The languages menu (Figma `Menu`, Meta Quest section): a rounded Lvl 1 card with a section
 * header and one row per available language. The selected row is filled and carries a leading
 * check. [languages] are BCP-47 tags (e.g. "en", "es"); rows show the localized display name.
 * Tapping a row invokes [onSelect] with that tag.
 *
 * Used for both audio and subtitle selection. Subtitles are opt-in and can be turned off, so pass
 * [offLabel] to prepend a row representing "no track"; it reads as selected when [selected] is
 * null, and tapping it invokes [onSelectOff].
 */
@Composable
fun LanguageMenu(
    languages: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Languages",
    offLabel: String? = null,
    onSelectOff: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .width(MENU_WIDTH)
            .clip(RoundedCornerShape(MENU_RADIUS))
            .background(PbcTokens.BackgroundLvl1)
            .padding(MENU_PADDING),
        verticalArrangement = Arrangement.spacedBy(ITEM_GAP),
    ) {
        // Menu Section Header.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(HEADER_HEIGHT)
                .padding(horizontal = HEADER_PADDING),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(title, style = PbcBody2Emphasized, color = PbcTokens.TitleOnBackground)
        }
        // The rows take whatever height the caller's layout leaves them and scroll beyond it, so a
        // long list never grows the menu past the space it was given.
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(ITEM_GAP),
        ) {
            // "Off" first, when the caller allows no selection at all.
            if (offLabel != null) {
                LanguageRow(label = offLabel, selected = selected == null, onClick = onSelectOff)
            }
            languages.forEach { tag ->
                LanguageRow(
                    label = displayName(tag),
                    // Compared on a normalised key: the menu lists what signaling declared, while
                    // the selection is read back from the player, and the two spell the same
                    // language differently ("eng" vs "en", "es-ES" vs "es").
                    selected = selected != null && sameLanguage(tag, selected),
                    onClick = { onSelect(tag) },
                )
            }
        }
    }
}

/** One `Menu item`: filled with a leading check when selected, transparent otherwise. */
@Composable
private fun LanguageRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(ITEM_RADIUS)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ITEM_HEIGHT)
            .clip(shape)
            .background(if (selected) PbcTokens.PrimaryActive else Color.Transparent)
            .pbcClickable(shape = shape, onClick = onClick)
            .padding(horizontal = ITEM_PADDING),
        horizontalArrangement = Arrangement.spacedBy(ITEM_CONTENT_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            PbcIconImage(icon = PbcIcon.Check, tint = PbcTokens.TitleOnPrimary)
        }
        Text(
            text = label,
            style = PbcBody1,
            color = if (selected) PbcTokens.TitleOnPrimary else PbcTokens.TitleOnBackground,
        )
    }
}

// ── Layout constants (Figma Menu, Meta Quest) ─────────────────────────────────

/** Natural width of the menu; callers lay it out beside the control panel with this. */
val MENU_WIDTH = 240.dp
private val MENU_RADIUS = 16.dp
private val MENU_PADDING = 12.dp
private val ITEM_GAP = 2.dp
private val HEADER_HEIGHT = 36.dp
private val HEADER_PADDING = 10.dp
private val ITEM_HEIGHT = 48.dp
private val ITEM_RADIUS = 8.dp
private val ITEM_PADDING = 12.dp
private val ITEM_CONTENT_GAP = 8.dp

@Preview(name = "Language menu", showBackground = true, backgroundColor = 0xFF444444)
@Composable
private fun LanguageMenuPreview() {
    Box(Modifier.padding(16.dp)) {
        LanguageMenu(languages = listOf("en", "es", "it"), selected = "en", onSelect = {})
    }
}


/**
 * Whether two language tags name the same language.
 *
 * Both sides are reduced to an ISO 639-2 key first. The menu is populated from signaling, which
 * carries whatever the content author wrote, while the selected track is read back from the
 * player, which normalises to its own form — so `"eng"`, `"en"` and `"en-US"` must all compare
 * equal or the selection never appears to take.
 */
internal fun sameLanguage(a: String, b: String): Boolean =
    languageKey(a) == languageKey(b)

/** Reduces a tag to a comparable key, falling back to the lowercased tag when unrecognised. */
private fun languageKey(tag: String): String {
    val normalized = tag.trim().replace('_', '-')
    if (normalized.isEmpty()) return ""
    val locale = Locale.forLanguageTag(normalized)
    return runCatching { locale.isO3Language }.getOrNull()?.takeIf { it.isNotEmpty() }
        ?: locale.language.takeIf { it.isNotEmpty() }?.lowercase()
        ?: normalized.lowercase()
}

/** Localized display name for a BCP-47 tag ("en" → "English"), falling back to the raw tag. */
private fun displayName(tag: String): String {
    val loc = Locale.forLanguageTag(tag)
    val name = loc.getDisplayLanguage(Locale.getDefault())
    return when {
        name.isBlank() -> tag
        else -> name.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }
}
