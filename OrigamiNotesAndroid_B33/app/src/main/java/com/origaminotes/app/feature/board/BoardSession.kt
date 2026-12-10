package com.origaminotes.app.feature.board

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.origaminotes.core.logic.BoardView
import com.origaminotes.core.model.Board
import com.origaminotes.core.model.BoardItem
import kotlin.math.hypot

/** What a finger does on the canvas. */
enum class BoardTool { SELECT, PEN, HIGHLIGHTER, ERASER }

private const val HISTORY = 80

/**
 * A whiteboard being edited: the [Board], its undo and redo, the view (pan and zoom) and the
 * selection.
 *
 * A gesture that changes the board as it goes — a drag, a resize, typing, the eraser — opens with
 * [begin], shows each step with [preview], and becomes one undo step at [end].
 */
@Stable
class BoardSession(initial: Board) {
    var board by mutableStateOf(initial)
        private set
    private val undoStack = ArrayDeque<Board>()
    private val redoStack = ArrayDeque<Board>()
    private var pending: Board? = null
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    /** Screen pixels the canvas origin is moved by, and the zoom on top of the density. */
    var pan by mutableStateOf(Offset(48f, 48f))
    var zoom by mutableFloatStateOf(1f)

    var selectedItem by mutableStateOf<String?>(null)
    var selectedEdge by mutableStateOf<String?>(null)
    var editingItem by mutableStateOf<String?>(null)

    fun commit(next: Board) {
        if (next == board) return
        undoStack.addLast(board)
        if (undoStack.size > HISTORY) undoStack.removeFirst()
        redoStack.clear()
        board = next
        refresh()
    }

    fun begin() { if (pending == null) pending = board }
    fun preview(next: Board) { board = next }
    fun end() {
        val before = pending ?: return
        pending = null
        if (before != board) {
            undoStack.addLast(before)
            if (undoStack.size > HISTORY) undoStack.removeFirst()
            redoStack.clear()
        }
        refresh()
    }

    fun undo() {
        end()
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(board)
        board = previous
        refresh()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(board)
        board = next
        refresh()
    }

    private fun refresh() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
        if (board.items.none { it.id == selectedItem }) selectedItem = null
        if (board.items.none { it.id == editingItem }) editingItem = null
        if (board.edges.none { it.id == selectedEdge }) selectedEdge = null
    }

    fun clearSelection() {
        end()
        selectedItem = null
        selectedEdge = null
        editingItem = null
    }

    /** Screen pixels → canvas units. */
    fun toCanvas(screen: Offset, density: Float) = Offset((screen.x - pan.x) / (zoom * density), (screen.y - pan.y) / (zoom * density))

    /** Canvas units → screen pixels. */
    fun toScreen(x: Float, y: Float, density: Float) = Offset(pan.x + x * zoom * density, pan.y + y * zoom * density)

    /** Zooms by [factor] keeping the point under [centroid] where it is, then moves by [panBy]. */
    fun transform(centroid: Offset, panBy: Offset, factor: Float) {
        val next = (zoom * factor).coerceIn(BoardView.MIN_ZOOM, BoardView.MAX_ZOOM)
        val f = next / zoom
        pan = Offset(centroid.x - (centroid.x - pan.x) * f + panBy.x, centroid.y - (centroid.y - pan.y) * f + panBy.y)
        zoom = next
    }
}

/**
 * Where the line between two items meets [b]'s edge, travelling from [a]'s centre — so an arrow
 * stops at the item instead of running to its middle.
 */
fun edgeEnd(a: BoardItem, b: BoardItem): Offset {
    val dx = a.centerX - b.centerX
    val dy = a.centerY - b.centerY
    if (dx == 0f && dy == 0f) return Offset(b.centerX, b.centerY)
    val sx = if (dx != 0f) (b.w / 2) / kotlin.math.abs(dx) else Float.MAX_VALUE
    val sy = if (dy != 0f) (b.h / 2) / kotlin.math.abs(dy) else Float.MAX_VALUE
    val s = minOf(sx, sy, 1f)
    return Offset(b.centerX + dx * s, b.centerY + dy * s)
}

/** Distance from [p] to the segment [a]–[b]. */
fun distanceToSegment(p: Offset, a: Offset, b: Offset): Float {
    val dx = b.x - a.x; val dy = b.y - a.y
    val len2 = dx * dx + dy * dy
    val t = if (len2 == 0f) 0f else (((p.x - a.x) * dx + (p.y - a.y) * dy) / len2).coerceIn(0f, 1f)
    return hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
}
