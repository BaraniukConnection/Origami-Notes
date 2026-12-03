package com.origaminotes.core.model

/**
 * A Draw note: a page of fixed size in pixels, with up to [MAX_LAYERS] layers drawn bottom first.
 *
 * Each layer is kept as the list of what was done on it — strokes, shapes, fills — not as an
 * image. The page is rebuilt by replaying them, so undo is dropping the last one and the note stays
 * small enough to live in the note's row.
 */
data class Drawing(
    val width: Int,
    val height: Int,
    val layers: List<DrawLayer>
) {
    /** Nothing drawn on any layer. */
    val isBlank: Boolean get() = layers.all { it.ops.isEmpty() }

    companion object {
        const val MAX_LAYERS = 5

        /** The page every new drawing gets: 1080 wide, as tall as the screen it was started on. */
        fun blank(width: Int, height: Int) = Drawing(width, height, listOf(DrawLayer(name = "Layer 1")))
    }
}

data class DrawLayer(
    val id: String = NoteBlock.newId(),
    val name: String,
    val visible: Boolean = true,
    /** 0..1, applied to the whole layer when the page is composed. */
    val opacity: Float = 1f,
    val ops: List<DrawOp> = emptyList()
)

/** One thing done on a layer. Coordinates are page pixels; colours are ARGB. */
sealed interface DrawOp {
    /** A freehand line. [erase] clears what is under it instead of painting. */
    data class Stroke(
        val color: Int,
        val width: Float,
        val alpha: Float,
        val erase: Boolean,
        /** x0, y0, x1, y1, … */
        val points: List<Float>
    ) : DrawOp

    /** A figure dragged out from one corner to the other. */
    data class Shape(
        val kind: DrawShape,
        val color: Int,
        val width: Float,
        val alpha: Float,
        val x1: Float, val y1: Float, val x2: Float, val y2: Float
    ) : DrawOp

    /** A bucket fill of the area around a point, as the layer was at that moment. */
    data class Fill(val x: Int, val y: Int, val color: Int, val alpha: Float) : DrawOp
}

enum class DrawShape(val label: String) { LINE("Line"), RECT("Rectangle"), ELLIPSE("Ellipse") }
