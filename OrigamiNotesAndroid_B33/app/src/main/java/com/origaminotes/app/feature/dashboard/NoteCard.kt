package com.origaminotes.app.feature.dashboard

import com.origaminotes.app.feature.editor.tasks.MiniTaskBoard
import com.origaminotes.app.feature.canvas.CanvasPreview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.ui.material3.RichText
import com.origaminotes.app.ui.common.TaskPanel
import com.origaminotes.app.ui.common.noteBounds
import com.origaminotes.app.ui.common.rectInRoot
import com.origaminotes.app.ui.common.rememberLinkColors
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.NoteType
import com.origaminotes.core.model.PinSize
import com.origaminotes.core.model.TaskLayout
import java.time.LocalTime

/**
 * A note on the Dashboard.
 *
 * Ordinary cards grow with their content and preview [previewItems] list or task items. A pinned
 * card has a fixed [height] from its [size], and its preview fills exactly the room left under the
 * title — as many whole items, or lines of text, as fit; never one cut in half.
 *
 * [interactive] off while arranging: a tap must not open the note mid-arrangement.
 */
@Composable
fun NoteCard(
    note: Note,
    onClick: () -> Unit,
    onLongPress: (touchInRoot: Offset, cardBoundsInRoot: Rect) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    height: Dp? = null,
    size: PinSize? = null,
    interactive: Boolean = true,
    previewItems: Int = 2,
    taskPlacement: CompletedPlacement = CompletedPlacement.DEFAULT,
    listPlacement: CompletedPlacement = CompletedPlacement.DEFAULT
) {
    val bgColor = MaterialTheme.colorScheme.surface
    var cardBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

    Card(
        modifier = modifier
            // Opening the note grows this card into the editor (and closing shrinks it back).
            .noteBounds(note.id)
            .fillMaxWidth()
            .then(if (height != null) Modifier.height(height) else Modifier)
            .onGloballyPositioned { cardBoundsInRoot = it.rectInRoot() }
            .then(
                if (!interactive) Modifier else Modifier.pointerInput(note.id) {
                    detectTapGestures(
                        onTap = { onClick() },
                        onLongPress = { localOffset ->
                            onLongPress(cardBoundsInRoot.topLeft + localOffset, cardBoundsInRoot)
                        }
                    )
                }
            ),
        shape     = RoundedCornerShape(12.dp),
        colors    = CardDefaults.cardColors(containerColor = bgColor),
        border    = if (note.isPinned) BorderStroke(1.dp, OrigamiAccents.colors.attention) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(if (height != null) 10.dp else 12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (note.title.isNotEmpty()) {
                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        // One line in a Wide tile: its one row is for the content.
                        maxLines = if (size == PinSize.WIDE) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (note.isPinned) {
                    Icon(Icons.Default.PushPin, "Pinned", tint = OrigamiAccents.colors.attentionInk, modifier = Modifier.size(16.dp))
                }
            }
            if (note.title.isNotEmpty()) Spacer(modifier = Modifier.height(6.dp))
            if (height != null) {
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    NotePreview(note, limit = null, room = maxHeight, taskPlacement, listPlacement, size)
                }
            } else {
                NotePreview(note, limit = previewItems, room = null, taskPlacement, listPlacement)
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

/** Preview row heights, and the gaps between rows: what "how many fit" is counted in. */
private val TaskPreviewRow = 40.dp
private val TaskPreviewGap = 6.dp
private val ListPreviewRow = 26.dp
private val ListPreviewGap = 2.dp

/** Whole rows of [row] (with [gap] between) that fit in [room]; at least one. */
private fun rowsThatFit(room: Dp, row: Dp, gap: Dp): Int =
    ((room + gap) / (row + gap)).toInt().coerceAtLeast(1)

/**
 * A card's body. Either [limit] items/lines, or — for a pinned tile — as many as fit in [room].
 * Lists and task boards show their items the way the note itself orders them; text is rendered,
 * not stripped, so bold, colours and links survive into the preview.
 */
@Composable
private fun NotePreview(
    note: Note,
    limit: Int?,
    room: Dp?,
    taskPlacement: CompletedPlacement,
    listPlacement: CompletedPlacement,
    size: PinSize? = null
) {
    val type = NoteType.of(note)
    if (type.holdsCanvas) {
        CanvasPreview(note, room)
    } else if (type.holdsTasks) {
        val layout = type.taskLayout ?: TaskLayout.CHECKLIST
        val placement = if (layout == TaskLayout.CHECKLIST) listPlacement else taskPlacement
        // Recomputed per composition rather than kept in state: the card only needs to be right
        // when it is drawn, and a ticking clock across the whole grid would not earn its cost.
        val nowMinute = LocalTime.now().let { it.hour * 60 + it.minute }
        val ordered = remember(note.blocks, layout, placement, nowMinute) {
            NoteBlocks.previewTasks(NoteBlocks.tasksOf(note.blocks), layout, placement, nowMinute)
        }
        if (ordered.isEmpty()) {
            Text(
                "No tasks yet",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
            return
        }
        // A Task board pinned at Full shows itself: its tiles, as inside the note.
        if (layout == TaskLayout.PANELS && size == PinSize.FULL && room != null) {
            MiniTaskBoard(ordered, placement)
            return
        }
        val isList = layout == TaskLayout.CHECKLIST
        val count = limit ?: room?.let {
            if (isList) rowsThatFit(it, ListPreviewRow, ListPreviewGap) else rowsThatFit(it, TaskPreviewRow, TaskPreviewGap)
        } ?: 1
        Column(verticalArrangement = Arrangement.spacedBy(if (isList) ListPreviewGap else TaskPreviewGap)) {
            ordered.take(count).forEach { task ->
                if (isList) {
                    ListPreviewRow(task)
                } else {
                    // Read-only: no callbacks, so the panel neither ticks off nor navigates from here.
                    TaskPanel(
                        task = task,
                        modifier = Modifier.height(TaskPreviewRow),
                        showTime = type.showsTaskTime
                    )
                }
            }
        }
    } else if (note.content.isNotEmpty()) {
        val bodyStyle = MaterialTheme.typography.bodyMedium
        val lineHeight = with(LocalDensity.current) { bodyStyle.lineHeight.toDp() }
        val maxLines = limit?.let { 15 } ?: room?.let { (it / lineHeight).toInt().coerceAtLeast(1) } ?: 15
        val bodyColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
        val linkColors = rememberLinkColors()
        val previewState = remember(note.blocks, note.content, linkColors) {
            RichTextState().apply {
                setHtml(NoteBlocks.previewHtml(note.blocks, note.content))
                config.linkColorFor = linkColors
                config.linkTextDecoration = TextDecoration.None
            }
        }
        RichText(
            state = previewState,
            style = bodyStyle.copy(color = bodyColor),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** One checklist line in a card: the box, the text, a step in for a sub-item. */
@Composable
private fun ListPreviewRow(task: NoteBlock.Task) {
    Row(
        modifier = Modifier
            .height(ListPreviewRow)
            .padding(start = if (task.indent > 0) 14.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (task.done) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
            contentDescription = null,
            tint = if (task.done) OrigamiAccents.ink else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = task.text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (task.done) 0.55f else 0.85f),
            textDecoration = if (task.done) TextDecoration.LineThrough else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
