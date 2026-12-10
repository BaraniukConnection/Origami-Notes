package com.origaminotes.app.feature.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.common.Elevation
import com.origaminotes.app.ui.common.Fill
import com.origaminotes.app.ui.common.collectFullPressAsState
import com.origaminotes.app.ui.common.pane
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OrigamiMotion
import com.origaminotes.app.ui.theme.OxygenType

// The island, Vision DesignSystem 2 — SourApple. Origami Notes is a Make app, so it is the SPLIT
// island with a create disc: two `surface` tab pills (`elev-3`) either side of an `accent` disc
// (`elev-2`), `space-3` apart, floating `space-6` above the bottom edge. Solid: no glass on phones.

/**
 * Every size of the island in one place. Origami Notes runs it at 85% of the design system's
 * split island (Alex's call, B33): 104×64 pills → 88×54, the 76 disc → 65, icons 30 → 26 and
 * 35 → 30. Gaps and the lift above the bottom edge stay as the spec has them. Nothing drops under
 * the 48dp touch target.
 */
internal object IslandSize {
    /** The island's width on a phone: the pieces are laid out inside it. */
    val Width = 350.dp

    /** A tab pill and the labelled Cancel / Accept pills: 54 tall (64 in the spec). */
    val Piece = 54.dp

    /** A tab pill's width (104 in the spec), its pressed width (120), and its floor (56). */
    val TabPill = 88.dp
    val TabPillPressed = 102.dp
    val TabPillMin = 48.dp

    /** The create disc (76 in the spec). */
    val CreateDisc = 65.dp

    /** Icons: tab pills, the create disc, the labelled pills. */
    val TabIcon = 26.dp
    val CreateIcon = 30.dp
    val PillIcon = 19.dp

    /** `space-3` between pieces. */
    val Gap = 12.dp

    /** A pressed pill squares off to `radius-lg`; the pressed disc to `radius-xl`. */
    val PressedPillCorner = 16.dp
    val PressedDiscCorner = 24.dp

    /**
     * The selected tab's bar under its icon (B38): `accent`, `radius-full`. An Origami addition —
     * the colour of the icon alone was too quiet to tell which screen is open.
     */
    val IndicatorWidth = 22.dp
    val IndicatorHeight = 4.dp
    val IndicatorGap = 4.dp

    /** Tab icons dip to this while pressed. */
    const val PressedIconScale = 0.9f
}

/** How tall the island stands — what the create bubbles have to clear. */
val IslandHeight: Dp = IslandSize.CreateDisc

/**
 * The island: the Dashboard and Branches tabs, and between them the create disc — a note on the
 * Dashboard (long-press it for the other kinds), a folder on Branches.
 *
 * A connected button group (M3 Expressive): the pressed pill widens and squares off and the other
 * pill gives way by as much, so the island's footprint never changes; on `spring-lively-fast`.
 *
 * A selected tab never relies on its fill alone: its icon turns `accent-ink`, a short `accent` bar
 * sits under it, and the Dashboard tab's grid fills in (outlined only while idle).
 *
 * [bubblesOpen]: the create bubbles are showing — the disc stays a soft square and + turns into ×.
 */
@Composable
internal fun IslandBottomBar(
    tab: HomeTab,
    bubblesOpen: Boolean,
    onTabSelected: (HomeTab) -> Unit,
    onAddClick: () -> Unit,
    onAddLongPress: () -> Unit
) {
    val leftPress = remember { MutableInteractionSource() }
    val rightPress = remember { MutableInteractionSource() }
    val leftPressed by leftPress.collectFullPressAsState()
    val rightPressed by rightPress.collectFullPressAsState()
    val grow = IslandSize.TabPillPressed - IslandSize.TabPill

    IslandRow {
        TabPill(
            icon = if (tab == HomeTab.DASHBOARD) Icons.Default.GridView else Icons.Outlined.GridView,
            label = "Main",
            selected = tab == HomeTab.DASHBOARD,
            pressed = leftPressed,
            width = IslandSize.TabPill + if (leftPressed) grow else if (rightPressed) -grow else 0.dp,
            interaction = leftPress,
            onClick = { onTabSelected(HomeTab.DASHBOARD) }
        )
        CreateDisc(
            icon = if (tab == HomeTab.BRANCHES) Icons.Default.CreateNewFolder else Icons.Default.Add,
            label = if (tab == HomeTab.BRANCHES) "Add Folder" else "Add Note",
            open = bubblesOpen,
            onClick = onAddClick,
            onLongClick = onAddLongPress
        )
        TabPill(
            icon = Icons.Default.AccountTree,
            label = "Tree",
            selected = tab == HomeTab.BRANCHES,
            pressed = rightPressed,
            width = IslandSize.TabPill + if (rightPressed) grow else if (leftPressed) -grow else 0.dp,
            interaction = rightPress,
            onClick = { onTabSelected(HomeTab.BRANCHES) }
        )
    }
}

/**
 * While the pinned notes are being arranged, the island's pieces swap for
 * Cancel (`danger`) and Accept (`primary`): solid pills, the same place, the same 85% size.
 */
