package com.origaminotes.core.model

import java.util.UUID

/** How much room a task claims on the Panels canvas. */
enum class TaskImportance(val label: String) {
    NORMAL("Normal"),
    MEDIUM("Medium"),
    CRITICAL("Critical")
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
        /** Drives tile size in the Panels layout; ignored by the other two. */
        val importance: TaskImportance = TaskImportance.NORMAL,
        /** Checklist nesting: 0 is a top-level item, 1 a sub-item. One level, as in Keep. */
        val indent: Int = 0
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
