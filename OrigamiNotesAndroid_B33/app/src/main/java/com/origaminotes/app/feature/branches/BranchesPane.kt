package com.origaminotes.app.feature.branches

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.feature.branches.assign.AssignModeList
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note

/**
 * The Branches tab: the folder tree to browse, or — in Assign Mode — the same folders as panels
 * to rearrange. The mode and its working data belong to the screen above; this only shows them.
 */
@Composable
fun BranchesPane(
    folders: List<Folder>,
    notes: List<Note>,
    isAssignMode: Boolean,
    onEnterAssignMode: () -> Unit,
    onFolderClick: (Folder) -> Unit,
    onNoteClick: (Long) -> Unit,
    /** A row was long-pressed: its anchor and bounds place the menu and the spotlight. */
    onContextFolder: (folder: Folder, anchor: Offset, bounds: Rect) -> Unit,
    onContextNote: (note: Note, anchor: Offset, bounds: Rect) -> Unit,
    // Assign Mode: the session's working data and what a drop reports back.
    noteAssignments: Map<Long, Long?>,
    onFoldersChange: (List<Folder>) -> Unit,
    onNoteAssign: (noteId: Long, folderId: Long?) -> Unit,
    onNoteSortOrdersChange: (Map<Long, Long>) -> Unit,
    // Outside Assign Mode: a row dragged onto a folder (or the top level) moves at once.
    onMoveFolder: (folder: Folder, parentId: Long?) -> Unit,
    onMoveNote: (note: Note, folderId: Long?) -> Unit,
    onDragStarted: () -> Unit
) {
    if (isAssignMode) {
        AssignModeList(
            folders = folders,
            notes = notes,
            noteAssignments = noteAssignments,
            onFoldersChange = onFoldersChange,
            onNoteAssign = onNoteAssign,
            onNoteSortOrdersChange = onNoteSortOrdersChange
        )
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Branches",
                    color = MaterialTheme.colorScheme.onBackground,
                    style = OxygenType.screenTitle,
                    modifier = Modifier.weight(1f)
                )
                AssignButton(onEnterAssignMode)
            }
            FolderTreeView(
                folders = folders,
                notes = notes,
                onFolderClick = onFolderClick,
                onNoteClick = onNoteClick,
                onLongPress = onContextFolder,
                onNoteLongPress = onContextNote,
                onMoveFolder = onMoveFolder,
                onMoveNote = onMoveNote,
                onDragStarted = onDragStarted
            )
        }
    }
}

/** The tonal button that switches into Assign Mode (Vision Button `tonal`). */
@Composable
private fun AssignButton(onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(10.dp), color = OrigamiAccents.tonalContainer) {
        val foreground = OrigamiAccents.onTonalContainer
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Default.OpenWith, null, tint = foreground, modifier = Modifier.size(16.dp))
            Text("Assign", color = foreground, style = OxygenType.label)
        }
    }
}