@Composable
internal fun AcceptCancelBar(
    onAccept: () -> Unit,
    onCancel: () -> Unit
) {
    val c = OrigamiAccents.colors
    IslandRow {
        ActionPill(
            icon = Icons.Default.Close,
            label = "Cancel",
            fill = Fill.surface,
            content = c.dangerInk,
            ring = c.dangerInk,
            onClick = onCancel
        )
        ActionPill(
            icon = Icons.Default.Done,
            label = "Accept",
            fill = Fill.accent,
            content = c.onAccent,
            ring = null,
            onClick = onAccept
        )
    }
}

@Composable
private fun IslandRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.widthIn(max = IslandSize.Width),
        horizontalArrangement = Arrangement.spacedBy(IslandSize.Gap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun RowScope.TabPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    pressed: Boolean,
    width: Dp,
    interaction: MutableInteractionSource,
    onClick: () -> Unit
) {
    val c = OrigamiAccents.colors
    val motion = OrigamiMotion
    val animatedWidth by animateDpAsState(width, motion.livelyFast(), label = "pillWidth")
    val corner by animateDpAsState(
        if (pressed) IslandSize.PressedPillCorner else IslandSize.Piece / 2,
        if (pressed) motion.spatialFast() else motion.spatial(),
        label = "pillCorner"
    )
    val iconScale by animateFloatAsState(
        if (pressed) IslandSize.PressedIconScale else 1f, motion.livelyFast(), label = "pillIcon"
    )
    // The selected tab's bar grows out from the middle; an idle tab keeps the room for it, so the
    // icon never jumps.
    val indicatorWidth by animateDpAsState(
        if (selected) IslandSize.IndicatorWidth else 0.dp, motion.spatial(), label = "pillIndicator"
    )
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = Modifier
            .weight(1f, fill = false)
            .widthIn(min = IslandSize.TabPillMin, max = IslandSize.TabPillPressed)
            .width(animatedWidth)
            .height(IslandSize.Piece)
            .pane(Fill.surface, shape)
            .semantics { this.selected = selected; role = Role.Tab }
            .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) c.accentInk else c.inkMuted,
                modifier = Modifier.size(IslandSize.TabIcon).scale(iconScale)
            )
            Spacer(Modifier.height(IslandSize.IndicatorGap))
            Box(
                Modifier
                    .width(indicatorWidth)
                    .height(IslandSize.IndicatorHeight)
                    .background(c.accent, CircleShape)
            )
        }
    }
}

/**
 * The create disc: solid `accent`, `on-accent` icon, `elev-2` — the screen's one expressive moment.
 * A press morphs it into a `radius-xl` soft square (`spring-lively-fast`); while the bubbles are
 * open it stays square and + turns 45° into × (`spring-lively`).
 *
 * Its own gestures rather than a FloatingActionButton: the FAB's internal clickable would swallow
 * the long press.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CreateDisc(
    icon: ImageVector,
    label: String,
    open: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val motion = OrigamiMotion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectFullPressAsState()
    val corner by animateDpAsState(
        if (pressed || open) IslandSize.PressedDiscCorner else IslandSize.CreateDisc / 2,
        motion.livelyFast(),
        label = "discCorner"
    )
    val turn by animateFloatAsState(if (open) 45f else 0f, motion.lively(), label = "discTurn")
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = Modifier
            .size(IslandSize.CreateDisc)
            .pane(Fill.accent, shape, Elevation.Two)
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onLongClick = onLongClick,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // + and the new-folder icon hand over to each other: the old one swells a touch and
        // shrinks away, then the new one grows in.
        AnimatedContent(
            targetState = icon,
            transitionSpec = {
                if (motion.reduce) fadeIn(motion.effects()) togetherWith fadeOut(motion.effects())
                else scaleIn(IconIn, initialScale = 0f) togetherWith scaleOut(IconOut, targetScale = 0f)
            },
            label = "discIcon"
        ) { shown ->
            Icon(
                shown,
                contentDescription = label,
                tint = OrigamiAccents.onAccent,
                modifier = Modifier.size(IslandSize.CreateIcon).rotate(turn)
            )
        }
    }
}

/** The outgoing disc icon: a small swell, then gone. Absolute scale values. */
private val IconOut = keyframes<Float> {
    durationMillis = 200
    1f at 0
    1.18f at 80
    0f at 200
}

/** The incoming one waits for the swell, then grows in with one soft overshoot. */
private val IconIn = keyframes<Float> {
    durationMillis = 420
    0f at 0
    0f at 160
    1.12f at 330
    1f at 420
}

/** A labelled pill of the island: an icon and a Title Case verb in the `button` style. */
@Composable
private fun RowScope.ActionPill(
    icon: ImageVector,
    label: String,
    fill: Color,
    content: Color,
    ring: Color?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .weight(1f)
            .height(IslandSize.Piece)
            .pane(fill, CircleShape)
            .then(if (ring != null) Modifier.border(1.5.dp, ring, CircleShape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(IslandSize.PillIcon))
        Spacer(Modifier.width(6.dp))
        Text(label, color = content, style = OxygenType.button)
    }
}
