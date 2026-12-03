package com.origaminotes.core.model

/**
 * A Whiteboard note: items on an endless canvas, the arrows between them, and freehand ink on top.
 * Coordinates are canvas units (dp at 100% zoom); y grows downwards.
 */
data class Board(
    val items: List<BoardItem> = emptyList(),
    val edges: List<BoardEdge> = emptyList(),
    val strokes: List<BoardStroke> = emptyList()
) {
    val isEmpty: Boolean get() = items.isEmpty() && strokes.isEmpty()
}

data class BoardItem(
    val id: String = NoteBlock.newId(),
    val kind: BoardItemKind,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    /**
     * The words on it: a shape's label, a container's title, a card's body. A checklist keeps one
     * item per line, "[x] " or "[ ] " in front.
     */
    val text: String = "",
    /** ARGB, or `null` for the theme's own colour. */
    val color: Int? = null,
    /** The note a [BoardItemKind.LINK] card points at. */
    val noteId: Long? = null,
    /** The container this item sits in; it moves with it. */
    val parentId: String? = null,
    /** A [BoardItemKind.BLOCK]'s insert: the same block a note holds. */
    val block: NoteBlock? = null
) {
    val right: Float get() = x + w
    val bottom: Float get() = y + h
    val centerX: Float get() = x + w / 2
    val centerY: Float get() = y + h / 2
    fun contains(px: Float, py: Float) = px >= x && px <= right && py >= y && py <= bottom
}

enum class BoardItemKind(val label: String, val minW: Float, val minH: Float) {
    RECT("Square", 48f, 48f),
    CIRCLE("Circle", 48f, 48f),
    TRIANGLE("Triangle", 48f, 48f),
    DIAMOND("Diamond", 48f, 48f),
    /** A frame with a title on top; whatever is dropped inside travels with it. */
    CONTAINER("Container", 120f, 96f),
    /** Bare text, no frame. */
    TEXT("Text", 64f, 32f),
    /** A card that opens another note. */
    LINK("Note link", 160f, 56f),
    // ── Inserts: blocks as notes will have them ─────────────────────────────
    CARD("Text card", 120f, 64f),
    CHECKLIST("Checklist", 140f, 64f),
    CODE("Code", 140f, 56f),
    QUOTE("Quote", 140f, 56f),
    /**
     * An insert, exactly as a note has it — quote, code, table, link card, photo, video, sound —
     * carried in [BoardItem.block]. Its height is its content's; only its width is set by hand.
     */
    BLOCK("Insert", 120f, 40f);

    val isShape: Boolean get() = this == RECT || this == CIRCLE || this == TRIANGLE || this == DIAMOND
}

/** An arrow from one item to another. */
data class BoardEdge(val id: String = NoteBlock.newId(), val from: String, val to: String)

/** Freehand ink. A highlighter is wide and half transparent and sits under the pen. */
data class BoardStroke(
    val id: String = NoteBlock.newId(),
    val highlighter: Boolean,
    val color: Int,
    val width: Float,
    /** x0, y0, x1, y1, … */
    val points: List<Float>
)
