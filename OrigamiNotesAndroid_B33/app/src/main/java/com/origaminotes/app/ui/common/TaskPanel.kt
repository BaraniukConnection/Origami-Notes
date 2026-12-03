package com.origaminotes.app.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.model.NoteBlock

/**
 * One task rendered as a panel. Shared by the day grid and the Dashboard preview so a task looks
 * the same wherever it appears.
 *
 * Both callbacks are optional: with neither, the panel is a read-only display (the checkbox stays
 * fully coloured rather than greyed, since it is showing state, not offering a disabled control).
 */
@Composable
fun TaskPanel(
    task: NoteBlock.Task,
    modifier: Modifier = Modifier,
    /** Off for task lists without a time table — the times exist but mean nothing there. */
    showTime: Boolean = true,
    onToggleDone: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = if (task.done) MaterialTheme.colorScheme.surfaceVariant else OrigamiAccents.tile
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = task.done,
                onCheckedChange = onToggleDone?.let { toggle -> { toggle() } },
                colors = CheckboxDefaults.colors(
                    checkedColor = OxygenAccent,
                    checkmarkColor = OrigamiAccents.onAccent
                ),
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.text.ifBlank { "(Untitled task)" },
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showTime) {
                    Text(
                        text = "${NoteBlocks.formatTime(task.startMinute)}–${NoteBlocks.formatTime(task.endMinute)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
