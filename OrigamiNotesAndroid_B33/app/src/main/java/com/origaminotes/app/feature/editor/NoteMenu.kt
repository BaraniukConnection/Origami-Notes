package com.origaminotes.app.feature.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.origaminotes.app.ui.common.OxygenDropdownMenu
import com.origaminotes.app.ui.theme.OrigamiAccents

/**
 * A note's ⋮ menu (B38): Copy, which takes the whole note — inserts too — as plain text, Export,
 * and Delete. [button] draws the ⋮ itself, which looks different over a canvas.
 */
@Composable
fun NoteMenu(
    canDelete: Boolean,
    onExport: () -> Unit,
    onDelete: () -> Unit,
    /** `null` for a drawing or board: there is no text to take. */
    onCopy: (() -> Unit)? = null,
    button: @Composable (open: () -> Unit) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        button { open = true }
        OxygenDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (onCopy != null) DropdownMenuItem(
                text = { Text("Copy note") },
                leadingIcon = { Icon(Icons.Default.ContentCopy, null, tint = OrigamiAccents.ink) },
                onClick = { open = false; onCopy() }
            )
            DropdownMenuItem(
                text = { Text("Export") },
                leadingIcon = { Icon(Icons.Default.Upload, null, tint = OrigamiAccents.ink) },
                onClick = { open = false; onExport() }
            )
            if (canDelete) DropdownMenuItem(
                text = { Text("Delete", color = OrigamiAccents.colors.dangerInk) },
                leadingIcon = { Icon(Icons.Default.Delete, null, tint = OrigamiAccents.colors.dangerInk) },
                onClick = { open = false; onDelete() }
            )
        }
    }
}
