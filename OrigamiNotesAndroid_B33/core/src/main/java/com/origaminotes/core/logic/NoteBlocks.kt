package com.origaminotes.core.logic

import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.MediaKind
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.NoteType
import com.origaminotes.core.model.TaskImportance
import com.origaminotes.core.model.TaskLayout
import com.origaminotes.core.model.TaskTileSize
import org.json.JSONArray
import org.json.JSONObject

/** JSON codec for [NoteBlock] lists, plus the plain-text projection used outside the editor. */
object NoteBlocks {

    private const val VERSION = 1
    private const val TYPE_TEXT = "text"
    private const val TYPE_TASK = "task"
    private const val TYPE_QUOTE = "quote"
    private const val TYPE_CODE = "code"
    private const val TYPE_TABLE = "table"
    private const val TYPE_LINK = "link"
    private const val TYPE_MEDIA = "media"

    fun encode(blocks: List<NoteBlock>): String {
        val array = JSONArray()
        blocks.forEach { block ->
            array.put(
                JSONObject().apply {
                    put("id", block.id)
                    when (block) {
                        is NoteBlock.Text -> {
                            put("t", TYPE_TEXT); put("html", block.html)
                        }
                        is NoteBlock.Task -> {
                            put("t", TYPE_TASK)
                            put("text", block.text)
                            put("order", block.order)
                            put("start", block.startMinute)
                            put("dur", block.durationMinutes)
                            put("done", block.done)
                            put("importance", block.importance.name)
                            put("indent", block.indent)
                            if (block.description.isNotEmpty()) put("desc", block.description)
                            block.size?.let { put("size", it.name) }
                        }
                        is NoteBlock.Quote -> { put("t", TYPE_QUOTE); put("text", block.text) }
                        is NoteBlock.Code -> { put("t", TYPE_CODE); put("code", block.code) }
                        is NoteBlock.Table -> {
                            put("t", TYPE_TABLE)
                            put("cells", JSONArray().apply { block.cells.forEach { row -> put(JSONArray(row)) } })
                        }
                        is NoteBlock.LinkCard -> {
                            put("t", TYPE_LINK); put("url", block.url); put("title", block.title)
                            block.image?.let { put("image", it) }
                        }
                        is NoteBlock.Media -> {
                            put("t", TYPE_MEDIA); put("kind", block.kind.name); put("uri", block.uri); put("name", block.name)
                        }
                    }
                }
            )
        }
        return JSONObject().apply {
            put("v", VERSION)
            put("blocks", array)
        }.toString()
    }

