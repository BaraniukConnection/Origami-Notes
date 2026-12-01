package com.origaminotes.app.feature.editor.tasks

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.common.FitText
import com.origaminotes.app.ui.common.FitTextDefaults
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.TaskImportance

/** A miniature on a Dashboard card steps through the small sizes only. */
private val CompactSteps = listOf(OxygenType.title, OxygenType.label, OxygenType.caption, OxygenType.micro)

/** The tile's corners: `radius-sm`. */
internal val TaskTileShape = RoundedCornerShape(10.dp)

/** Importance is the outline: none for Normal, `attention` for Medium, `danger` for Critical. */
@Composable
internal fun importanceOutline(importance: TaskImportance): Color? = when (importance) {
    TaskImportance.NORMAL -> null
    TaskImportance.MEDIUM -> OrigamiAccents.colors.attention
    TaskImportance.CRITICAL -> OrigamiAccents.colors.danger
}

/**
 * One tile of the Task board. Its text takes the largest type step that fits the tile whole
 * ([FitText]); importance draws only the outline, and Critical adds a small `!` so the meaning
 * never rests on colour alone. [compact] is the miniature drawn on a Dashboard card.
 */
@Composable
internal fun TaskBoardTile(
    task: NoteBlock.Task,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onToggleDone: (() -> Unit)? = null
) {
    val c = OrigamiAccents.colors
    val outline = importanceOutline(task.importance)
    val border: Dp = if (compact) 1.5.dp else 2.dp
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (outline != null) Modifier.border(border, outline, TaskTileShape) else Modifier),
        shape = TaskTileShape,
        color = if (task.done) c.surfaceVariant else c.accentTile
    ) {
        Column(Modifier.fillMaxSize().padding(if (compact) 4.dp else 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = task.done,
                    onCheckedChange = onToggleDone?.let { toggle -> { toggle() } },
                    colors = CheckboxDefaults.colors(checkedColor = OxygenAccent, checkmarkColor = OrigamiAccents.onAccent),
                    modifier = Modifier.size(if (compact) 16.dp else 28.dp)
                )
                Spacer(Modifier.weight(1f))
                if (task.description.isNotEmpty()) {
                    Icon(
                        Icons.AutoMirrored.Filled.Notes, contentDescription = "Has a description",
                        tint = c.inkMuted, modifier = Modifier.size(if (compact) 10.dp else 16.dp)
                    )
                }
                if (task.importance == TaskImportance.CRITICAL) {
                    Icon(
                        Icons.Default.PriorityHigh, contentDescription = "Critical",
                        tint = c.dangerInk, modifier = Modifier.size(if (compact) 10.dp else 18.dp)
                    )
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = if (compact) 2.dp else 6.dp)) {
                FitText(
                    text = task.text.ifBlank { "(Untitled task)" },
                    color = c.ink,
                    decoration = if (task.done) TextDecoration.LineThrough else null,
                    steps = if (compact) CompactSteps else FitTextDefaults.steps,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
