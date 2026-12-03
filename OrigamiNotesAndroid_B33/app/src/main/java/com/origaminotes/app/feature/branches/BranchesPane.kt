package com.origaminotes.app.feature.branches

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.logic.TreeArrange
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note

/**
 * The Branches tab: the folder tree. Everything about arranging it — reordering, nesting, taking a
 * row out of its folder — is done by holding a row and dragging it; see [FolderTreeView].
 */
@Composable
fun BranchesPane(
    folders: List<Folder>,
    notes: List<Note>,
    onFolderClick: (Folder) -> Unit,
    onNoteClick: (Long) -> Unit,
    /** A row was long-pressed: its anchor and bounds place the menu and the spotlight. */
    onContextFolder: (folder: Folder, anchor: Offset, bounds: Rect) -> Unit,
    onContextNote: (note: Note, anchor: Offset, bounds: Rect) -> Unit,
    /** A row dragged to a new place: saved at once. */
    onArrange: (key: TreeArrange.Key, spot: TreeArrange.Spot) -> Unit,
    onDragStarted: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Branches",
            color = MaterialTheme.colorScheme.onBackground,
            style = OxygenType.screenTitle,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        FolderTreeView(
            folders = folders,
            notes = notes,
            onFolderClick = onFolderClick,
            onNoteClick = onNoteClick,
            onLongPress = onContextFolder,
            onNoteLongPress = onContextNote,
            onArrange = onArrange,
            onDragStarted = onDragStarted
        )
    }
}
