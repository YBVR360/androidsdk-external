package com.ybvr.ybvrquestdemoapp.ui.theme



import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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
val headlineSmall = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Bold,
    fontSize = 24.sp,
    letterSpacing = 0.15.sp,
    lineHeight = 32.sp
)
val headlineMedium = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Bold,
    fontSize = 28.sp,
    letterSpacing = 0.15.sp,
    lineHeight = 36.sp
)
val headlineLarge = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Bold,
    fontSize = 32.sp,
    letterSpacing = 0.15.sp,
    lineHeight = 40.sp
)
val titleSmall = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    letterSpacing = 0.15.sp,
    lineHeight = 20.sp
)
val titleMedium = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.SemiBold,
    fontSize = 22.sp,
    letterSpacing = 0.15.sp,
    lineHeight = 28.sp
)
val titleLarge = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.SemiBold,
    fontSize = 26.sp,
    letterSpacing = 0.15.sp,
    lineHeight = 32.sp
)
val subtitleMedium = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Bold,
    fontSize = 18.sp,
    letterSpacing = 0.15.sp,
    lineHeight = 24.sp
)
val subtitleLarge = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Bold,
    fontSize = 22.sp,
    letterSpacing = 0.15.sp,
    lineHeight = 28.sp
)
val bodyMedium = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    letterSpacing = 0.15.sp,
    lineHeight = 20.sp
)
val bodyLarge = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.Medium,
    fontSize = 18.sp,
    letterSpacing = 0.15.sp,
    lineHeight = 24.sp
)
val labelSmall = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.SemiBold,
    fontSize = 11.sp,
    letterSpacing = 0.15.sp,
    lineHeight = 27.sp
)
val labelMedium = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    letterSpacing = 0.15.sp,
    lineHeight = 20.sp
)
val labelLarge = TextStyle(
    fontFamily = Roboto,
    fontWeight = FontWeight.SemiBold,
    fontSize = 18.sp,
    letterSpacing = 0.15.sp,
    lineHeight = 24.sp
)