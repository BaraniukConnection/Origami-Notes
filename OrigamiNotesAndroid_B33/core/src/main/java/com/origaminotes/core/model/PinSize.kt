package com.origaminotes.core.model

/**
 * How big a pinned note sits on the Dashboard, in a grid four units wide: two columns of two.
 *
 * For scale, an ordinary note is roughly 2×1. Heights are counted in rows, and a tile of n rows is
 * n rows PLUS the n−1 gaps between them — so two Squares stacked are exactly one Tall, and a Full
 * comes out square too.
 */
enum class PinSize(val label: String, val wide: Boolean, private val rows: Float) {
    /** 2×2: half the width, as tall as it is wide. Room for about two list items. */
    SQUARE("Square", wide = false, rows = 2f),

    /** 4×1: the whole width, one row — a single list item; text gets 1.5 rows to say something. */
    WIDE("Wide", wide = true, rows = 1f),

    /** 2×4: half the width, two Squares tall. */
    TALL("Tall", wide = false, rows = 4f),

    /** 4×4: the whole width, as tall as it is wide. */
    FULL("Full", wide = true, rows = 4f);

    /** Height in rows for a note of [type]. */
    fun rowsFor(type: NoteType): Float = if (this == WIDE && !type.holdsTasks) 1.5f else rows

    companion object {
        val DEFAULT = SQUARE

        fun fromName(name: String?): PinSize = entries.firstOrNull { it.name == name } ?: DEFAULT
        fun of(note: Note): PinSize = fromName(note.pinSize)
    }
}
