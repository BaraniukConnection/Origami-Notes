package com.origaminotes.app.feature.branches.assign

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.feature.branches.TreeLineColor
import com.origaminotes.app.feature.branches.TreeTextMuted
import com.origaminotes.app.ui.common.dashedOutline
import com.origaminotes.app.ui.common.rectInRoot
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.core.logic.FolderTree
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import kotlin.math.roundToInt

/** How faint a row goes while its ghost is in the finger. */
private const val DraggedAlpha = 0.15f

/**
 * A long press, then a vertical drag. [onDrag] gets the movement and says whether it took it —
 * a row whose drag was refused (another one is already in flight) leaves the gesture alone.
 */
private fun Modifier.dragAfterLongPress(
    key: Any,
    onStart: () -> Unit,
    onDrag: (deltaY: Float) -> Boolean,
    onDrop: () -> Unit,
    onCancel: () -> Unit
): Modifier = pointerInput(key) {
    detectDragGesturesAfterLongPress(
        onDragStart = { onStart() },
        onDrag = { change, delta -> if (onDrag(delta.y)) change.consume() },
        onDragEnd = onDrop,
        onDragCancel = onCancel
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Root folder panel
// ─────────────────────────────────────────────────────────────────────────────

/** A root folder with everything in it: header, sub-folders at any depth, and the notes of each. */
@Composable
internal fun FolderPanel(
    state: AssignDragState,
    rootKey: RootKey.OfFolder,
    panel: FolderTree.Panel,
    color: Color,
    preview: DropPreview
) {
    val id = panel.root.id
    val accent = OrigamiAccents.ink
    val panelNotes = state.notesIn(id)
    val hasContent = panel.subtree.isNotEmpty() || panelNotes.isNotEmpty()
    val isExpanded = state.expandedPanels[id] ?: true
    val contentShown = isExpanded && hasContent
    val dragActive = state.dragActive
    val isDragged = state.draggingRoot == rootKey

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (!dragActive) {
                    val rect = coords.rectInRoot()
                    state.panelBounds[id] = rect
                    state.rootItemBounds[rootKey] = rect
                }
            }
            .graphicsLayer { alpha = if (isDragged) DraggedAlpha else 1f }
            .then(
                when {
                    state.isFolderDropTarget(id) -> Modifier.dashedOutline(accent, 2.dp, 16.dp, dash = 14f, gap = 7f)
                    state.isNoteDropTarget(id) -> Modifier.dashedOutline(accent, 2.dp, 16.dp, dash = 10f, gap = 6f)
                    else -> Modifier
                }
            ),
        shape = RoundedCornerShape(16.dp),
        color = color
    ) {
        Column {
            PanelHeader(state, rootKey, panel.root, isExpanded, hasContent, dragActive)

            // A target whose content is hidden still shows where the drop goes.
            DropSlot(
                visible = !contentShown && (state.endGroup == id || state.noteSlot(id, panelNotes) >= 0),
                preview = preview,
                startPadding = 16.dp
            )

            AnimatedVisibility(
                visible = contentShown,
                enter = expandVertically(tween(200)),
                exit = shrinkVertically(tween(200))
            ) {
                PanelContent(state, panel, panelNotes, preview, dragActive)
            }
        }
    }
}

