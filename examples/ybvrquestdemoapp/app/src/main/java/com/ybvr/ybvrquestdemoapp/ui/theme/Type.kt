package com.ybvr.ybvrquestdemoapp.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.ybvr.ybvrquestdemoapp.R

val Roboto = FontFamily(
    Font(R.font.robotoregular),
    Font(R.font.robotobold, FontWeight.Bold),
    Font(R.font.robotomedium, FontWeight.Medium)

)

/**
 * Inter — the Meta Quest menus (Body 1, Body 2 Emphasized). OFL — see
 * assets/licenses/Inter-OFL.txt, which ships with the font.
 */
val Inter = FontFamily(
    Font(R.font.inter_18pt_medium, FontWeight.Medium),
    Font(R.font.inter_18pt_bold, FontWeight.Bold),
)

/**
 * Montserrat — the video library header. One variable font file (Google Fonts, OFL — see
 * assets/licenses/Montserrat-OFL.txt, which ships with the font) instanced at the two weights
 * the design uses.
 */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val Montserrat = FontFamily(
    Font(
        R.font.montserrat_variable,
        FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        R.font.montserrat_variable,
        FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(800)),
    ),
)
