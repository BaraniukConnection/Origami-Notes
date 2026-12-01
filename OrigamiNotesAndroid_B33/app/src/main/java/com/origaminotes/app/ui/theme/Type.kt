package com.origaminotes.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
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

private fun style(size: Int, line: Int, weight: Int, tracking: TextUnit = 0.sp) = TextStyle(
    fontFamily = Manrope,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = FontWeight(weight),
    letterSpacing = tracking
)

/** The named styles of Vision DesignSystem 2. Always use one of these, never a bare size. */
object OxygenType {
    /** 40/44 — one headline per screen at most: onboarding, empty states. */
    val display = style(40, 44, 800, (-0.5).sp)
    /** 22/28 — screen, window and dialog titles. */
    val screenTitle = style(22, 28, 700)
    /** 20/28 — big touch trees (Branches). */
    val treeLabel = style(20, 28, 600)
    /** 16/22 bold — card and row titles. */
    val title = style(16, 22, 700)
    /** 16/26 — reading and writing: the editor. */
    val bodyLarge = style(16, 26, 400)
    /** 14/20 — previews, supporting text, dialog text. */
    val body = style(14, 20, 400)
    /** 13/18 — chips, small buttons, field labels, task titles. */
    val label = style(13, 18, 600)
    /** 15/20 bold — button labels, the island's labelled pieces. */
    val button = style(15, 20, 700)
    /** 13/18, 1.6 tracking — section headers. Always UPPERCASE, `ink-muted`. */
    val overline = style(13, 18, 700, 1.6.sp)
    /** 12/16 — meta, hints, counts. */
    val caption = style(12, 16, 500)
    /** 11/14 — bubble labels, times. Never for sentences. */
    val micro = style(11, 14, 600)
}

private val base = Typography()
private fun TextStyle.manrope() = copy(fontFamily = Manrope)

// The design system's M3 mapping (platforms.md). Every slot gets Manrope: Text() without a style
// inherits bodyLarge, and Material components reach for the others on their own.
val Typography = Typography(
    displayLarge   = base.displayLarge.manrope(),
    displayMedium  = base.displayMedium.manrope(),
    displaySmall   = OxygenType.display,
    headlineLarge  = base.headlineLarge.manrope(),
    headlineMedium = base.headlineMedium.manrope(),
    headlineSmall  = base.headlineSmall.manrope(),
    titleLarge     = OxygenType.screenTitle,
    titleMedium    = OxygenType.title,
    titleSmall     = base.titleSmall.manrope(),
    bodyLarge      = OxygenType.bodyLarge,
    bodyMedium     = OxygenType.body,
    bodySmall      = OxygenType.caption,
    labelLarge     = OxygenType.button,
    labelMedium    = OxygenType.label,
    labelSmall     = OxygenType.micro
)
