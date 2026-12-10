package com.origaminotes.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.origaminotes.core.model.DarkStyle

/** True while the dark theme is active. Provided by [OrigamiNotesTheme]. */
val LocalIsDarkTheme = staticCompositionLocalOf { false }

/** Every Vision token of the active theme. Provided by [OrigamiNotesTheme]. */
val LocalOxygenColors = staticCompositionLocalOf { LightOxygenColors }

/**
 * The Vision tokens Material 3 has no slot for, by role. Grounds and text are in
 * `MaterialTheme.colorScheme` (see [colorSchemeOf]); everything else is read here.
 *
 * Fill and foreground differ on light grounds: anything drawn ON the page — text, icons, the
 * caret, outlines, links — takes [ink]; only solid shapes take [OxygenAccent], with [onAccent].
 */
object OrigamiAccents {
    /** Every token of the active theme. */
    val colors: OxygenColors
        @Composable get() = LocalOxygenColors.current

    /** `accent-ink`: green as text, icons, links, the caret and focus/drop outlines. */
    val ink: Color
        @Composable get() = colors.accentInk

    /** Web links in text. Note links stay [ink]; the colour alone tells the two apart. */
    val webLink: Color
        @Composable get() = colors.webLink

    /** `on-accent`: on a green fill — white in light, dark ink in dark. */
    val onAccent: Color
        @Composable get() = colors.onAccent

    /** `accent-tile`: an open task's tile. */
    val tile: Color
        @Composable get() = colors.accentTile

    /** The tonal button that switches a mode (Assign): green in light, quiet in dark. */
    val tonalContainer: Color
        @Composable get() = if (LocalIsDarkTheme.current) colors.surfaceVariant else colors.accent

    val onTonalContainer: Color
        @Composable get() = if (LocalIsDarkTheme.current) colors.accentInk else colors.onAccent
}

/**
 * Bottom padding of scrolling content on phones, so the last item clears the island. Content
 * still scrolls under the island. (`bottom-inset`.)
 */
val BottomBarInset = 140.dp

/** The island floats this far above the bottom edge. (`space-6`.) */
val IslandLift = 24.dp

/**
 * The design system's M3 mapping (platforms.md): `primary` = accent, `background` = bg,
 * `onBackground`/`onSurface` = ink, `onSurfaceVariant` = ink-muted, `error` = danger,
 * `outline` = ink-muted, `outlineVariant` = line. Every surface-container level is `surface`, so a
 * Material component never invents a tone of its own.
 */
private fun colorSchemeOf(c: OxygenColors, dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c.accent,
        onPrimary = c.onAccent,
        primaryContainer = c.accentSoft,
        onPrimaryContainer = c.ink,
        inversePrimary = c.accentInk,
        secondary = c.accentInk,
        onSecondary = c.surface,
        secondaryContainer = c.accentSoft,
        onSecondaryContainer = c.ink,
        tertiary = c.attention,
        onTertiary = c.onAttention,
        tertiaryContainer = c.attention,
        onTertiaryContainer = c.onAttention,
        background = c.bg,
        onBackground = c.ink,
        surface = c.surface,
        onSurface = c.ink,
        surfaceVariant = c.surfaceVariant,
        onSurfaceVariant = c.inkMuted,
        surfaceTint = Color.Transparent,
        surfaceBright = c.surface,
        surfaceDim = c.bg,
        surfaceContainerLowest = c.surface,
        surfaceContainerLow = c.surface,
        surfaceContainer = c.surface,
        surfaceContainerHigh = c.surface,
        surfaceContainerHighest = c.surfaceVariant,
        error = c.danger,
        onError = c.onDanger,
        errorContainer = c.danger,
        onErrorContainer = c.onDanger,
        outline = c.inkMuted,
        outlineVariant = c.line,
        scrim = c.scrim
    )
}

/** Light and dark as Material schemes — also what the home-screen widgets are drawn in. */
val LightColorScheme: ColorScheme = colorSchemeOf(LightOxygenColors, dark = false)
val DarkColorScheme: ColorScheme = colorSchemeOf(DarkOxygenColors, dark = true)
private val BlackColorScheme: ColorScheme = colorSchemeOf(BlackOxygenColors, dark = true)
private val AmoledColorScheme: ColorScheme = colorSchemeOf(AmoledOxygenColors, dark = true)

/** The tokens and the Material scheme of the dark theme in [style]. */
private fun darkOf(style: DarkStyle): Pair<OxygenColors, ColorScheme> = when (style) {
    DarkStyle.GREEN -> DarkOxygenColors to DarkColorScheme
    DarkStyle.BLACK -> BlackOxygenColors to BlackColorScheme
    DarkStyle.AMOLED -> AmoledOxygenColors to AmoledColorScheme
}

/** `radius-xs` 8 · `radius-sm` 10 · `radius-md` 12 · `radius-lg` 16 · `radius-xl` 24. */
private val OxygenShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

/**
 * Light is the primary theme. Dynamic colour stays off: Oxygen looks like Oxygen. [darkStyle] picks
 * the dark theme's grounds and is ignored in light.
 */
@Composable
fun OrigamiNotesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    darkStyle: DarkStyle = DarkStyle.DEFAULT,
    content: @Composable () -> Unit
) {
    val (colors, scheme) = if (darkTheme) darkOf(darkStyle) else LightOxygenColors to LightColorScheme
    val view = LocalView.current
    val motion = remember(view.context) { OxygenMotion.from(view.context) }
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colors.bg.toArgb()
            window.navigationBarColor = colors.bg.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalIsDarkTheme provides darkTheme,
        LocalOxygenColors provides colors,
        LocalOxygenMotion provides motion
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography,
            shapes = OxygenShapes,
            content = content
        )
    }
}
