package com.origaminotes.app.feature.editor.tasks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.ui.common.TaskPanel
import com.origaminotes.core.model.NoteBlock

/** Height of one hour on the grid. Everything else is derived from it. */
private val HourHeight = 64.dp
private val GutterWidth = 52.dp

/** Hours down the side, tasks placed at their time. */
@Composable
internal fun TaskTimeGrid(
    tasks: List<NoteBlock.Task>,
    onToggleDone: (NoteBlock.Task) -> Unit,
    onAddAt: (hour: Int) -> Unit,
    onEdit: (NoteBlock.Task) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(modifier = Modifier.fillMaxWidth().height(HourHeight * 24)) {
            Column(modifier = Modifier.fillMaxSize()) {
                repeat(24) { hour ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HourHeight)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) { onAddAt(hour) }
                    ) {
                        Text(
                            text = "%02d:00".format(hour),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            modifier = Modifier.width(GutterWidth).padding(top = 2.dp, end = 8.dp),
                            textAlign = TextAlign.End
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                            )
                        }
                    }
                }
            }
            tasks.forEach { task ->
                TaskPanel(
                    task = task,
                    modifier = Modifier
                        .offset(x = GutterWidth, y = HourHeight * (task.startMinute / 60f))
                        .padding(end = 8.dp)
                        // A very short task still needs a tappable body.
                        .height((HourHeight * (task.durationMinutes / 60f)).coerceAtLeast(28.dp)),
                    onToggleDone = { onToggleDone(task) },
                    onClick = { onEdit(task) }
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
