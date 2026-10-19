package com.origaminotes.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/**
 * True while the dark color scheme is active. Provided by [OrigamiNotesTheme].
 * Components need this because several accent surfaces flip both their background
 * and their foreground between themes — a single [MaterialTheme] slot can't express that.
 */
val LocalIsDarkTheme = staticCompositionLocalOf { true }

/**
 * Oxygen accent roles that are not a straight [MaterialTheme] slot.
 *
 * Fill and foreground differ on light grounds, so anything drawn ON the page — text, icons, the
 * caret, focus borders, links — takes [ink]; only solid shapes take [OxygenAccent], always with
 * [onAccent] content on top.
 */
object OrigamiAccents {
    /** `accent-ink`: sage as text, icons, links, the caret and focus/drop outlines. */
    val ink: Color
        @Composable get() = if (LocalIsDarkTheme.current) OxygenAccent else OxygenAccentInkLight

    /** Web links in text. Note links stay [ink]; the colour alone tells the two apart. */
    val webLink: Color
        @Composable get() = if (LocalIsDarkTheme.current) WebLinkDark else WebLinkLight

    /** Foreground on a solid [OxygenAccent] fill — FAB, Rename, primary buttons, checkmarks. */
    val onAccent: Color get() = OxygenOnAccent

    /** `accent-tile`: an open task's tile — firmer than a hint, so a task reads as a thing to do. */
    val tile: Color
        @Composable get() = if (LocalIsDarkTheme.current) OxygenAccentTileDark else OxygenAccentTileLight

    /** Container for accent chips sitting on the page background (Assign button). */
    val chipContainer: Color
        @Composable get() = if (LocalIsDarkTheme.current) StitchSurfaceVariant else OxygenAccent

    /** Foreground for [chipContainer]. */
    val onChipContainer: Color
        @Composable get() = if (LocalIsDarkTheme.current) OxygenAccent else OxygenOnAccent

    /** Container for neutral radial-menu buttons (Folder, Resize). */
    val radialContainer: Color
        @Composable get() = if (LocalIsDarkTheme.current) StitchSurfaceDark else OxygenAccent

    /** Foreground for [radialContainer]. */
    val onRadialContainer: Color
        @Composable get() = if (LocalIsDarkTheme.current) OxygenAccent else OxygenOnAccent
}

/**
 * Bottom padding that keeps scrollable content clear of the floating island bar
 * (90dp tall + 24dp margin) with room left to comfortably tap the last item.
 */
val BottomBarInset = 140.dp

private val DarkColorScheme = darkColorScheme(
    primary          = OxygenAccent,
    secondary        = MintLight,
    tertiary         = Pink80,
    background       = StitchBackgroundDark,
    surface          = StitchSurfaceDark,
    surfaceVariant   = StitchSurfaceVariant,
    onPrimary        = OxygenOnAccent,
    onSecondary      = Color.Black,
    onTertiary       = Color.White,
    onBackground     = Color(0xFFE2E8F0),
    onSurface        = Color.White,
    onSurfaceVariant = Color(0xFF94A3B8),
)

private val LightColorScheme = lightColorScheme(
    primary          = OxygenAccent,
    secondary        = MintPrimary,
    tertiary         = Pink40,
    background       = StitchBackgroundLight,
    surface          = StitchSurfaceLight,
    surfaceVariant   = StitchSurfaceVariantLight,
    onPrimary        = OxygenOnAccent,
    onSecondary      = Color.Black,
    onTertiary       = Color.Black,
    onBackground     = StitchOnBackgroundLight,
    onSurface        = StitchOnSurfaceLight,
    onSurfaceVariant = StitchOnSurfaceVariantLight,
)

@Composable
fun OrigamiNotesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else      -> LightColorScheme
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor     = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography  = Typography,
            content     = content
        )
    }
}
