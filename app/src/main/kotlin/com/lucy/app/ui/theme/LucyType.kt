package com.lucy.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lucy.app.R

/**
 * Lucy 2.0 type ramp: Plus Jakarta Sans for editorial headlines, Inter for body and
 * labels, JetBrains Mono with tabular figures for every monetary value.
 */
@OptIn(ExperimentalTextApi::class)
private fun variableFont(resId: Int, weight: Int): Font = Font(
    resId = resId,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

@OptIn(ExperimentalTextApi::class)
val LucyDisplayFont = FontFamily(
    variableFont(R.font.plus_jakarta_sans, 600),
    variableFont(R.font.plus_jakarta_sans, 700),
)

@OptIn(ExperimentalTextApi::class)
val LucyBodyFont = FontFamily(
    variableFont(R.font.inter, 400),
    variableFont(R.font.inter, 500),
    variableFont(R.font.inter, 600),
    variableFont(R.font.inter, 700),
)

@OptIn(ExperimentalTextApi::class)
val LucyMonoFont = FontFamily(
    variableFont(R.font.jetbrains_mono, 500),
    variableFont(R.font.jetbrains_mono, 600),
)

private fun display(size: Int, lineHeight: Int, weight: FontWeight, tracking: Double) = TextStyle(
    fontFamily = LucyDisplayFont,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    letterSpacing = tracking.sp,
)

private fun body(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal, tracking: Double = 0.0) = TextStyle(
    fontFamily = LucyBodyFont,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    letterSpacing = tracking.sp,
)

val LucyTypography = Typography(
    displayLarge = display(40, 46, FontWeight.Bold, -0.5),
    displayMedium = display(34, 40, FontWeight.Bold, -0.3),
    displaySmall = display(30, 36, FontWeight.Bold, -0.4),
    headlineLarge = display(34, 40, FontWeight.Bold, -0.3),
    headlineMedium = display(24, 30, FontWeight.Bold, -0.25),
    headlineSmall = display(20, 26, FontWeight.SemiBold, -0.15),
    titleLarge = display(20, 26, FontWeight.SemiBold, -0.15),
    titleMedium = display(17, 24, FontWeight.SemiBold, 0.0),
    titleSmall = display(15, 20, FontWeight.SemiBold, 0.1),
    bodyLarge = body(16, 24),
    bodyMedium = body(14, 21),
    bodySmall = body(13, 18),
    labelLarge = body(15, 20, FontWeight.SemiBold, 0.1),
    labelMedium = body(13, 18, FontWeight.SemiBold, 0.15),
    labelSmall = body(12, 16, FontWeight.SemiBold, 0.2),
)

/** Monetary figure styles from the Lucy 2.0 spec. */
object LucyMono {
    val Large = TextStyle(
        fontFamily = LucyMonoFont,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
    )
    val Medium = TextStyle(
        fontFamily = LucyMonoFont,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
    )
    val Small = TextStyle(
        fontFamily = LucyMonoFont,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
    )
}
