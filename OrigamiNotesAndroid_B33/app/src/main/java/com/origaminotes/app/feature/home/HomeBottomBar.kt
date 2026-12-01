package com.origaminotes.app.feature.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.common.Glass
import com.origaminotes.app.ui.common.GlassFill
import com.origaminotes.app.ui.common.glass
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType

// The island, Vision DesignSystem 2: on phones it is no longer one solid bar. Origami Notes is a
// Make app, so it is the SPLIT island with a create disc — two frosted tab pills either side of a
// frosted green disc, `space-3` apart, floating `space-6` above the bottom edge. Every piece is
// glass, and the notes scroll under it.

/** The island's width on a phone: the pieces are laid out inside it. */
private val IslandWidth = 350.dp

/** A tab pill: up to 104 wide, never under 56 (`size-island-disc`); 64 tall (`size-island-piece`). */
private val TabPillMaxWidth = 104.dp
private val TabPillMinWidth = 56.dp
private val IslandPiece = 64.dp

/** The create disc of a split island. */
private val CreateDisc = 76.dp

/** Between the pieces: `space-3`. */
private val PieceGap = 12.dp

/** How tall the island stands — what the create bubbles have to clear. */
val IslandHeight: Dp = CreateDisc

/**
 * The island: the Dashboard and Branches tabs, and between them the create disc — a note on the
 * Dashboard (long-press it for the other kinds), a folder on Branches.
 *
 * A selected tab never relies on its fill alone: its icon turns `accent-ink`, and the Dashboard
 * tab's grid fills in (outlined only while idle, as the design system asks of a first tab).
 */
@Composable
internal fun IslandBottomBar(
    tab: HomeTab,
    onTabSelected: (HomeTab) -> Unit,
    onAddClick: () -> Unit,
    onAddLongPress: () -> Unit
) {
    IslandRow {
        TabPill(
            icon = if (tab == HomeTab.DASHBOARD) Icons.Default.GridView else Icons.Outlined.GridView,
            label = "Main",
            selected = tab == HomeTab.DASHBOARD,
            onClick = { onTabSelected(HomeTab.DASHBOARD) }
        )
        CreateDisc(
            icon = if (tab == HomeTab.BRANCHES) Icons.Default.CreateNewFolder else Icons.Default.Add,
            label = if (tab == HomeTab.BRANCHES) "Add Folder" else "Add Note",
            onClick = onAddClick,
            onLongClick = onAddLongPress
        )
        TabPill(
            icon = Icons.Default.AccountTree,
            label = "Tree",
            selected = tab == HomeTab.BRANCHES,
            onClick = { onTabSelected(HomeTab.BRANCHES) }
        )
    }
}

/**
 * While a session is open — Assign Mode, arranging pinned notes — the island's pieces swap for
 * Cancel (`danger`) and Accept (`primary`): the same glass pills, the same place.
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
            fill = Glass.surface,
            content = c.dangerInk,
            ring = c.dangerInk,
            onClick = onCancel
        )
        ActionPill(
            icon = Icons.Default.Done,
            label = "Accept",
            fill = Glass.accent,
            content = c.onAccent,
            ring = null,
            onClick = onAccept
        )
    }
}

@Composable
private fun IslandRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.widthIn(max = IslandWidth),
        horizontalArrangement = Arrangement.spacedBy(PieceGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun RowScope.TabPill(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val c = OrigamiAccents.colors
    Box(
        modifier = Modifier
            .weight(1f, fill = false)
            .widthIn(min = TabPillMinWidth, max = TabPillMaxWidth)
            .width(TabPillMaxWidth)
            .height(IslandPiece)
            .glass(Glass.surface, CircleShape)
            .semantics { this.selected = selected; role = Role.Tab }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) c.accentInk else c.inkMuted, modifier = Modifier.size(30.dp))
    }
}

/**
 * The create disc: frosted `glass-accent`, `on-accent` icon. Its own gestures rather than a
 * FloatingActionButton: the FAB's internal clickable would swallow the long press.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CreateDisc(icon: ImageVector, label: String, onClick: () -> Unit, onLongClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(CreateDisc)
            .glass(Glass.accent, CircleShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, role = Role.Button),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = OrigamiAccents.onAccent, modifier = Modifier.size(35.dp))
    }
}

/** A labelled glass pill of the island: an icon and a Title Case verb in the `button` style. */
@Composable
private fun RowScope.ActionPill(
    icon: ImageVector,
    label: String,
    fill: GlassFill,
    content: Color,
    ring: Color?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .weight(1f)
            .height(IslandPiece)
            .glass(fill, CircleShape)
            .then(if (ring != null) Modifier.border(1.5.dp, ring, CircleShape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = content, style = OxygenType.button)
    }
}
