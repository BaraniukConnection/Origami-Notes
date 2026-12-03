package com.origaminotes.core.model

import java.util.UUID

/**
 * How much a task matters. On the Task board it shows only as the tile's outline (Medium in
 * `attention`, Critical in `danger`); it no longer sizes or orders the tile — see [TaskTileSize].
 */
enum class TaskImportance(val label: String) {
    NORMAL("Normal"),
    MEDIUM("Medium"),
    CRITICAL("Critical")
}

/**
 * A task tile on the Task board, in a grid two lanes wide: one lane or both, one row or two.
 * Two Smalls stacked are exactly one Tall; a Full is two Wides stacked.
 */
enum class TaskTileSize(val label: String, val wide: Boolean, val rows: Int) {
    SMALL("Small", wide = false, rows = 1),
    WIDE("Wide", wide = true, rows = 1),
    TALL("Tall", wide = false, rows = 2),
    FULL("Full", wide = true, rows = 2);

    companion object {
        val DEFAULT = SMALL

        fun fromName(name: String?): TaskTileSize? = entries.firstOrNull { it.name == name }

        /**
         * The size a tile is drawn at on a board whose done tasks go to [placement]: a done task
         * that moved down (or up) out of the way shrinks to Small, so finished work takes little
         * room. Its own size stays stored — unticked, it is its old size again. Left in place, a
         * done task keeps its size.
         */
        fun shown(task: NoteBlock.Task, placement: CompletedPlacement): TaskTileSize =
            if (task.done && placement != CompletedPlacement.IN_PLACE) SMALL else of(task)

        /** The size a tile has: its own, or — saved before sizes — what its importance gave it. */
        fun of(task: NoteBlock.Task): TaskTileSize = task.size ?: when (task.importance) {
            TaskImportance.NORMAL -> SMALL
            TaskImportance.MEDIUM -> TALL
            TaskImportance.CRITICAL -> FULL
        }
    }
}

/**
 * A note body is a list of blocks, not one string. Only this shape lets a full-width card sit
 * *between* two runs of text — a single rich-text editor renders text, not arbitrary content.
 *
 * Persisted in [Note.blocks] as JSON (see `NoteBlocks`). [Note.content] is kept as a plain-text
 * mirror so search, grid previews and export keep working unchanged.
 */
sealed interface NoteBlock {
    val id: String

    /**
     * A run of rich text, stored as the HTML that RichTextState round-trips.
     *
     * Links live *inside* this HTML as `<a>` spans, not as blocks of their own — they are
     * inline pills that sit in the flow of a sentence.
     */
    data class Text(override val id: String = newId(), val html: String = "") : NoteBlock

    /**
     * One entry on a task-list note's day grid.
     *
     * [startMinute] is minutes from midnight, so the whole grid is plain integer arithmetic with
     * no timezone or date involved — a task list is a shape for a day, not a calendar entry.
     */
    data class Task(
        override val id: String = newId(),
        val text: String = "",
        /**
         * Position in the list. Primary: the time table places a task, it does not order it.
         * Older notes have no order, so they all read 0 and keep their stored order — [sortedBy]
         * is stable.
         */
        val order: Int = 0,
        val startMinute: Int = 9 * 60,
        val durationMinutes: Int = 60,
        val done: Boolean = false,
        /** The outline of its tile on the Task board; ignored by the other two layouts. */
        val importance: TaskImportance = TaskImportance.NORMAL,
        /** Checklist nesting: 0 is a top-level item, 1 a sub-item. One level, as in Keep. */
        val indent: Int = 0,
        /** A longer description, as the rich-text HTML VDS: Typer writes. Empty for most tasks. */
        val description: String = "",
        /**
         * The tile's size on the Task board, chosen by the user. `null` for tasks saved before it
         * existed: they keep the size their importance used to give them ([TaskTileSize.of]).
         */
        val size: TaskTileSize? = null
    ) : NoteBlock {
        val endMinute: Int get() = (startMinute + durationMinutes).coerceAtMost(DAY_MINUTES)
    }

    // ── Inserts: blocks that sit between runs of text ──────────────────────────

    /** A quotation: plain text, shown in italics between large quote marks. */
    data class Quote(override val id: String = newId(), val text: String = "") : NoteBlock

    /** Code, shown as an IDE shows it: monospace, numbered lines, on a dark card. */
    data class Code(override val id: String = newId(), val code: String = "") : NoteBlock

    /**
     * A table: [cells] row by row, every row as long as the first ([TableEdit] keeps it so).
     * Cells are plain text.
     */
    data class Table(
        override val id: String = newId(),
        val cells: List<List<String>> = List(3) { List(3) { "" } }
    ) : NoteBlock

    /**
     * A web link as a card: [title] on top, the page's preview picture under it. The picture is
     * fetched once, when the card is inserted, and kept as [image] (a file in the app's own
     * storage); offline or without one, the card is just the title.
     */
    data class LinkCard(
        override val id: String = newId(),
        val url: String,
        val title: String = "",
        val image: String? = null
    ) : NoteBlock

    /**
     * A photo, a video or a sound, by reference: [uri] points at the file where it lives (the
     * gallery, Files, a recording). Nothing is copied, so a note stays small — and if the file is
     * deleted the block shows that it is missing.
     */
    data class Media(
        override val id: String = newId(),
        val kind: MediaKind,
        val uri: String,
        /** The file's name, shown while it loads or once it is gone. */
        val name: String = ""
    ) : NoteBlock

    companion object {
        const val DAY_MINUTES = 24 * 60

        /** Keep allows a single level of nesting; so do we. */
        const val MAX_INDENT = 1
        fun newId(): String = UUID.randomUUID().toString()

        /** Internal note links use this scheme; [linkTo] and [noteIdFrom] are the only encoders. */
        const val NOTE_LINK_SCHEME = "origaminote"

        fun linkTo(noteId: Long): String = "$NOTE_LINK_SCHEME://$noteId"

        /** Returns the note id if [url] is an internal note link, else null. */
        fun noteIdFrom(url: String): Long? = url
            .takeIf { it.startsWith("$NOTE_LINK_SCHEME://") }
            ?.removePrefix("$NOTE_LINK_SCHEME://")
            ?.trimEnd('/')
            ?.toLongOrNull()
    }
}

enum class MediaKind { IMAGE, VIDEO, AUDIO }
