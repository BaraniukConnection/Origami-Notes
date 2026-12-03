package com.origaminotes.app.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note

// The pieces every dialog in the app is assembled from, so they all look like one family.

/** A dialog's title: `screen-title` in `accent-ink` — `danger-ink` when it asks before deleting. */
@Composable
fun DialogTitle(text: String, danger: Boolean = false) {
    val c = OrigamiAccents.colors
    Text(text, color = if (danger) c.dangerInk else c.accentInk, style = OxygenType.screenTitle)
}

@Composable
fun DialogCancelButton(onDismiss: () -> Unit) {
    OxygenButton("Cancel", onDismiss, ButtonVariant.Quiet)
}

/** An outlined field as the dialogs draw it: `ink-muted` outline, `accent-ink` border and caret on focus. */
@Composable
fun dialogFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor   = OrigamiAccents.ink,
    unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedTextColor     = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor   = MaterialTheme.colorScheme.onSurface,
    cursorColor          = OrigamiAccents.ink,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent
)

/**
 * Asks for one line of text — a new folder's name, a new title. A blank answer is never accepted,
 * and the confirm button says so by going hollow (`secondary`).
 */
@Composable
fun NameInputDialog(
    title: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    initialValue: String = "",
    placeholder: String? = null
) {
    var name by remember { mutableStateOf(initialValue) }
    val isEmpty = name.isBlank()

    OxygenDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = placeholder?.let {
                    { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = dialogFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            OxygenButton(
                text = confirmLabel,
                onClick = { if (!isEmpty) onConfirm(name.trim()) },
                variant = if (isEmpty) ButtonVariant.Secondary else ButtonVariant.Primary
            )
        },
        dismissButton = { DialogCancelButton(onDismiss) }
    )
}

/** Asks before something is deleted for good. */
@Composable
fun ConfirmDeleteDialog(title: String, message: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    OxygenDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(title, danger = true) },
        text = { Text(message) },
        confirmButton = { OxygenButton("Delete", onConfirm, ButtonVariant.DangerFill) },
        dismissButton = { DialogCancelButton(onDismiss) }
    )
}

// ── The dialogs themselves ───────────────────────────────────────────────────

@Composable
fun NewFolderDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    NameInputDialog("New Folder", "Create", onConfirm, onDismiss, placeholder = "Folder name…")
}

@Composable
fun RenameFolderDialog(folder: Folder, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    NameInputDialog("Rename Folder", "Rename", onConfirm, onDismiss, initialValue = folder.name)
}

@Composable
fun RenameNoteDialog(note: Note, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    NameInputDialog("Rename Note", "Rename", onConfirm, onDismiss, initialValue = note.title)
}

@Composable
fun DeleteFolderDialog(folder: Folder, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDeleteDialog(
        title = "Delete Folder",
        message = "Delete \"${folder.name}\"? Subfolders will also be deleted. Notes inside will become uncategorized.",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
fun DeleteNoteDialog(note: Note, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val title = note.title.ifBlank { "Untitled" }.let { if (it.length > 40) it.take(40) + "…" else it }
    ConfirmDeleteDialog(
        title = "Delete Note",
        message = "Are you sure you want to delete \"$title\"?",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}
