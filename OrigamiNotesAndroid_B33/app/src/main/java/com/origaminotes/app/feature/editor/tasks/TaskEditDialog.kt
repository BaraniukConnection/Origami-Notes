package com.origaminotes.app.feature.editor.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.TaskImportance

/** Snapping tasks to quarter hours keeps the grid readable and the maths exact. */
private const val SNAP_MINUTES = 15

@Composable
internal fun TaskEditDialog(
    task: NoteBlock.Task,
    isNew: Boolean,
    showTime: Boolean,
    showImportance: Boolean,
    onConfirm: (NoteBlock.Task) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(task.id) { mutableStateOf(task.text) }
    var start by remember(task.id) { mutableStateOf(task.startMinute) }
    var duration by remember(task.id) { mutableStateOf(task.durationMinutes) }
    var importance by remember(task.id) { mutableStateOf(task.importance) }

    OxygenDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(if (isNew) "New task" else "Edit task") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = {
                        Text("What needs doing?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                if (showImportance) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Importance",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TaskImportance.entries.forEach { option ->
                            val selected = option == importance
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) OxygenAccent else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.clickable { importance = option }
                            ) {
                                Text(
                                    option.label,
                                    color = if (selected) OrigamiAccents.onAccent
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                // Without a time table the steppers would be editing numbers nothing displays.
                if (showTime) {
                    Spacer(Modifier.height(16.dp))

                    StepperRow(
                        label = "Starts",
                        value = NoteBlocks.formatTime(start),
                        onDecrease = { start = (start - SNAP_MINUTES).coerceAtLeast(0) },
                        onIncrease = {
                            start = (start + SNAP_MINUTES).coerceAtMost(NoteBlock.DAY_MINUTES - SNAP_MINUTES)
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    StepperRow(
                        label = "Lasts",
                        value = durationLabel(duration),
                        onDecrease = { duration = (duration - SNAP_MINUTES).coerceAtLeast(SNAP_MINUTES) },
                        onIncrease = {
                            duration = (duration + SNAP_MINUTES).coerceAtMost(NoteBlock.DAY_MINUTES - start)
                        }
                    )
                }
            }
        },
        confirmButton = {
            OxygenButton(
                text = if (isNew) "Add" else "Save",
                variant = ButtonVariant.Primary,
                onClick = {
                    onConfirm(
                        task.copy(
                            text = text.trim(),
                            importance = importance,
                            startMinute = start,
                            // Never let a task run past midnight.
                            durationMinutes = duration.coerceAtMost(NoteBlock.DAY_MINUTES - start)
                        )
                    )
                }
            )
        },
        dismissButton = {
            if (!isNew) {
                TextButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, null, tint = OrigamiAccents.colors.dangerInk, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete", color = OrigamiAccents.colors.dangerInk, style = OxygenType.button)
                }
            }
            DialogCancelButton(onDismiss)
        }
    )
}

private fun durationLabel(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "${m}m"
        m == 0 -> "${h}h"
        else -> "${h}h ${m}m"
    }
}

@Composable
private fun StepperRow(
    label: String,
    value: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepperButton("−", onDecrease)
            Text(
                value,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.width(76.dp),
                textAlign = TextAlign.Center
            )
            StepperButton("+", onIncrease)
        }
    }
}

@Composable
private fun StepperButton(symbol: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .background(OxygenAccent.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = OrigamiAccents.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}
