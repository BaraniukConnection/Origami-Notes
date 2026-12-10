package com.origaminotes.core.logic

/**
 * Where a whiteboard is looked at from: the pan (screen pixels the canvas origin is moved by) and
 * the zoom (on top of the density), as `BoardSession` keeps them.
 */
object BoardView {
    const val MIN_ZOOM = 0.25f
    const val MAX_ZOOM = 3f

    /** Where an empty board is looked at from: the origin near the top-left corner, at 100%. */
    val HOME = floatArrayOf(48f, 48f, 1f)

    /**
     * The view that brings everything on the board back on screen (B38's recenter button):
     * [bounds] (left, top, right, bottom in canvas units, as [BoardEdit.bounds] gives them) fits a
     * view of [viewW] × [viewH] pixels with [inset] pixels kept clear on every side for the tools,
     * centred. Never zooms in past 100% — a lone sticky note should not fill the screen — and never
     * out past [MIN_ZOOM]. Returns (panX, panY, zoom); [HOME] for an empty board.
     */
    fun fit(bounds: FloatArray?, viewW: Float, viewH: Float, density: Float, inset: Float): FloatArray {
        if (bounds == null || viewW <= 0f || viewH <= 0f) return HOME.copyOf()
        val (l, t, r, b) = bounds
        val contentW = (r - l) * density
        val contentH = (b - t) * density
        val availW = (viewW - 2 * inset).coerceAtLeast(1f)
        val availH = (viewH - 2 * inset).coerceAtLeast(1f)
        val zoom = minOf(
            if (contentW > 0f) availW / contentW else 1f,
            if (contentH > 0f) availH / contentH else 1f,
            1f
        ).coerceIn(MIN_ZOOM, 1f)
        val panX = viewW / 2 - (l + r) / 2 * zoom * density
        val panY = viewH / 2 - (t + b) / 2 * zoom * density
        return floatArrayOf(panX, panY, zoom)
    }

    private operator fun FloatArray.component4() = this[3]
}
