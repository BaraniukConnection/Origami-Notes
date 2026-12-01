package com.origaminotes.core.model

/**
 * Where a ticked-off item is shown once it is done.
 *
 * Kept per kind (see `AppSettings`): a Task board and a shopping list are ticked off for different
 * reasons, so a single switch would always be wrong for one of them.
 *
 * [BOTTOM] and [TOP] move it across a divider into a group of its own, so finished work is set
 * apart rather than merely first or last in one long list. [IN_PLACE] leaves the list alone.
 *
 * Purely a display decision: [NoteBlock.Task.order] is untouched, so switching back to
 * [IN_PLACE] — or unticking an item — restores the arrangement the user typed.
 */
enum class CompletedPlacement(val label: String) {
    BOTTOM("Bottom"),
    TOP("Top"),
    IN_PLACE("In place");

    companion object {
        val DEFAULT = BOTTOM

        /** Tolerates unknown/absent stored values so a renamed entry can't crash startup. */
        fun fromName(name: String?): CompletedPlacement =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
