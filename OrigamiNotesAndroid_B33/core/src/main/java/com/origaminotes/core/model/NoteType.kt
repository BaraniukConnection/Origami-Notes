package com.origaminotes.core.model

/** What a note's body is made of. Every UI branch that used to ask "is this a task list?" asks this. */
enum class NoteBody {
    TEXT,
    TASKS,

    /** Layers of strokes, shapes and fills on a fixed page — see [Drawing]. */
    DRAWING,

    /** Shapes, cards and links on an endless canvas — see [Board]. */
    BOARD
}

/** How a note's tasks are arranged. */
enum class TaskLayout {
    /** Tiles on a canvas, sized by importance. */
    PANELS,

    /** A plain checklist — ticking things off, nothing else. */
    CHECKLIST,

    /** Hours down the side, each task placed at its time. Legacy, see [NoteType.TASK_LIST]. */
    TIME_GRID
}

/**
 * A note kind, described once instead of being re-decided by `if` in eight files.
 *
 * Adding a kind means adding an entry here and an icon in NoteTypeUi — the creation menu, the
 * editor, card previews, tree icons and widget filters all read it from here.
 *
 * Stored by [name]; [fromName] falls back to [TEXT] so an unknown value opens as something
 * readable rather than crashing.
 */
enum class NoteType(
    val label: String,
    val body: NoteBody,
    val taskLayout: TaskLayout? = null,
    /** Whether the creation menu lists this kind. Legacy kinds still open, but are not offered. */
    val offered: Boolean = true
) {
    TEXT("Note", NoteBody.TEXT),
    TASK("Task", NoteBody.TASKS, TaskLayout.PANELS),
    LIST("List", NoteBody.TASKS, TaskLayout.CHECKLIST),
    DRAW("Draw", NoteBody.DRAWING),
    WHITEBOARD("Whiteboard", NoteBody.BOARD),

    /**
     * The original time-table task list. Kept so stored notes still open, but no longer offered
     * when creating one — panels replaced it.
     */
    TASK_LIST("Task list", NoteBody.TASKS, TaskLayout.TIME_GRID, offered = false);

    val holdsTasks: Boolean get() = body == NoteBody.TASKS

    /**
     * Drawn rather than written: the body is not note blocks but a canvas of its own (its JSON in
     * [Note.blocks]), and the note has no text editor or formatting bar.
     */
    val holdsCanvas: Boolean get() = body == NoteBody.DRAWING || body == NoteBody.BOARD

    /** Only the time grid gives a task's clock time any meaning. */
    val showsTaskTime: Boolean get() = taskLayout == TaskLayout.TIME_GRID

    companion object {
        val DEFAULT = TEXT

        /** Kinds the creation menu shows, in order. */
        val offered: List<NoteType> get() = entries.filter { it.offered }

        fun fromName(name: String?): NoteType =
            entries.firstOrNull { it.name == name }
                // PANELS shipped briefly under its own name before it became TASK.
                ?: if (name == "PANELS") TASK else DEFAULT

        /** The kind this note is, straight from the stored string. */
        fun of(note: Note): NoteType = fromName(note.type)
    }
}