@Composable
private fun PanelHeader(
    state: AssignDragState,
    rootKey: RootKey.OfFolder,
    folder: Folder,
    isExpanded: Boolean,
    hasContent: Boolean,
    dragActive: Boolean
) {
    val chevronAngle by animateFloatAsState(if (isExpanded) 90f else 0f, tween(200), label = "chevron")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (!dragActive) state.rootHeaderBounds[folder.id] = coords.rectInRoot()
            }
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Chevron: folds the panel's content away. Nothing to fold, no chevron.
        Box(
            modifier = Modifier
                .size(60.dp)
                .then(
                    if (hasContent) Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { state.expandedPanels[folder.id] = !isExpanded } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            if (hasContent) {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(30.dp).rotate(chevronAngle)
                )
            }
        }

        Icon(
            imageVector = if (isExpanded && hasContent) Icons.Default.FolderOpen else Icons.Default.Folder,
            contentDescription = null,
            tint = OrigamiAccents.ink,
            modifier = Modifier.size(30.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            folder.name,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )

        Box(
            modifier = Modifier
                .size(72.dp)
                .dragAfterLongPress(
                    key = rootKey,
                    onStart = { state.startRootFolderDrag(rootKey) },
                    onDrag = { state.dragRootFolder(rootKey, it) },
                    onDrop = { state.dropRootFolder(rootKey) },
                    onCancel = { state.cancelRootDrag(rootKey) }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.OpenWith, "Drag panel",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

/** Inside a panel: its sub-folders, each followed by its own notes, then the root folder's notes. */
@Composable
private fun PanelContent(
    state: AssignDragState,
    panel: FolderTree.Panel,
    panelNotes: List<Note>,
    preview: DropPreview,
    dragActive: Boolean
) {
    val rootId = panel.root.id
    Column(modifier = Modifier.padding(bottom = 6.dp)) {
        val rows = FolderTree.flatten(panel.subtree)
        if (rows.isNotEmpty()) {
            HorizontalDivider(
                color = TreeLineColor,
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            // Where a folder lands when it is nested into a folder, or dropped after its last
            // row: under the last row of that folder's group, at the indent of its sub-folders.
            val endGroup = state.endGroup
            val endRow = endGroup?.let { group ->
                // A folder with no sub-folders ends at its own row.
                lastRowOfEachGroup(rows, state.folders)[group] ?: rows.indexOfFirst { it.first.id == group }
            } ?: -1
            val endDepth =
                if (endGroup == rootId) 0
                else rows.firstOrNull { (folder, _) -> folder.id == endGroup }?.second?.plus(1) ?: 0

            rows.forEachIndexed { index, (child, depth) ->
                val indent = (16 + depth * 24).dp
                DropSlot(state.insertsAboveChild(child), preview, indent)
                SubfolderRow(state, child, depth, indent, dragActive)

                val childNotes = state.notesIn(child.id)
                val noteSlot = state.noteSlot(child.id, childNotes)
                childNotes.forEachIndexed { noteIndex, note ->
                    DropSlot(noteSlot == noteIndex, preview, indent + 16.dp)
                    NoteRow(state, note, startPadding = indent + 16.dp, compact = true, dragActive)
                }
                DropSlot(noteSlot == childNotes.size, preview, indent + 16.dp)

                DropSlot(endRow == index, preview, (16 + endDepth * 24).dp)
            }
        } else {
            DropSlot(state.endGroup == rootId, preview, 16.dp)
        }

        val noteSlot = state.noteSlot(rootId, panelNotes)
        if (panelNotes.isNotEmpty()) {
            HorizontalDivider(
                color = TreeLineColor,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
        panelNotes.forEachIndexed { noteIndex, note ->
            DropSlot(noteSlot == noteIndex, preview, 52.dp)
            NoteRow(state, note, startPadding = 60.dp, compact = false, dragActive)
        }
        DropSlot(noteSlot == panelNotes.size, preview, 52.dp)

        Spacer(Modifier.height(2.dp))
    }
}

/** For every folder that has rows under it in [rows]: the index of the last of them. */
private fun lastRowOfEachGroup(rows: List<Pair<Folder, Int>>, folders: List<Folder>): Map<Long, Int> {
    val parentOf = folders.associate { it.id to it.parentId }
    val last = mutableMapOf<Long, Int>()
    rows.forEachIndexed { index, (folder, _) ->
        var ancestor = folder.parentId
        var hops = 0
        while (ancestor != null && hops++ <= folders.size) {
            last[ancestor] = index
            ancestor = parentOf[ancestor]
        }
    }
    return last
}

// ─────────────────────────────────────────────────────────────────────────────
// Rows inside a panel
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SubfolderRow(
    state: AssignDragState,
    folder: Folder,
    depth: Int,
    startPadding: Dp,
    dragActive: Boolean
) {
    val accent = OrigamiAccents.ink
    val isDragged = state.draggingChildId == folder.id
    val isTarget = state.isFolderDropTarget(folder.id) || state.isNoteDropTarget(folder.id)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (!dragActive) state.childBounds[folder.id] = coords.rectInRoot()
            }
            .graphicsLayer { alpha = if (isDragged) DraggedAlpha else 1f }
            .then(if (isTarget) Modifier.dashedOutline(accent, 1.5.dp, 6.dp, dash = 8f, gap = 4f) else Modifier)
            .padding(start = startPadding, end = 4.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            Icons.Default.Folder, null,
            tint = accent.copy(alpha = if (depth == 0) 0.65f else 0.45f),
            modifier = Modifier.size(if (depth == 0) 24.dp else 21.dp)
        )
        Text(folder.name, color = TreeTextMuted, fontSize = 19.sp, modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(60.dp)
                .dragAfterLongPress(
                    key = folder.id,
                    onStart = { state.startChildDrag(folder.id) },
                    onDrag = { state.dragChild(folder.id, it) },
                    onDrop = { state.dropChild(folder.id) },
                    onCancel = { state.cancelChildDrag(folder.id) }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.OpenWith, "Drag child", tint = TreeTextMuted.copy(alpha = 0.6f), modifier = Modifier.size(24.dp))
        }
    }
}

/**
 * A note inside a panel. The whole row is its handle. [compact] is the smaller cut used under a
 * sub-folder; a note lying directly in the root folder is drawn a size up.
 */
@Composable
private fun NoteRow(
    state: AssignDragState,
    note: Note,
    startPadding: Dp,
    compact: Boolean,
    dragActive: Boolean
) {
    val isDragged = state.draggingNoteId == note.id
    val verticalPadding = if (compact) 8.dp else 12.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (!dragActive) state.noteBounds[note.id] = coords.rectInRoot()
            }
            .graphicsLayer { alpha = if (isDragged) DraggedAlpha else 1f }
            .dragAfterLongPress(
                key = note.id,
                onStart = { state.startNoteDrag(note.id) },
                onDrag = { state.dragNote(note.id, it) },
                onDrop = { state.dropNote(note.id) },
                onCancel = { state.cancelNoteDrag(note.id) }
            )
            .padding(start = startPadding, end = 4.dp, top = verticalPadding, bottom = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        Icon(
            Icons.Default.Description, null,
            tint = OrigamiAccents.ink.copy(alpha = 0.6f),
            modifier = Modifier.size(if (compact) 19.dp else 21.dp)
        )
        Text(
            text = note.displayTitle,
            color = TreeTextMuted,
            fontSize = if (compact) 18.sp else 19.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.Default.OpenWith, null,
            tint = OrigamiAccents.ink.copy(alpha = 0.4f),
            modifier = Modifier.size(if (compact) 21.dp else 24.dp)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Root note
// ─────────────────────────────────────────────────────────────────────────────

/** A note that is in no folder: a top-level row of its own, among the folder panels. */
@Composable
internal fun RootNotePanel(state: AssignDragState, rootKey: RootKey.OfNote, note: Note, color: Color) {
    val dragActive = state.dragActive
    val isDragged = state.draggingRoot == rootKey

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (!dragActive) state.rootItemBounds[rootKey] = coords.rectInRoot()
            }
            .graphicsLayer { alpha = if (isDragged) DraggedAlpha else 1f },
        shape = RoundedCornerShape(16.dp),
        color = color
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Where a folder panel has its chevron: keeps the titles in one column.
            Box(Modifier.size(60.dp))
            Icon(Icons.Default.Description, null, tint = OrigamiAccents.ink, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = note.displayTitle,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .dragAfterLongPress(
                        key = rootKey,
                        onStart = { state.startRootNoteDrag(rootKey) },
                        onDrag = { state.dragRootNote(rootKey, it) },
                        onDrop = { state.dropRootNote(rootKey) },
                        onCancel = { state.cancelRootDrag(rootKey) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.OpenWith, "Drag note", tint = OrigamiAccents.ink.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Ghost
// ─────────────────────────────────────────────────────────────────────────────

/**
 * The dragged row's stand-in under the finger, [y] below the top of the list. [large] for a root
 * row — a panel or a root note; small for a sub-folder or a note from inside a panel.
 */
@Composable
internal fun DragGhost(icon: ImageVector, label: String, y: Float, large: Boolean) {
    val accent = OrigamiAccents.ink
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (large) 0.dp else 4.dp)
            .offset { IntOffset(0, y.roundToInt()) },
        shape = RoundedCornerShape(if (large) 16.dp else 8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (large) 1.5.dp else 1.dp, accent),
        shadowElevation = if (large) 10.dp else 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (large) Modifier.padding(horizontal = 12.dp, vertical = 16.dp)
                    else Modifier.padding(start = 48.dp, end = 14.dp, top = 9.dp, bottom = 9.dp)
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val smallIcon = if (icon == Icons.Default.Description) 17.dp else 19.dp
            Icon(icon, null, tint = accent, modifier = Modifier.size(if (large) 24.dp else smallIcon))
            Text(
                label,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = if (large) 18.sp else 16.sp,
                fontWeight = if (large) FontWeight.SemiBold else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (large) Modifier.weight(1f) else Modifier
            )
            if (large) Icon(Icons.Default.OpenWith, null, tint = accent, modifier = Modifier.size(22.dp))
        }
    }
}
