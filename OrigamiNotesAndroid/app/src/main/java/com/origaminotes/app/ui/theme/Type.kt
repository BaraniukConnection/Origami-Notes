package com.origaminotes.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.origaminotes.app.R

/** One variable file: each weight is a point on its `wght` axis, not a file of its own. */
@OptIn(ExperimentalTextApi::class)
private fun manrope(weight: Int) = Font(
    resId = R.font.manrope,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight))
)

/** Oxygen Theme's face — open and wide, with full Cyrillic. Licence: res/raw/manrope_ofl.txt. */
val Manrope = FontFamily(listOf(400, 500, 600, 700, 800).map(::manrope))

private val base = Typography()
private fun TextStyle.manrope() = copy(fontFamily = Manrope)

// Every slot, not just the ones the app names: Text() without a style inherits bodyLarge, and
// Material components reach for the others on their own.
val Typography = Typography(
    displayLarge   = base.displayLarge.manrope(),
    displayMedium  = base.displayMedium.manrope(),
    displaySmall   = base.displaySmall.manrope(),
    headlineLarge  = base.headlineLarge.manrope(),
    headlineMedium = base.headlineMedium.manrope(),
    headlineSmall  = base.headlineSmall.manrope(),
    titleLarge     = base.titleLarge.manrope(),
    titleMedium    = base.titleMedium.manrope(),
    titleSmall     = base.titleSmall.manrope(),
    bodyLarge = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMedium     = base.bodyMedium.manrope(),
    bodySmall      = base.bodySmall.manrope(),
    labelLarge     = base.labelLarge.manrope(),
    labelMedium    = base.labelMedium.manrope(),
    labelSmall     = base.labelSmall.manrope()
)
