package com.origaminotes.app.feature.editor.tasks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.TaskLayout
import com.origaminotes.core.model.TaskTileSize
import androidx.compose.ui.geometry.Rect

/**
 * A task-list note body, in whichever arrangement its kind asks for.
 *
 * On the time grid tapping empty space adds a task and tapping one edits it in a dialog; on the
 * Task board a task opens as a card ([TaskCard]). A List is edited in place, row by row — see [ChecklistEditor].
 */
@Composable
fun TaskNoteBody(
    tasks: List<NoteBlock.Task>,
    onTasksChange: (List<NoteBlock.Task>) -> Unit,
    layout: TaskLayout,
    /** Where finished items are shown. The legacy time grid ignores it — time fixes its rows. */
    completedPlacement: CompletedPlacement = CompletedPlacement.DEFAULT,
    /** The Task board's card writes its description with links; the editor provides them. */
    links: TaskCardLinks,
    modifier: Modifier = Modifier
) {
    var editing by remember { mutableStateOf<NoteBlock.Task?>(null) }
    var isNew by remember { mutableStateOf(false) }
    // Where the card grows from: the tapped tile, or nothing for a new task.
    var openedFrom by remember { mutableStateOf(Rect.Zero) }

    fun toggleDone(task: NoteBlock.Task) {
        onTasksChange(tasks.map { if (it.id == task.id) it.copy(done = !it.done) else it })
    }

    fun addAt(startMinute: Int = 9 * 60) {
        editing = NoteBlock.Task(
            order = (tasks.maxOfOrNull { it.order } ?: -1) + 1,
            startMinute = startMinute,
            size = if (layout == TaskLayout.PANELS) TaskTileSize.DEFAULT else null
        )
        isNew = true
        openedFrom = Rect.Zero
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (layout) {
            TaskLayout.TIME_GRID -> TaskTimeGrid(
                tasks = tasks,
                onToggleDone = ::toggleDone,
                onAddAt = { hour -> addAt(hour * 60) },
                onEdit = { editing = it; isNew = false }
            )
            TaskLayout.PANELS -> TaskPanelGrid(
                tasks = tasks,
                completedPlacement = completedPlacement,
                onToggleDone = ::toggleDone,
                onAdd = { addAt() },
                onEdit = { task, bounds -> editing = task; isNew = false; openedFrom = bounds },
                onTasksChange = onTasksChange
            )
            TaskLayout.CHECKLIST -> ChecklistEditor(
                items = tasks,
                completedPlacement = completedPlacement,
                onItemsChange = onTasksChange
            )
        }
    }

    val current = editing
    if (current != null && layout == TaskLayout.PANELS) {
        TaskCard(
            task = current,
            isNew = isNew,
            from = openedFrom,
            links = links,
            onSave = { edited ->
                onTasksChange(if (isNew) tasks + edited else tasks.map { if (it.id == edited.id) edited else it })
                editing = null
            },
            onDelete = {
                onTasksChange(tasks.filterNot { it.id == current.id })
                editing = null
            },
            onDiscard = { editing = null }
        )
    } else editing?.let { task ->
        TaskEditDialog(
            task = task,
            isNew = isNew,
            showTime = layout == TaskLayout.TIME_GRID,
            showImportance = layout == TaskLayout.PANELS,
            onConfirm = { edited ->
                // Land on the first free slot instead of stacking on whatever is already there.
                val updated = edited.copy(
                    startMinute = NoteBlocks.firstFreeStart(
                        tasks = tasks,
                        desiredStart = edited.startMinute,
                        duration = edited.durationMinutes,
                        ignoreId = edited.id
                    )
                )
                onTasksChange(
                    if (isNew) tasks + updated
                    else tasks.map { if (it.id == updated.id) updated else it }
                )
                editing = null
            },
            onDelete = {
                onTasksChange(tasks.filterNot { it.id == task.id })
                editing = null
            },
            onDismiss = { editing = null }
        )
    }
}

/** Without an hour grid there is nothing to tap to create a task, so this stands in for it. */
@Composable
internal fun AddTaskRow(onAdd: () -> Unit, label: String = "+ Add task") {
    Text(
        label,
        color = OrigamiAccents.ink,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onAdd).padding(vertical = 12.dp)
    )
}

/** The line finished items are kept behind, labelled so it reads as a group and not a gap. */
@Composable
internal fun CompletedDivider(count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "$count completed",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
        )
    }
}
