package com.origaminotes.app.data

import androidx.datastore.preferences.core.stringPreferencesKey

/**
 * Where a ticked-off item is shown once it is done.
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

        /**
         * Stored here rather than in the ViewModel because widgets read the same setting and
         * must not do it through a second copy of the key strings.
         *
         * Two keys, not one: a Task board and a shopping list are ticked off for different
         * reasons, so a single switch would always be wrong for one of them.
         */
        val TASK_KEY = stringPreferencesKey("completed_task_placement")
        val LIST_KEY = stringPreferencesKey("completed_list_placement")

        /** The key that governs [type]. */
        fun keyFor(type: NoteType) =
            if (type.taskLayout == TaskLayout.CHECKLIST) LIST_KEY else TASK_KEY

        /** Tolerates unknown/absent stored values so a renamed entry can't crash startup. */
        fun fromName(name: String?): CompletedPlacement =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
