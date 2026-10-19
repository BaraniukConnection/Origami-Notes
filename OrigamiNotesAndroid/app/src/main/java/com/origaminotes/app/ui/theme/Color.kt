package com.origaminotes.app.ui.theme

import androidx.compose.ui.graphics.Color

val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)

// Origami Notes Colors
val MintPrimary = Color(0xFF3DD084)
val MintLight = Color(0xFFADEECF)
val MintContainer = Color(0xFFE6FFF3)

val NoteYellow = Color(0xFFFFFBEA)
val NotePinned = Color(0xFFF0FFF8)
val BorderPinned = Color(0xFF3DD084)

val FolderBlue = Color(0xFFE0F2FE)

// Dark Theme Colors
val DarkBg = Color(0xFF1A1A1A)
val DarkSurface = Color(0xFF2C2C2C)
val DarkText = Color(0xFFF5F5F5)
val DarkTextSecondary = Color(0xFFA3A3A3)
val DarkBorder = Color(0xFF404040)

// Vision DesignSystem 1.14 accent — Oxygen green, the ink of every app mark. The fill and the
// foreground are different colours on purpose: the green on a light ground is only 1.8:1, so text
// and icons never use the fill colour directly — they use [OrigamiAccents.ink].

/** `accent`: Oxygen green as a FILL — FAB, primary buttons, selected chips, checkboxes, switch-on. */
val OxygenAccent = Color(0xFF5DD4A7)

/**
 * `on-accent`: text and icons on an [OxygenAccent] fill, in both themes. Light by design decision,
 * FLAGGED in the design system: white on `#5DD4A7` is 1.8:1 (dark `#10221C` would be 9.0:1). If it
 * reads poorly, deepen fills that carry text rather than darkening this: `#3A8267` holds white at 4.6:1.
 */
val OxygenOnAccent = Color(0xFFFFFFFF)

/** `accent-ink` on light grounds — the green deepened to hold ≥4.5:1. On dark it is the fill itself. */
val OxygenAccentInkLight = Color(0xFF35775F)

// Web links: blue, so they read apart from note links (accent ink). Lighter on dark grounds.
val WebLinkLight = Color(0xFF1D6FD8)
val WebLinkDark = Color(0xFF6CB4FF)

/** `accent-tile`: open task tiles — a firm green tint. Text on it is ink. */
val OxygenAccentTileLight = Color(0xFFB6ECD7)
val OxygenAccentTileDark = Color(0xFF306854)

/** `tool-active`: a toggled-on tool on the always-dark tool strip; its icon turns [OxygenAccent]. */
val EditorToolActive = Color(0xFF2C5E4C)

// Stitch Design Colors — Dark
val StitchBackgroundDark = Color(0xFF10221C)
val StitchSurfaceDark = Color(0xFF162E26)
val StitchSurfaceVariant = Color(0xFF233932)

// Editor formatting toolbar — deliberately dark in both themes so it reads as a tool
// surface sitting on top of the page, not as page chrome.
val EditorToolbarDark = Color(0xFF16332A)
val EditorToolbarDivider = Color(0xFF2A4C40)

// Stitch Design Colors — Light
val StitchBackgroundLight = Color(0xFFF3FAF7)
val StitchSurfaceLight = Color(0xFFFFFFFF)
val StitchSurfaceVariantLight = Color(0xFFDFF2EB)
val StitchOnBackgroundLight = Color(0xFF4E4E4E)
val StitchOnSurfaceLight = Color(0xFF1A2F24)
val StitchOnSurfaceVariantLight = Color(0xFF4A6B5A)