    /**
     * Decodes [Note.blocks]. Falls back to a single text block built from [plainFallback] for
     * notes written before the block model, and for anything that fails to parse — a malformed
     * row must not cost the user their text.
     */
    fun decode(json: String?, plainFallback: String): List<NoteBlock> {
        if (json.isNullOrBlank()) return listOf(fromPlainText(plainFallback))
        return try {
            val array = JSONObject(json).getJSONArray("blocks")
            val blocks = buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    val id = o.optString("id").ifBlank { NoteBlock.newId() }
                    when (o.optString("t")) {
                        TYPE_TEXT -> add(NoteBlock.Text(id, o.optString("html")))
                        TYPE_TASK -> add(
                            NoteBlock.Task(
                                id = id,
                                text = o.optString("text"),
                                order = o.optInt("order", 0),
                                // Clamped on read: a corrupt row must not place a task off-grid.
                                startMinute = o.optInt("start", 0)
                                    .coerceIn(0, NoteBlock.DAY_MINUTES - 1),
                                durationMinutes = o.optInt("dur", 60)
                                    .coerceIn(5, NoteBlock.DAY_MINUTES),
                                done = o.optBoolean("done", false),
                                importance = TaskImportance.entries
                                    .firstOrNull { it.name == o.optString("importance") }
                                    ?: TaskImportance.NORMAL,
                                indent = o.optInt("indent", 0).coerceIn(0, NoteBlock.MAX_INDENT),
                                description = o.optString("desc", ""),
                                size = TaskTileSize.fromName(o.optString("size", ""))
                            )
                        )
                        TYPE_QUOTE -> add(NoteBlock.Quote(id, o.optString("text")))
                        TYPE_CODE -> add(NoteBlock.Code(id, o.optString("code")))
                        TYPE_TABLE -> {
                            val rows = o.optJSONArray("cells") ?: JSONArray()
                            val cells = (0 until rows.length()).map { r ->
                                val row = rows.optJSONArray(r) ?: JSONArray()
                                (0 until row.length()).map { c -> row.optString(c) }
                            }
                            add(NoteBlock.Table(id, TableEdit.normalise(cells)))
                        }
                        TYPE_LINK -> o.optString("url").takeIf { it.isNotBlank() }?.let { url ->
                            add(NoteBlock.LinkCard(id, url, o.optString("title"), o.optString("image").ifBlank { null }))
                        }
                        TYPE_MEDIA -> {
                            val kind = MediaKind.entries.firstOrNull { it.name == o.optString("kind") }
                            val uri = o.optString("uri")
                            // A block that lost its kind or its file reference shows nothing useful.
                            if (kind != null && uri.isNotBlank()) add(NoteBlock.Media(id, kind, uri, o.optString("name")))
                        }
                    }
                }
            }
            blocks.ifEmpty { listOf(NoteBlock.Text()) }
        } catch (e: Exception) {
            listOf(fromPlainText(plainFallback))
        }
    }

    /** Wraps legacy plain text as one HTML block, preserving line breaks. */
    private fun fromPlainText(text: String): NoteBlock.Text =
        NoteBlock.Text(html = escapeHtml(text).replace("\n", "<br>"))

    /**
     * HTML for read-only rendering (grid previews), so a card shows the note the way the editor
     * does — bold, colours and links included — instead of a flattened string.
     */
    fun previewHtml(json: String?, plainFallback: String): String =
        decode(json, plainFallback)
            .filterIsInstance<NoteBlock.Text>()
            .joinToString("") { it.html }

    /** The addresses of the photos, videos and sounds in [note], on a board included. */
    fun mediaOf(note: Note): List<String> {
        val blocks = if (NoteType.of(note).holdsCanvas) BoardCodec.decode(note.blocks)?.items?.mapNotNull { it.block }.orEmpty()
        else decode(note.blocks, "")
        return blocks.filterIsInstance<NoteBlock.Media>().map { it.uri }
    }

    /** Tasks in list order. Time only decides where a task sits on the grid, not its rank. */
    fun tasksOf(json: String?): List<NoteBlock.Task> =
        decode(json, "")
            .filterIsInstance<NoteBlock.Task>()
            .sortedBy { it.order }

    /**
     * Moves task [movedId] to where [targetId] is on a Task board, the others shifting to make
     * room, and renumbers every `order` so the result is exactly what was shown. The user's
     * order is the board's order: nothing re-sorts it.
     */
    fun moveTask(tasks: List<NoteBlock.Task>, movedId: String, targetId: String): List<NoteBlock.Task> {
        val ordered = tasks.sortedBy { it.order }.toMutableList()
        val from = ordered.indexOfFirst { it.id == movedId }
        val to = ordered.indexOfFirst { it.id == targetId }
        if (from < 0 || to < 0 || from == to) return tasks
        ordered.add(to, ordered.removeAt(from))
        return ordered.mapIndexed { i, task -> task.copy(order = i) }
    }

    /**
     * The two groups a task list is drawn in: what goes before the divider, and what goes after.
     *
     * Under TOP the finished group comes first, so callers must not assume which is which — and
     * a divider belongs between them only when both are non-empty.
     */
    fun split(
        tasks: List<NoteBlock.Task>,
        placement: CompletedPlacement
    ): Pair<List<NoteBlock.Task>, List<NoteBlock.Task>> = when (placement) {
        CompletedPlacement.IN_PLACE -> tasks to emptyList()
        CompletedPlacement.BOTTOM -> tasks.partition { !it.done }
        CompletedPlacement.TOP -> tasks.partition { it.done }
    }

    /**
     * The items a Dashboard card shows for a note that holds tasks, best first and in the order the
     * note itself shows them: a Task board in its own order, a List in its own order, the legacy day
     * grid by what is coming up. Finished items sit where [placement] puts them. The caller takes
     * as many as the card has room for.
     */
    fun previewTasks(
        tasks: List<NoteBlock.Task>,
        layout: TaskLayout,
        placement: CompletedPlacement,
        nowMinute: Int
    ): List<NoteBlock.Task> = when (layout) {
        TaskLayout.PANELS -> split(tasks.sortedBy { it.order }, placement).let { (before, after) -> before + after }
        TaskLayout.CHECKLIST -> Checklist.sections(tasks, placement).let { s ->
            (if (s.finishedFirst) s.finished + s.movable else s.movable + s.finished)
                .filterNot { it.ghost }
                .map { it.item }
        }
        TaskLayout.TIME_GRID -> tasks.sortedWith(
            compareBy<NoteBlock.Task> { it.done }
                .thenBy { it.endMinute <= nowMinute }
                .thenBy { it.startMinute }
        )
    }

    /**
     * First start time at or after [desiredStart] where a task of [duration] fits without
     * overlapping an existing one — so a new task lands next to what is already there instead of
     * stacking on top of it.
     *
     * A task asked for at 14:30 while 12:00–15:00 is busy comes back as 15:00.
     *
     * [ignoreId] excludes the task being edited, which would otherwise always collide with itself.
     * Returns the latest start that still fits in the day when nothing is free after it.
     */
    fun firstFreeStart(
        tasks: List<NoteBlock.Task>,
        desiredStart: Int,
        duration: Int,
        ignoreId: String? = null
    ): Int {
        val others = tasks
            .filter { it.id != ignoreId }
            .sortedBy { it.startMinute }
        val span = duration.coerceIn(1, DAY_MINUTES)
        var start = desiredStart.coerceIn(0, DAY_MINUTES - span)

        // Each shift moves past one task, and a task is only passed once, so this terminates.
        others.forEach { other ->
            val overlaps = start < other.endMinute && other.startMinute < start + span
            if (overlaps) start = other.endMinute
        }
        return start.coerceIn(0, DAY_MINUTES - span)
    }

    /**
     * The one task worth showing on a Dashboard card: what is coming up.
     *
     * Prefers the next unfinished task that has not already ended; failing that, any unfinished
     * task (the day's overdue work still matters more than finished work); failing that, the last
     * task, so a fully completed day shows how it ended rather than showing nothing.
     *
     * [tasks] is expected in start order, as [tasksOf] returns it.
     */
    fun nextTask(tasks: List<NoteBlock.Task>, nowMinute: Int): NoteBlock.Task? =
        tasks.firstOrNull { !it.done && it.endMinute > nowMinute }
            ?: tasks.firstOrNull { !it.done }
            ?: tasks.lastOrNull()

    /**
     * Plain-text projection written back to [Note.content] on every save, so search and the
     * Dashboard previews never see markup or JSON.
     */
    fun toPlainText(blocks: List<NoteBlock>): String =
        blocks.joinToString("\n") { block ->
            when (block) {
                is NoteBlock.Text -> stripHtml(block.html)
                // No time: only the legacy time grid ever shows one, and every other task
                // carries the 9:00 it was born with — which would read as a real time in
                // search results and widget snippets.
                is NoteBlock.Task -> buildString {
                    append(if (block.done) "✓" else "○").append(' ').append(block.text)
                    // The description is searchable too, after a dash on the same line.
                    val description = stripHtml(block.description).replace('\n', ' ').trim()
                    if (description.isNotEmpty()) append(" — ").append(description)
                }
                is NoteBlock.Quote -> block.text
                is NoteBlock.Code -> block.code
                // Cells of a row on one line, so a search hit shows the row it is in.
                is NoteBlock.Table -> block.cells.joinToString("\n") { row -> row.filter { it.isNotBlank() }.joinToString(" · ") }
                is NoteBlock.LinkCard -> listOf(block.title, block.url).filter { it.isNotBlank() }.joinToString(" — ")
                is NoteBlock.Media -> block.name
            }
        }.trim()

    /**
     * The whole note as one piece of text for the clipboard (B38): the title, an empty line, then
     * [body] — the plain mirror, which already holds every insert's own text. A note without a
     * title is just its body.
     */
    fun copyText(title: String, body: String): String =
        listOf(title.trim(), body.trim()).filter { it.isNotEmpty() }.joinToString("\n\n")

    /** 24-hour `H:MM`, matching the labels down the side of the day grid. */
    fun formatTime(minuteOfDay: Int): String {
        val m = minuteOfDay.coerceIn(0, DAY_MINUTES)
        return "%d:%02d".format(m / 60, m % 60)
    }

    private const val DAY_MINUTES = NoteBlock.DAY_MINUTES

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    /**
     * Fallback HTML → text, used where no live editor state exists.
     *
     * Handles tags, numeric entities and the markup ones the encoder writes. Stored HTML is UTF-8
     * (B33; older rows are rewritten by [StoredHtmlRepair]), so no named character entities remain.
     */
    private fun stripHtml(html: String): String = html
        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("</(p|div|li|h[1-6])>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<[^>]*>"), "")
        .let(::decodeNumericEntities)
        .replace("&nbsp;", " ")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        // Last: otherwise "&amp;lt;" would decode twice into "<".
        .replace("&amp;", "&")
        .trim()

    /** `&#1053;` and `&#x41D;` both become their character; anything malformed is left as-is. */
    private fun decodeNumericEntities(text: String): String =
        Regex("&#(x?)([0-9a-fA-F]+);").replace(text) { match ->
            val radix = if (match.groupValues[1].isEmpty()) 10 else 16
            val code = match.groupValues[2].toIntOrNull(radix)
            if (code != null && code in 1..0x10FFFF) String(Character.toChars(code))
            else match.value
        }
}
