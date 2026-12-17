package com.ybvr.ybvrmobiledemoapp.ui.theme



import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ybvr.ybvrmobiledemoapp.R

val Roboto = FontFamily(
    Font(R.font.robotoregular),
    Font(R.font.robotobold, FontWeight.Bold),
    Font(R.font.robotomedium, FontWeight.Medium)

)

// Montserrat (SIL OFL 1.1), latin subset: only the two weights the video library headings use.
val Montserrat = FontFamily(
    Font(R.font.montserrat_semibold, FontWeight.SemiBold),
    Font(R.font.montserrat_extrabold, FontWeight.ExtraBold),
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