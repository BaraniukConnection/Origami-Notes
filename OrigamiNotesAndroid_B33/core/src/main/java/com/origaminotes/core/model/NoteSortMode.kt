package com.origaminotes.core.model

/**
 * Order the Dashboard lists notes in. Every mode is newest-first.
 *
 * The Branches tree deliberately ignores this and stays on [Note.sortOrder] — that is the
 * manual arrangement made in Assign Mode, and a sort mode would hide it.
 */
enum class NoteSortMode(val label: String) {
    LAST_CREATED("Last Created"),
    LAST_CHANGED("Last Changed"),
    LAST_OPEN("Last Open");

    /** Key this mode ranks by; larger sorts first. */
    fun keyOf(note: Note): Long = when (this) {
        LAST_CREATED -> note.createdAt
        LAST_CHANGED -> note.modifiedAt
        LAST_OPEN    -> note.lastOpenedAt
    }

    /**
     * The Dashboard's order under this mode. Pinned stay on top, in the order they were arranged;
     * the mode orders the rest. Ties in pinOrder (notes pinned before arranging existed) fall back
     * to the mode, so nothing jumps around until the user arranges.
     */
    fun dashboardOrder(): Comparator<Note> =
        compareByDescending<Note> { it.isPinned }
            .thenBy { if (it.isPinned) it.pinOrder else 0L }
            .thenByDescending { keyOf(it) }

    companion object {
        val DEFAULT = LAST_CREATED

        /** Tolerates unknown/absent stored values so a renamed enum can't crash startup. */
        fun fromName(name: String?): NoteSortMode =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
