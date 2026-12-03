package com.origaminotes.app.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.core.logic.FolderTree
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.matches

// Type-to-filter pickers. One dialog, three uses, so choosing a folder for a note, a note to link
// to and a target for a widget are the same interaction.

/** One suggestion in a picker. [isCurrent] marks the choice already in effect. */
private class PickerRow(
    val label: String,
    val subtitle: String?,
    val isCurrent: Boolean = false,
    val onClick: () -> Unit
)

/** [rows] is what [query] leaves; when it leaves nothing, [emptyMessage] says why. */
@Composable
private fun PickerDialog(
    title: String,
    placeholder: String,
    icon: ImageVector,
    query: String,
    onQueryChange: (String) -> Unit,
    rows: List<PickerRow>,
    emptyMessage: String,
    onDismiss: () -> Unit
) {
    OxygenDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    leadingIcon = { Icon(icon, null, tint = OrigamiAccents.ink) },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))

                if (rows.isEmpty()) {
                    Text(
                        emptyMessage,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        rows.forEach { PickerRowView(icon, it) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { DialogCancelButton(onDismiss) }
    )
}

@Composable
private fun PickerRowView(icon: ImageVector, row: PickerRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = row.onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon, null,
            tint = OrigamiAccents.ink.copy(alpha = if (row.isCurrent) 1f else 0.6f),
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                row.label,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = if (row.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (row.subtitle != null) {
                Text(
                    row.subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (row.isCurrent) {
            Icon(Icons.Default.Check, "Current folder", tint = OrigamiAccents.ink, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * Folders whose path contains [query], each with its path, sorted by it. Matching the whole path,
 * not just the leaf name, lets "Food" surface "Food / Meat".
 */
@Composable
private fun rememberFolderMatches(folders: List<Folder>, query: String): List<Pair<Folder, String>> {
    val paths = remember(folders) { folders.map { it to FolderTree.path(it, folders) } }
    return remember(paths, query) {
        val q = query.trim().lowercase()
        paths.filter { (_, path) -> q.isEmpty() || path.lowercase().contains(q) }.sortedBy { it.second }
    }
}

private fun folderRow(folder: Folder, path: String, isCurrent: Boolean, onClick: () -> Unit) = PickerRow(
    label = folder.name,
    // A root folder's path is just its name; saying it twice adds nothing.
    subtitle = path.takeIf { it != folder.name },
    isCurrent = isCurrent,
    onClick = onClick
)

/** Moves [note] to a folder, or to Home — "no folder" — with `null`. */
@Composable
fun AssignFolderDialog(
    note: Note,
    folders: List<Folder>,
    onAssign: (Folder?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val matches = rememberFolderMatches(folders, query)
    val homeMatches = query.isBlank() || "home".contains(query.trim().lowercase())

    PickerDialog(
        title = "Move to Folder",
        placeholder = "Folder name…",
        icon = Icons.Default.Folder,
        query = query,
        onQueryChange = { query = it },
        rows = buildList {
            if (homeMatches) {
                add(PickerRow("Home", "No folder", isCurrent = note.folderId == null) { onAssign(null) })
            }
            matches.forEach { (folder, path) ->
                add(folderRow(folder, path, isCurrent = note.folderId == folder.id) { onAssign(folder) })
            }
        },
        emptyMessage = "No folder matches \"${query.trim()}\"",
        onDismiss = onDismiss
    )
}

/** Picks a folder — for a widget to show. Unlike [AssignFolderDialog] there is no note and no Home. */
@Composable
fun SelectFolderDialog(
    folders: List<Folder>,
    title: String,
    onSelect: (Folder) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val matches = rememberFolderMatches(folders, query)

    PickerDialog(
        title = title,
        placeholder = "Folder name…",
        icon = Icons.Default.Folder,
        query = query,
        onQueryChange = { query = it },
        rows = matches.map { (folder, path) -> folderRow(folder, path, isCurrent = false) { onSelect(folder) } },
        emptyMessage = if (folders.isEmpty()) "No folders yet" else "No folder matches \"${query.trim()}\"",
        onDismiss = onDismiss
    )
}

/**
 * Picks a note — to link to, or for a widget to show.
 *
 * [excludeNoteId] drops the note being edited: a note linking to itself is never useful.
 */
@Composable
fun SelectNoteDialog(
    notes: List<Note>,
    excludeNoteId: Long?,
    onSelect: (Note) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val matches = remember(notes, query, excludeNoteId) {
        val q = query.trim().lowercase()
        notes
            .filter { it.id != excludeNoteId && it.matches(q) }
            .sortedByDescending { it.modifiedAt }
    }

    PickerDialog(
        title = "Link to Note",
        placeholder = "Note title…",
        icon = Icons.Default.Description,
        query = query,
        onQueryChange = { query = it },
        rows = matches.map { note ->
            PickerRow(
                label = note.title.ifBlank { "(Untitled)" },
                subtitle = note.content.replace('\n', ' ').trim().takeIf { it.isNotBlank() }?.take(60),
                onClick = { onSelect(note) }
            )
        },
        emptyMessage = if (query.isBlank()) "No other notes yet" else "No note matches \"${query.trim()}\"",
        onDismiss = onDismiss
    )
}
