package com.origaminotes.app.widget

import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.text.HtmlCompat
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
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
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import com.origaminotes.app.OrigamiNotesApplication
import com.origaminotes.app.R
import com.origaminotes.app.data.Checklist
import com.origaminotes.app.data.CompletedPlacement
import com.origaminotes.app.data.Note
import com.origaminotes.app.data.NoteBlock
import com.origaminotes.app.data.NoteBlocks
import com.origaminotes.app.data.NoteType
import com.origaminotes.app.data.TaskImportance
import com.origaminotes.app.data.TaskLayout
import com.origaminotes.app.dataStore
import kotlinx.coroutines.flow.first

/** Id of whatever this widget was pointed at. Absent until the user picks something. */
private val TargetIdKey = longPreferencesKey("target_id")

/** What a given widget asks the app to pick. Carried in the intent that opens the picker. */
enum class WidgetPickKind { NOTE, FOLDER }

const val EXTRA_PICK_KIND = "com.origaminotes.app.extra.PICK_KIND"
const val EXTRA_WIDGET_ID = "com.origaminotes.app.extra.WIDGET_ID"

/**
 * Stores the chosen target and redraws. Takes a raw `appWidgetId` because that is all the
 * activity has to go on after the picker closes.
 */
suspend fun setWidgetTarget(context: Context, appWidgetId: Int, targetId: Long) {
    val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
    updateAppWidgetState(context, glanceId) { prefs -> prefs[TargetIdKey] = targetId }
    refreshWidgets(context)
}

/** Target id stored for this widget, or null when nothing has been picked yet. */
private suspend fun targetIdOf(context: Context, id: GlanceId): Long? =
    getAppWidgetState(context, PreferencesGlanceStateDefinition, id)[TargetIdKey]
        ?.takeIf { it > 0L }

/**
 * Frame shared by the two single-item widgets: a header that re-opens the picker, and either
 * the content or a prompt to choose.
 *
 * Picking happens in the app rather than in a widget configuration activity, so the dialogs built
 * for folder assignment and note linking are reused instead of written twice.
 */
@Composable
private fun OneItemFrame(
    heading: String,
    appWidgetId: Int,
    kind: WidgetPickKind,
    hasTarget: Boolean,
    emptyHint: String,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val pick = actionStartActivity(pickIntent(context, kind, appWidgetId))

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.background)
            .cornerRadius(16.dp)
            .padding(10.dp)
    ) {
        Text(
            text = heading,
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            // Tapping the heading re-opens the picker, which is the only way to retarget a
            // widget once placed.
            modifier = GlanceModifier.fillMaxWidth().clickable(pick)
        )
        Spacer(GlanceModifier.height(8.dp))

        if (hasTarget) {
            content()
        } else {
            // Covers both "never picked" and "the target has since been deleted".
            Text(
                text = emptyHint,
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
                modifier = GlanceModifier.fillMaxSize().clickable(pick)
            )
        }
    }
}

private fun pickIntent(context: Context, kind: WidgetPickKind, appWidgetId: Int) =
    openAppIntent(context).apply {
        action = "pick_${kind.name}_$appWidgetId"
        putExtra(EXTRA_PICK_KIND, kind.name)
        putExtra(EXTRA_WIDGET_ID, appWidgetId)
    }

// ── One Note ─────────────────────────────────────────────────────────────────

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
        val note = targetIdOf(context, id)?.let { repositoryOf(context).getNoteById(it) }
        val type = note?.let { NoteType.of(it) }
        val blocks = note?.let { NoteBlocks.decode(it.blocks, it.content) }.orEmpty()
        val placement = type?.let { placementOf(context, it) } ?: CompletedPlacement.DEFAULT

        provideContent {
            GlanceTheme {
                OneItemFrame(
                    heading = note?.title?.ifBlank { "(Untitled)" } ?: "One Note",
                    appWidgetId = appWidgetId,
                    kind = WidgetPickKind.NOTE,
                    hasTarget = note != null,
                    emptyHint = "Tap to choose a note"
                ) {
                    NoteBody(note!!, type!!, blocks, placement)
                }
            }
        }
    }
}

class OneNoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OneNoteWidget()
}

/** The same setting the editor obeys, read straight from the app's DataStore. */
private suspend fun placementOf(context: Context, type: NoteType): CompletedPlacement {
    val app = context.applicationContext as OrigamiNotesApplication
    return CompletedPlacement.fromName(app.dataStore.data.first()[CompletedPlacement.keyFor(type)])
}

/** Branches where the editor branches, so both read from one description of a type. */
@Composable
private fun NoteBody(
    note: Note,
    type: NoteType,
    blocks: List<NoteBlock>,
    placement: CompletedPlacement
) {
    val open = actionStartActivity(openAppIntent(LocalContext.current, note.id))

    if (type.holdsTasks) {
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
        val ranked = tasks.sortedWith(
            compareByDescending<NoteBlock.Task> { it.importance.ordinal }.thenBy { it.order }
        )
        val (before, after) = NoteBlocks.split(ranked, placement)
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

// ── One Folder ───────────────────────────────────────────────────────────────

class OneFolderWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val repository = repositoryOf(context)
        val folderId = targetIdOf(context, id)
        val folder = folderId?.let { repository.getFolderById(it) }
        val notes = if (folder == null) emptyList() else {
            repository.getAllNotesOnce()
                .filter { it.folderId == folder.id }
                .sortedByDescending { it.modifiedAt }
                .take(12)
        }

        provideContent {
            GlanceTheme {
                OneItemFrame(
                    heading = folder?.name ?: "One Folder",
                    appWidgetId = appWidgetId,
                    kind = WidgetPickKind.FOLDER,
                    hasTarget = folder != null,
                    emptyHint = "Tap to choose a folder"
                ) {
                    val context = LocalContext.current
                    if (notes.isEmpty()) {
                        Hint("Folder is empty")
                    } else {
                        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                            items(notes, itemId = { it.id }) { note ->
                                Column(
                                    modifier = GlanceModifier
                                        .fillMaxWidth()
                                        .background(GlanceTheme.colors.surfaceVariant)
                                        .cornerRadius(10.dp)
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                        .clickable(
                                            actionStartActivity(openAppIntent(context, note.id))
                                        )
                                ) {
                                    Text(
                                        text = note.title.ifBlank { "(Untitled)" },
                                        style = TextStyle(
                                            color = GlanceTheme.colors.onSurface,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        maxLines = 1
                                    )
                                    val snippet = note.content.replace('\n', ' ').trim()
                                    if (snippet.isNotEmpty()) {
                                        Text(
                                            text = snippet,
                                            style = TextStyle(
                                                color = GlanceTheme.colors.onSurfaceVariant,
                                                fontSize = 11.sp
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }
                                Spacer(GlanceModifier.height(6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

class OneFolderWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OneFolderWidget()
}
