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
