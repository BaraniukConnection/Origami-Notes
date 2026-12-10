package com.origaminotes.app.feature.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.android.awaitFrame
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.ui.common.ButtonVariant
import com.origaminotes.app.ui.common.DialogCancelButton
import com.origaminotes.app.ui.common.DialogTitle
import com.origaminotes.app.ui.common.OxygenButton
import com.origaminotes.app.ui.common.OxygenDialog
import com.origaminotes.app.ui.common.dialogFieldColors
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.logic.normalizeUrl

/** Prompts for a web address to attach to the current selection. */
@Composable
fun WebLinkDialog(
    onConfirm: (url: String) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Link to Web Page",
    confirmLabel: String = "Add Link"
) {
    var url by remember { mutableStateOf("") }
    val trimmed = url.trim()
    // Anything with a dot and no spaces is close enough — normalisation adds the scheme.
    val isValid = trimmed.contains('.') && !trimmed.contains(' ')
    // The dialog is drawn in the app's own window, so the caret would stay in the note: the
    // address field takes it, and the keyboard follows.
    val focus = remember { FocusRequester() }

    OxygenDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(title) },
        text = {
            // Here, inside the field's own slot: the dialog host composes it elsewhere and later
            // than this function, and a request before the field is attached throws.
            LaunchedEffect(Unit) {
                awaitFrame()
                runCatching { focus.requestFocus() }
            }
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                placeholder = {
                    Text("example.com/page", color = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                leadingIcon = { Icon(Icons.Default.Language, null, tint = OrigamiAccents.ink) },
                singleLine = true,
                colors = dialogFieldColors(),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
        },
        confirmButton = {
            OxygenButton(
                text = confirmLabel,
                onClick = { if (isValid) onConfirm(normalizeUrl(trimmed)) },
                variant = ButtonVariant.Primary,
                enabled = isValid
            )
        },
        dismissButton = { DialogCancelButton(onDismiss) }
    )
}

/**
 * What a tapped link offers: Open, and — for a link in the note's own text — Edit and Remove
 * (B38). Open has an opt-out; it is reversible from Settings, so a user who ticks it by reflex is
 * not stuck with it. With the opt-out on, the same Edit is reached from the toolbar's link button.
 *
 * No Cancel: three actions already fill the row, and a tap outside or Back closes it.
 */
@Composable
fun ConfirmOpenLinkDialog(
    url: String,
    isNoteLink: Boolean,
    onConfirm: (dontAskAgain: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null
) {
    var dontAskAgain by remember { mutableStateOf(false) }

    OxygenDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(if (isNoteLink) "Open Linked Note?" else "Open Link?") },
        text = {
            Column {
                Text(
                    text = if (isNoteLink) "This will leave the note you are editing." else url,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { dontAskAgain = !dontAskAgain }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = dontAskAgain,
                        onCheckedChange = { dontAskAgain = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = OxygenAccent,
                            checkmarkColor = OrigamiAccents.onAccent
                        )
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Don't ask again",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp
                    )
                }
            }
        },
        confirmButton = {
            OxygenButton("Open", { onConfirm(dontAskAgain) }, ButtonVariant.Primary)
        },
        dismissButton = {
            if (onEdit == null && onRemove == null) {
                DialogCancelButton(onDismiss)
            } else {
                if (onRemove != null) OxygenButton("Remove", onRemove, ButtonVariant.Danger)
                if (onEdit != null) OxygenButton("Edit", onEdit, ButtonVariant.Quiet)
            }
        }
    )
}

/**
 * Edits a link that is already in the text (B38): the words it reads and where it points. A web
 * link's address is a field; a note link names its note, with Change to pick another.
 *
 * The values live with the caller, so they survive the note picker opening over this dialog.
 */
@Composable
fun EditLinkDialog(
    text: String,
    onTextChange: (String) -> Unit,
    url: String,
    onUrlChange: (String) -> Unit,
    /** The linked note's title for a note link; null for a web link. */
    noteTitle: String?,
    onChangeNote: () -> Unit,
    onSave: (text: String, url: String) -> Unit,
    onDismiss: () -> Unit
) {
    val isNoteLink = noteTitle != null
    val trimmedUrl = url.trim()
    val urlValid = isNoteLink || (trimmedUrl.contains('.') && !trimmedUrl.contains(' '))
    val valid = text.isNotBlank() && urlValid

    OxygenDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle("Edit Link") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    label = { Text("Text") },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isNoteLink) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Description, null, tint = OrigamiAccents.ink, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            noteTitle.orEmpty().ifBlank { "Untitled" },
                            style = OxygenType.body,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        OxygenButton("Change", onChangeNote, ButtonVariant.Quiet)
                    }
                } else {
                    OutlinedTextField(
                        value = url,
                        onValueChange = onUrlChange,
                        label = { Text("Address") },
                        leadingIcon = { Icon(Icons.Default.Language, null, tint = OrigamiAccents.ink) },
                        singleLine = true,
                        colors = dialogFieldColors(),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            OxygenButton(
                text = "Save",
                onClick = { if (valid) onSave(text, if (isNoteLink) url else normalizeUrl(trimmedUrl)) },
                variant = ButtonVariant.Primary,
                enabled = valid
            )
        },
        dismissButton = { DialogCancelButton(onDismiss) }
    )
}
