package com.origaminotes.app.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridView
import androidx.compose.ui.graphics.vector.ImageVector
import com.origaminotes.core.model.NoteType

/**
 * Icon for a note kind. Lives here rather than on the enum so the data layer stays free of
 * Compose types; it is the only other place a new kind has to be registered.
 */
val NoteType.icon: ImageVector
    get() = when (this) {
        NoteType.TEXT -> Icons.Default.Description
        NoteType.TASK_LIST -> Icons.Default.Checklist
        NoteType.TASK -> Icons.Default.GridView
        NoteType.LIST -> Icons.AutoMirrored.Filled.FormatListBulleted
        NoteType.DRAW -> Icons.Default.Brush
        NoteType.WHITEBOARD -> Icons.Default.Dashboard
    }
