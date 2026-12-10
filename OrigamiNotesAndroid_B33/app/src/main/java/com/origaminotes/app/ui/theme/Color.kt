package com.origaminotes.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Vision DesignSystem 2 — SourApple, build 0.18: the colour tokens a mobile app uses, one value per
 * theme. The `glass-*` fills are for frosted contexts (desktop, the launcher, web) and are left out:
 * mobile apps stay solid.
 *
 * The names are the design system's (`ink-muted` → [inkMuted]); the values are copied from its
 * `tokens.json` and change only when it does. Screens never write a hex of their own: they read
 * these through `MaterialTheme.colorScheme` (the slots M3 has) or [OrigamiAccents] (the rest).
 */
@Immutable
data class OxygenColors(
    // ── Grounds and text ────────────────────────────────────────────────────
    /** The ground of every screen. Status and navigation bars match it. */
    val bg: Color,
    /** Things resting ON the ground: cards, bars, sheets. What floats over content is a solid pane with a shadow. */
    val surface: Color,
    /** Quiet controls: idle chips, round icon buttons, search, selected rows. */
    val surfaceVariant: Color,
    /** Hairlines: tree guides, dividers. Never the only carrier of meaning. */
    val line: Color,
    val ink: Color,
    val inkMuted: Color,

    // ── Accent: Oxygen green ────────────────────────────────────────────────
    /** A FILL: primary button, selected chip, switch-on, checkbox. Never alone to carry a state. */
    val accent: Color,
    /** On [accent]: white in light (flagged, 1.8:1 — keep labels bold), dark ink in dark. */
    val onAccent: Color,
    /** Green as a foreground: links, active icons, focus, dialog titles, tree icons. */
    val accentInk: Color,
    /** Tinted container: selected rows, an active tool, the selected segment. Text on it is [ink]. */
    val accentSoft: Color,
    /** Open task tiles — firmer than [accentSoft], so a task reads as a thing to do. */
    val accentTile: Color,

    // ── Attention and danger ────────────────────────────────────────────────
    /** What the user singled out — pinned. A 1px border or a small fill. */
    val attention: Color,
    val onAttention: Color,
    /** Attention as a foreground: the pin icon. */
    val attentionInk: Color,
    /** Destructive fill: the delete-confirm button only. */
    val danger: Color,
    val onDanger: Color,
    /** Destructive text and outlines on grounds. */
    val dangerInk: Color,

    // ── Tools: dark in both themes ──────────────────────────────────────────
    val tool: Color,
    val toolIcon: Color,
    val toolActive: Color,
    val toolDivider: Color,

    // ── Overlays ────────────────────────────────────────────────────────────
    /** Behind dialogs, the radial menu and the bubbles. Light, because it also blurs. */
    val scrim: Color,

    // ── Not a design-system token ───────────────────────────────────────────
    /** Web links read blue, apart from note links ([accentInk]). An Origami decision. */
    val webLink: Color
)

/** `accent`: the same green in both themes, so it may be read without a theme. */
val OxygenAccent = Color(0xFF5DD4A7)

val LightOxygenColors = OxygenColors(
    bg = Color(0xFFF5F8F6),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE8EEEB),
    line = Color(0xFFD3DFDA),
    ink = Color(0xFF10221C),
    inkMuted = Color(0xFF4A6158),
    accent = OxygenAccent,
    onAccent = Color(0xFFFFFFFF),
    accentInk = Color(0xFF35775F),
    accentSoft = Color(0xFFDBF6EC),
    accentTile = Color(0xFFB6ECD7),
    attention = Color(0xFFF59E0B),
    onAttention = Color(0xFF10221C),
    attentionInk = Color(0xFFB45309),
    danger = Color(0xFFDC2626),
    onDanger = Color(0xFFFFFFFF),
    dangerInk = Color(0xFFB91C1C),
    tool = Color(0xFF16332A),
    toolIcon = Color(0xFFBFD9CE),
    toolActive = Color(0xFF2C5E4C),
    toolDivider = Color(0xFF2A4C40),
    scrim = Color(0x6610221C),
    webLink = Color(0xFF1D6FD8)
)

val DarkOxygenColors = OxygenColors(
    bg = Color(0xFF10221C),
    surface = Color(0xFF172C25),
    surfaceVariant = Color(0xFF20372F),
    line = Color(0xFF2A443A),
    ink = Color(0xFFE8EEEB),
    inkMuted = Color(0xFF9FB8AE),
    accent = OxygenAccent,
    onAccent = Color(0xFF10221C),
    accentInk = Color(0xFF5DD4A7),
    accentSoft = Color(0xFF2C5E4C),
    accentTile = Color(0xFF306854),
    attention = Color(0xFFF59E0B),
    onAttention = Color(0xFF10221C),
    attentionInk = Color(0xFFF59E0B),
    danger = Color(0xFFDC2626),
    onDanger = Color(0xFFFFFFFF),
    dangerInk = Color(0xFFFCA5A5),
    tool = Color(0xFF16332A),
    toolIcon = Color(0xFFBFD9CE),
    toolActive = Color(0xFF2C5E4C),
    toolDivider = Color(0xFF2A4C40),
    scrim = Color(0x8C000000),
    webLink = Color(0xFF6CB4FF)
)

/**
 * The dark theme on neutral greys (B38, an Origami addition — the design system has one dark). The
 * grounds and text lose their green; the accent, its tints, the tools and the marks stay, so a
 * selected chip or a task tile reads the same as in [DarkOxygenColors].
 */
val BlackOxygenColors = DarkOxygenColors.copy(
    bg = Color(0xFF121212),
    surface = Color(0xFF1E1E1E),
    surfaceVariant = Color(0xFF2A2A2A),
    line = Color(0xFF383838),
    ink = Color(0xFFEDEDED),
    inkMuted = Color(0xFFA8A8A8),
    onAccent = Color(0xFF121212)
)

/**
 * The dark theme on pure black, for OLED screens (B38). Cards and island pieces sit a step above
 * the ground, since a shadow cannot show on black.
 */
val AmoledOxygenColors = BlackOxygenColors.copy(
    bg = Color(0xFF000000),
    surface = Color(0xFF121212),
    surfaceVariant = Color(0xFF1C1C1C),
    line = Color(0xFF2E2E2E),
    onAccent = Color(0xFF000000)
)

/**
 * `mark-*`: the nine colours a USER gives their own content — text colour and highlight. Sage
 * first, then mint, as the design system orders them. Never used for UI states.
 */
val MarkColors = listOf(
    Color(0xFF8CC1AD), // sage
    Color(0xFF13ECA4), // mint
    Color(0xFF3B82F6), // blue
    Color(0xFFF59E0B), // amber
    Color(0xFFEF4444), // red
    Color(0xFFA855F7), // purple
    Color(0xFF10B981), // emerald
    Color(0xFFEC4899), // pink
    Color(0xFF64748B)  // slate
)
