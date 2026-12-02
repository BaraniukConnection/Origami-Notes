package com.origaminotes.app.widget

import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.text.HtmlCompat
import android.graphics.Bitmap
import androidx.glance.GlanceId
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.ContentScale
import com.origaminotes.app.feature.board.BoardRenderer
import com.origaminotes.app.feature.canvas.canvasPicture
import com.origaminotes.app.ui.theme.LightOxygenColors
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.LazyListScope
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.text.FontStyle
import androidx.glance.text.FontFamily
import com.origaminotes.core.model.MediaKind
import com.origaminotes.app.R
import com.origaminotes.core.logic.Checklist
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.NoteBody
import com.origaminotes.core.model.NoteType
import com.origaminotes.core.model.TaskImportance
import com.origaminotes.core.model.TaskLayout
import kotlinx.coroutines.flow.first

/**
 * Any one note the user picks, drawn the way the app draws it — one widget for every kind
 * instead of one widget per kind.
 *
 * Rendered from the note's blocks, not from the plain-text mirror, so formatting and links
 * survive and a task note stays a task note.
 */
class OneNoteWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val note = targetIdOf(context, id)?.let { containerOf(context).notes.getNote(it) }
        val type = note?.let { NoteType.of(it) }
        val blocks = note?.let { NoteBlocks.decode(it.blocks, it.content) }.orEmpty()
        // The same setting the editor obeys.
        val placement = type?.let { containerOf(context).settings.current().completedPlacementFor(it) }
            ?: CompletedPlacement.DEFAULT
        // A drawing or a whiteboard is shown as its picture, in the light palette the widget sits on.
        val picture = note?.takeIf { type?.holdsCanvas == true }?.let { canvasPicture(it, 600, WidgetBoardPalette) }

        provideContent {
            GlanceTheme(colors = OxygenWidgetColors) {
                OneItemFrame(
                    heading = note?.title?.ifBlank { "(Untitled)" } ?: "One Note",
                    appWidgetId = appWidgetId,
                    kind = WidgetPickKind.NOTE,
                    hasTarget = note != null,
                    emptyHint = "Tap to choose a note"
                ) {
                    NoteBody(note!!, type!!, blocks, placement, picture)
                }
            }
        }
    }
}

class OneNoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OneNoteWidget()
}

/** Branches where the editor branches, so both read from one description of a type. */
@Composable
private fun NoteBody(
    note: Note,
    type: NoteType,
    blocks: List<NoteBlock>,
    placement: CompletedPlacement,
    picture: Bitmap?
) {
    val open = actionStartActivity(openAppIntent(LocalContext.current, note.id))

    if (type.holdsCanvas) {
        if (picture == null) Hint("(Empty)")
        else Image(
            provider = ImageProvider(picture),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = GlanceModifier.fillMaxSize().cornerRadius(12.dp).clickable(open)
        )
    } else if (type.holdsTasks) {
        val tasks = blocks.filterIsInstance<NoteBlock.Task>().sortedBy { it.order }
        TaskBody(tasks, type.taskLayout ?: TaskLayout.CHECKLIST, placement, open)
    } else if (blocks.isEmpty()) {
        Hint("(Empty)")
    } else {
        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
            items(blocks, itemId = { it.id.hashCode().toLong() }) { block ->
                // One branch per block kind. NoteBlock is sealed, so a future table or contact
                // card cannot be added to the model without the compiler asking for its widget
                // form right here.
                when (block) {
                    is NoteBlock.Text -> RichText(block.html, open)
                    is NoteBlock.Task -> TaskLine(block, showTime = false, open = open)
                    // Inserts as text: RemoteViews cannot play a sound or lay out a table, so
                    // the widget shows their words and leaves the rest to the app.
                    is NoteBlock.Quote -> InsertLine("\u201C${block.text}\u201D", open, italic = true)
                    is NoteBlock.Code -> InsertLine(block.code, open, mono = true)
                    is NoteBlock.Table -> InsertLine(NoteBlocks.toPlainText(listOf(block)), open)
                    is NoteBlock.LinkCard -> InsertLine(block.title.ifBlank { block.url }, open)
                    is NoteBlock.Media -> InsertLine(
                        when (block.kind) {
                            MediaKind.IMAGE -> "Photo"
                            MediaKind.VIDEO -> "Video"
                            MediaKind.AUDIO -> "Sound"
                        } + (if (block.name.isNotBlank()) ": ${block.name}" else ""),
                        open, muted = true
                    )
                }
            }
        }
    }
}

/**
 * A run of the note's own HTML, rendered by a real TextView.
 *
 * Only spans the system can parcel survive the hop into the launcher's process — bold, italic,
 * underline, strikethrough and colour do; anything custom would not. Taps land on the whole
 * block, since RemoteViews has no per-span click.
 */
@Composable
private fun RichText(html: String, open: Action) {
    val context = LocalContext.current
    val color = GlanceTheme.colors.onSurface.getColor(context).toArgb()
    val views = remember(html, color) {
        RemoteViews(context.packageName, R.layout.widget_rich_text).apply {
            setTextViewText(
                R.id.widget_rich_text,
                HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT).trim()
            )
            setTextColor(R.id.widget_rich_text, color)
        }
    }
    AndroidRemoteViews(views, GlanceModifier.fillMaxWidth().clickable(open))
}

