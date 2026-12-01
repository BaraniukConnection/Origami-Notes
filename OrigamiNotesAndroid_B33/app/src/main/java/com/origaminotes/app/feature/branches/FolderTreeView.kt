package com.origaminotes.app.feature.branches

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import com.origaminotes.app.ui.theme.OrigamiMotion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.ui.common.icon
import com.origaminotes.app.ui.common.rectInRoot
import com.origaminotes.app.ui.theme.BottomBarInset
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteType

private sealed class RootTreeItem {
    data class FolderRoot(val folder: Folder) : RootTreeItem()
    data class NoteRoot(val note: Note) : RootTreeItem()
    val sortKey: Long get() = when (this) {
        is FolderRoot -> folder.sortOrder.toLong()
        is NoteRoot -> note.sortOrder
    }
}

/**
 * The Branches tree: every folder with its sub-folders and notes, and the notes that are in no
 * folder, in the order arranged in Assign Mode. Tap a folder to open it on the Dashboard, tap its
 * chevron to unfold it here.
 */
@Composable
internal fun FolderTreeView(
    folders: List<Folder>,
    notes: List<Note>,
    onFolderClick: (Folder) -> Unit,
    onNoteClick: (Long) -> Unit,
    onLongPress: (folder: Folder, anchor: Offset, bounds: Rect) -> Unit,
    onNoteLongPress: (note: Note, anchor: Offset, bounds: Rect) -> Unit
) {
    val rootItems = remember(folders, notes) {
        // Folders and root notes share one order (see Assign Mode); folders first on a tie.
        (folders.filter { it.parentId == null }.map { RootTreeItem.FolderRoot(it) } +
            notes.filter { it.folderId == null }.map { RootTreeItem.NoteRoot(it) })
            .sortedBy { it.sortKey }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        if (rootItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No folders yet.\nTap + to create one.",
                    color = TreeTextMuted,
                    style = OxygenType.body,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            rootItems.forEach { item ->
                when (item) {
                    is RootTreeItem.FolderRoot -> FolderTreeItem(
                        folder = item.folder,
                        allFolders = folders,
                        allNotes = notes,
                        onFolderClick = onFolderClick,
                        onNoteClick = onNoteClick,
                        onLongPress = onLongPress,
                        onNoteLongPress = onNoteLongPress
                    )
                    is RootTreeItem.NoteRoot -> NoteTreeItem(
                        note = item.note,
                        onClick = { onNoteClick(item.note.id) },
                        onLongPress = onNoteLongPress
                    )
                }
            }
            // Keeps the last folder/note reachable above the floating island bar.
            Spacer(Modifier.height(BottomBarInset))
        }
    }
}

/** A folder row and, unfolded, everything in it — sub-folders first, then its notes. Recursive. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderTreeItem(
    folder: Folder,
    allFolders: List<Folder>,
    allNotes: List<Note>,
    onFolderClick: (Folder) -> Unit,
    onNoteClick: (Long) -> Unit,
    onLongPress: (folder: Folder, anchor: Offset, bounds: Rect) -> Unit,
    onNoteLongPress: (note: Note, anchor: Offset, bounds: Rect) -> Unit
) {
    val children = remember(allFolders, folder.id) {
        allFolders.filter { it.parentId == folder.id }.sortedBy { it.sortOrder }
    }
    val folderNotes = remember(allNotes, folder.id) {
        allNotes.filter { it.folderId == folder.id }
    }
    val hasContent = children.isNotEmpty() || folderNotes.isNotEmpty()

    var expanded by remember { mutableStateOf(false) }
    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = OrigamiMotion.spatial(),
        label = "chevron"
    )
    var rowBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { rowBoundsInRoot = it.rectInRoot() }
                .combinedClickable(
                    onClick = { onFolderClick(folder) },
                    onLongClick = { onLongPress(folder, rowBoundsInRoot.center, rowBoundsInRoot) }
                )
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .padding(horizontal = 4.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = { if (hasContent) expanded = !expanded }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (hasContent) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = TreeTextMuted,
                        modifier = Modifier.size(30.dp).rotate(chevronAngle)
                    )
                }
            }
            Icon(
                imageVector = if (expanded && hasContent) Icons.Default.FolderOpen else Icons.Default.Folder,
                contentDescription = null,
                tint = OrigamiAccents.ink,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = folder.name,
                color = MaterialTheme.colorScheme.onBackground,
                style = OxygenType.treeLabel,
                modifier = Modifier.weight(1f)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(OrigamiMotion.spatial()) + fadeIn(OrigamiMotion.effects()),
            exit = shrinkVertically(OrigamiMotion.spatial()) + fadeOut(OrigamiMotion.effectsFast())
        ) {
            val guide = TreeLineColor
            Box(
                modifier = Modifier
                    .padding(start = 28.dp)
                    .drawBehind {
                        drawLine(
                            color = guide,
                            start = Offset(0f, 0f),
                            end = Offset(0f, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    .padding(start = 8.dp)
            ) {
                Column {
                    children.forEach { child ->
                        FolderTreeItem(
                            folder = child,
                            allFolders = allFolders,
                            allNotes = allNotes,
                            onFolderClick = onFolderClick,
                            onNoteClick = onNoteClick,
                            onLongPress = onLongPress,
                            onNoteLongPress = onNoteLongPress
                        )
                    }
                    folderNotes.forEach { note ->
                        NoteTreeItem(
                            note = note,
                            onClick = { onNoteClick(note.id) },
                            onLongPress = onNoteLongPress
                        )
                    }
                }
            }
        }
    }
}

/** A note row: a leaf of the tree. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteTreeItem(
    note: Note,
    onClick: () -> Unit,
    onLongPress: (note: Note, anchor: Offset, bounds: Rect) -> Unit
) {
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { rowBounds = it.rectInRoot() }
            .combinedClickable(
                onClick = onClick,
                onLongClick = { onLongPress(note, rowBounds.center, rowBounds) }
            )
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(66.dp)) // same width as folder chevron box, empty since notes have no children
        Icon(
            // Same icon the type bubble uses, so the kind is recognisable before opening.
            NoteType.of(note).icon,
            contentDescription = null,
            tint = OrigamiAccents.ink,
            modifier = Modifier.size(36.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = note.title.ifBlank { "(Untitled)" },
            color = MaterialTheme.colorScheme.onBackground,
            style = OxygenType.treeLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
