package com.ybvr.ybvrxrdemoapp.screens.playbackControls

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ybvr.ybvrxrdemoapp.ui.theme.Roboto
import java.util.Locale

// Body Large (M3): Roboto 16sp / 24 line-height / 0.5 tracking. Header uses Medium, rows Regular.
private val BodyLarge = TextStyle(
    fontFamily = Roboto, fontWeight = FontWeight.Normal,
    fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp,
)
private val BodyLargeEmphasized = BodyLarge.copy(fontWeight = FontWeight.Medium)

private const val MENU_WIDTH = 200f
private const val ROW_HEIGHT = 56f

/**
 * The "Languages" menu (Figma node 121:8667): a rounded M3 menu with a header, a divider, and one
 * row per available audio language. The selected language carries a leading check and a
 * secondary-container background. [languages] are BCP-47 tags (e.g. "en", "es"); rows show the
 * localized display name. Tapping a row invokes [onSelect] with that tag.
 */
@Composable
fun LanguageMenu(
    languages: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(MENU_WIDTH.dp)
            .shadow(6.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(PbcTokens.SurfaceContainerLow)
            .padding(vertical = 8.dp),
    ) {
        // Header + divider.
        Box(
            modifier = Modifier.fillMaxWidth().height(ROW_HEIGHT.dp).padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text("Languages", style = BodyLargeEmphasized, color = PbcTokens.OnSurface)
        }
        Box(modifier = Modifier.padding(vertical = 8.dp)) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(PbcTokens.SurfaceVariant))
        }
        // One row per language.
        languages.forEach { tag ->
            LanguageRow(
                label = displayName(tag),
                selected = tag == selected,
                onClick = { onSelect(tag) },
            )
        }
    }
}

@Composable
private fun LanguageRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT.dp)
            .background(if (selected) PbcTokens.SecondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "Selected",
                tint = PbcTokens.OnSurface,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(label, style = BodyLarge, color = PbcTokens.OnSurface)
    }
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
