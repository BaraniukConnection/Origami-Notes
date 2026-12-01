package com.origaminotes.app.feature.branches.assign

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.feature.branches.TreeTextMuted
import com.origaminotes.app.ui.theme.BottomBarInset
import com.origaminotes.app.ui.theme.LocalIsDarkTheme
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.core.logic.FolderTree
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note

/**
 * Assign Mode: every folder as a panel, everything draggable by its ⇱ handle.
 *
 *  - A root panel, held by the handle in its header: reorder it, or drop it on another folder to
 *    nest it there.
 *  - A sub-folder row: reorder it among its siblings, drop it on a folder to nest it, or drag it
 *    out of every panel to make it a root folder.
 *  - A note: drop it on another folder to move it there, or out of every panel to take it Home.
 *  - The chevron › folds a panel's content away.
 *
 * Nothing is saved from here: every change goes up through the callbacks into the session the
 * screen holds, and is written only on Accept. The rules of each drag live in [AssignDragState].
 */
@Composable
fun AssignModeList(
    folders: List<Folder>,
    notes: List<Note>,
    noteAssignments: Map<Long, Long?>,
    onFoldersChange: (List<Folder>) -> Unit,
    onNoteAssign: (noteId: Long, folderId: Long?) -> Unit,
    onNoteSortOrdersChange: (Map<Long, Long>) -> Unit
) {
    val state = remember { AssignDragState(folders) }
    state.notes = notes
    state.noteAssignments = noteAssignments
    state.onFoldersChange = onFoldersChange
    state.onNoteAssign = onNoteAssign
    state.onNoteSortOrdersChange = onNoteSortOrdersChange

    LaunchedEffect(state.folders, notes, noteAssignments) { state.syncRootOrder() }

    val listScroll = rememberScrollState()
    AutoScrollWhileDragging(state, scrollBy = { listScroll.scrollBy(it) })

    val panelColor =
        if (LocalIsDarkTheme.current) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
    val preview = DropPreview(
        icon = if (state.draggedNoteId != null) Icons.Default.Description else Icons.Default.Folder,
        label = state.previewLabel,
        animate = state.dragActive
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.OpenWith, null, tint = OrigamiAccents.ink, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Assign Mode", color = OrigamiAccents.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.weight(1f))
            Text("Hold ⇱ to drag", color = TreeTextMuted, fontSize = 12.sp)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned {
                    state.listTopY = it.positionInRoot().y
                    state.listBoxHeight = it.size.height.toFloat()
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(listScroll)
                    .padding(bottom = BottomBarInset),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val panels = FolderTree.panels(state.folders)
                val rootNotes = state.notesIn(null)

                state.rootOrder.forEach { rootKey ->
                    key(rootKey) {
                        when (rootKey) {
                            is RootKey.OfFolder -> panels.firstOrNull { it.root.id == rootKey.id }?.let { panel ->
                                DropSlot(state.insertsAboveRoot(rootKey), preview, 0.dp, large = true)
                                FolderPanel(state, rootKey, panel, panelColor, preview)
                            }
                            is RootKey.OfNote -> rootNotes.firstOrNull { it.id == rootKey.id }?.let { note ->
                                DropSlot(state.insertsAboveRoot(rootKey), preview, 0.dp, large = true)
                                RootNotePanel(state, rootKey, note, panelColor)
                            }
                        }
                    }
                }

                DropSlot(state.insertsAtRootEnd, preview, 0.dp, large = true)
            }

            DraggedGhost(state)
        }
    }
}

/**
 * Near the top or bottom of the list a held row scrolls it. The targets' bounds are frozen at
 * pick-up, so every search adds [AssignDragState.dragScroll] — how far the content has moved
 * since — and runs again after each step, because the finger may be holding still while the
 * targets go by.
 */
@Composable
private fun AutoScrollWhileDragging(state: AssignDragState, scrollBy: suspend (Float) -> Float) {
    val density = LocalDensity.current
    val edgePx = with(density) { 64.dp.toPx() }
    val stepPx = with(density) { 10.dp.toPx() }
    val ghostHalfPx = with(density) { 28.dp.toPx() }
    // The island bar floats over the bottom of the list, so the list's visible end is above it.
    val barInsetPx = with(density) { BottomBarInset.toPx() }

    val dragActive = state.dragActive
    LaunchedEffect(dragActive) {
        state.dragScroll = 0f
        while (dragActive) {
            val y = ghostHalfPx + state.ghostY
            val top = state.listTopY
            val bottom = state.listTopY + state.listBoxHeight - barInsetPx
            val speed = when {
                y < top + edgePx -> -((top + edgePx - y) / edgePx).coerceAtMost(1f) * stepPx
                // Over the bar a note is being taken Home, so the list holds still there; a folder
                // has no use for the bar and keeps scrolling at full speed.
                state.noteHeld && y > bottom -> 0f
                y > bottom - edgePx -> ((y - (bottom - edgePx)) / edgePx).coerceAtMost(1f) * stepPx
                else -> 0f
            }
            if (speed != 0f) {
                val moved = scrollBy(speed)
                if (moved != 0f) {
                    state.dragScroll += moved
                    state.retarget?.invoke()
                }
            }
            withFrameNanos { }
        }
    }
}

/** The copy of the dragged row that follows the finger, above the list. */
@Composable
private fun DraggedGhost(state: AssignDragState) {
    when (val root = state.draggingRoot) {
        is RootKey.OfFolder -> state.folders.firstOrNull { it.id == root.id && it.parentId == null }?.let {
            DragGhost(Icons.Default.FolderOpen, it.name, state.ghostRootY - state.listTopY, large = true)
        }
        is RootKey.OfNote -> state.notes.firstOrNull { it.id == root.id }?.let {
            DragGhost(Icons.Default.Description, it.displayTitle, state.ghostRootY - state.listTopY, large = true)
        }
        null -> Unit
    }
    state.draggingChildId?.let { id ->
        state.folders.firstOrNull { it.id == id }?.let {
            DragGhost(Icons.Default.Folder, it.name, state.ghostChildY - state.listTopY, large = false)
        }
    }
    state.draggingNoteId?.let { id ->
        state.notes.firstOrNull { it.id == id }?.let {
            DragGhost(Icons.Default.Description, it.displayTitle, state.ghostNoteY - state.listTopY, large = false)
        }
    }
}

/**
 * What a landing slot shows: the dragged thing's icon and name. [animate] is off the moment the
 * drag ends, so the slots vanish at once instead of folding away.
 */
@Immutable
internal data class DropPreview(val icon: ImageVector, val label: String, val animate: Boolean)

internal val Note.displayTitle: String get() = title.ifBlank { "(Untitled)" }