@Composable
private fun TaskBody(
    tasks: List<NoteBlock.Task>,
    layout: TaskLayout,
    placement: CompletedPlacement,
    open: Action
) {
    if (tasks.isEmpty()) {
        Hint("No tasks yet")
    } else if (layout == TaskLayout.PANELS) {
        val (before, after) = NoteBlocks.split(tasks.sortedBy { it.order }, placement)
        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
            tileRows(before, open)
            completedLine(before, after, tasks)
            tileRows(after, open)
        }
    } else if (layout == TaskLayout.CHECKLIST) {
        // The same sections the editor draws, ghost parents included.
        val sections = Checklist.sections(tasks, placement)
        val first = if (sections.finishedFirst) sections.finished else sections.movable
        val second = if (sections.finishedFirst) sections.movable else sections.finished
        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
            checklistLines(first, open)
            if (first.isNotEmpty() && second.isNotEmpty()) {
                item(itemId = -1L) { CompletedCaption(sections.finished.count { !it.ghost }) }
            }
            checklistLines(second, open)
        }
    } else {
        val (before, after) = NoteBlocks.split(tasks, placement)
        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
            items(before, itemId = { it.id.hashCode().toLong() }) { TaskLine(it, showTime = true, open = open) }
            completedLine(before, after, tasks)
            items(after, itemId = { it.id.hashCode().toLong() }) { TaskLine(it, showTime = true, open = open) }
        }
    }
}

private fun LazyListScope.checklistLines(lines: List<Checklist.Line>, open: Action) {
    items(lines, itemId = { (if (it.ghost) "ghost-" else "").plus(it.item.id).hashCode().toLong() }) { line ->
        TaskLine(line.item, showTime = false, open = open, ghost = line.ghost)
    }
}

/** The divider the editor draws, drawn here too — but only ever between two non-empty groups. */
private fun LazyListScope.completedLine(
    before: List<NoteBlock.Task>,
    after: List<NoteBlock.Task>,
    all: List<NoteBlock.Task>
) {
    if (before.isNotEmpty() && after.isNotEmpty()) {
        item(itemId = -1L) { CompletedCaption(all.count { it.done }) }
    }
}

@Composable
private fun CompletedCaption(count: Int) {
    Text(
        text = "── $count completed ──",
        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
        maxLines = 1,
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 4.dp)
    )
}

/**
 * Panels as rows: a critical task takes a whole row, everything else pairs up.
 *
 * ponytail: importance changes tile width only — Glance has no staggered grid, so the double
 * height a medium task gets in the editor cannot be reproduced. Revisit if a widget ever needs
 * to be read as a board rather than scanned.
 */
private fun LazyListScope.tileRows(tasks: List<NoteBlock.Task>, open: Action) {
    val rows = mutableListOf<List<NoteBlock.Task>>()
    var pending: NoteBlock.Task? = null
    tasks.forEach { task ->
        if (task.importance == TaskImportance.CRITICAL) {
            pending?.let { rows.add(listOf(it)) }
            pending = null
            rows.add(listOf(task))
        } else if (pending == null) {
            pending = task
        } else {
            rows.add(listOf(pending!!, task))
            pending = null
        }
    }
    pending?.let { rows.add(listOf(it)) }

    items(rows, itemId = { it.first().id.hashCode().toLong() }) { row ->
        Row(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 6.dp)) {
            row.forEachIndexed { index, task ->
                if (index > 0) Spacer(GlanceModifier.width(6.dp))
                TaskTile(task, open, GlanceModifier.defaultWeight())
            }
            // Keeps a lone tile half-width, so a row of one still lines up with the row above it.
            if (row.size == 1 && row.first().importance != TaskImportance.CRITICAL) {
                Spacer(GlanceModifier.width(6.dp).defaultWeight())
            }
        }
    }
}

@Composable
private fun TaskTile(task: NoteBlock.Task, open: Action, modifier: GlanceModifier) {
    Column(
        modifier = modifier
            .background(GlanceTheme.colors.surfaceVariant)
            .cornerRadius(10.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .clickable(open)
    ) {
        Text(
            text = "${if (task.done) "☑" else "☐"} ${task.text.ifBlank { "(Untitled task)" }}",
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 12.sp,
                textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None
            ),
            maxLines = 2
        )
    }
}

/** [ghost]: an open parent shown above its finished sub-items — muted, the way the editor fades it. */
@Composable
private fun TaskLine(task: NoteBlock.Task, showTime: Boolean, open: Action, ghost: Boolean = false) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(start = (task.indent * 16).dp, top = 3.dp, bottom = 3.dp)
            .clickable(open),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = buildString {
                append(if (task.done) "☑ " else "☐ ")
                if (showTime) append("${NoteBlocks.formatTime(task.startMinute)}  ")
                append(task.text.ifBlank { "(Untitled task)" })
            },
            style = TextStyle(
                color = if (ghost) GlanceTheme.colors.onSurfaceVariant else GlanceTheme.colors.onSurface,
                fontSize = 12.sp,
                textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None
            ),
            maxLines = 1
        )
    }
}

private val WidgetBoardPalette = LightOxygenColors.let { c ->
    BoardRenderer.Palette(
        ink = c.ink.toArgb(), muted = c.inkMuted.toArgb(), line = c.line.toArgb(),
        fill = c.accentSoft.toArgb(), accent = c.accentInk.toArgb(), card = c.surfaceVariant.toArgb()
    )
}

/** An insert's words, one paragraph: in italics for a quote, monospace for code. */
@Composable
private fun InsertLine(text: String, open: Action, italic: Boolean = false, mono: Boolean = false, muted: Boolean = false) {
    Text(
        text = text,
        maxLines = 6,
        style = TextStyle(
            color = if (muted) GlanceTheme.colors.onSurfaceVariant else GlanceTheme.colors.onSurface,
            fontSize = 13.sp,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            fontFamily = if (mono) FontFamily.Monospace else null
        ),
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 4.dp).clickable(open)
    )
}
