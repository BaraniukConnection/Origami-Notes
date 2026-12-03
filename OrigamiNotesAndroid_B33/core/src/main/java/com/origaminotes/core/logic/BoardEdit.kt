package com.origaminotes.core.logic

import com.origaminotes.core.model.Board
import com.origaminotes.core.model.BoardEdge
import com.origaminotes.core.model.BoardItem
import com.origaminotes.core.model.BoardItemKind
import com.origaminotes.core.model.MediaKind
import com.origaminotes.core.model.NoteBlock
import kotlin.math.hypot

/**
 * The rules of a Whiteboard, as pure functions over a [Board]: what moves with what, what lands in
 * which container, what an eraser takes away. The screen only draws and forwards gestures.
 */
object BoardEdit {

    /** Ids of everything inside [id], at any depth. */
    fun descendants(board: Board, id: String): Set<String> {
        val result = mutableSetOf<String>()
        val queue = ArrayDeque(listOf(id))
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            board.items.filter { it.parentId == current }.forEach { if (result.add(it.id)) queue.add(it.id) }
        }
        return result
    }

    /** Moves [id] by (dx, dy) — and, for a container, everything in it. */
    fun move(board: Board, id: String, dx: Float, dy: Float): Board {
        val moving = descendants(board, id) + id
        return board.copy(items = board.items.map { if (it.id in moving) it.copy(x = it.x + dx, y = it.y + dy) else it })
    }

    /**
     * After a move: [id] goes into the innermost container its centre is over, or out of any
     * container when it is over none. Never into itself or anything inside it.
     */
    fun settle(board: Board, id: String): Board {
        val item = board.items.firstOrNull { it.id == id } ?: return board
        val excluded = descendants(board, id) + id
        val parent = board.items
            .filter { it.kind == BoardItemKind.CONTAINER && it.id !in excluded && it.contains(item.centerX, item.centerY) }
            // The innermost is the one with the most containers above it.
            .maxByOrNull { depth(board, it.id) }
        return if (parent?.id == item.parentId) board
        else board.copy(items = board.items.map { if (it.id == id) it.copy(parentId = parent?.id) else it })
    }

    private fun depth(board: Board, id: String): Int {
        var d = 0
        var current = board.items.firstOrNull { it.id == id }?.parentId
        while (current != null && d <= board.items.size) {
            d++
            current = board.items.firstOrNull { it.id == current }?.parentId
        }
        return d
    }

    /**
     * Whether an insert only scales: a table, a photo or a video keeps its proportions when its
     * size changes — it is drawn smaller or larger, never laid out again.
     */
    fun scalesOnly(item: BoardItem): Boolean = when (val b = item.block) {
        is NoteBlock.Table -> true
        is NoteBlock.Media -> b.kind != MediaKind.AUDIO
        else -> false
    }

    /**
     * An insert made [w] wide (at least its minimum). One that only scales keeps its proportions
     * at once; any other keeps its height until its content, laid out again, sets it ([fitHeight]).
     */
    fun resizeWidth(board: Board, id: String, w: Float): Board =
        board.copy(items = board.items.map {
            if (it.id != id) it
            else {
                val width = w.coerceAtLeast(it.kind.minW)
                if (scalesOnly(it)) it.copy(w = width, h = it.h * width / it.w) else it.copy(w = width)
            }
        })

    /** An insert's height, as its content turned out. */
    fun fitHeight(board: Board, id: String, h: Float): Board =
        board.copy(items = board.items.map { if (it.id == id) it.copy(h = h.coerceAtLeast(it.kind.minH)) else it })

    /** Resizes [id] to at least its kind's minimum. */
    fun resize(board: Board, id: String, w: Float, h: Float): Board =
        board.copy(items = board.items.map {
            if (it.id == id) it.copy(w = w.coerceAtLeast(it.kind.minW), h = h.coerceAtLeast(it.kind.minH)) else it
        })

    fun update(board: Board, item: BoardItem): Board =
        board.copy(items = board.items.map { if (it.id == item.id) item else it })

    /** Adds [item] on top of everything, inside the container it lands on. */
    fun add(board: Board, item: BoardItem): Board = settle(board.copy(items = board.items + item), item.id)

    /**
     * Removes [id] and its arrows. A container's contents are not lost with it: they stay where
     * they are, in the container's own parent.
     */
    fun delete(board: Board, id: String): Board {
        val item = board.items.firstOrNull { it.id == id } ?: return board
        return board.copy(
            items = board.items.filter { it.id != id }.map { if (it.parentId == id) it.copy(parentId = item.parentId) else it },
            edges = board.edges.filter { it.from != id && it.to != id }
        )
    }

    /** An arrow from [from] to [to]. None to itself, and no second one between the same two. */
    fun connect(board: Board, from: String, to: String): Board {
        if (from == to) return board
        if (board.edges.any { (it.from == from && it.to == to) || (it.from == to && it.to == from) }) return board
        if (board.items.none { it.id == from } || board.items.none { it.id == to }) return board
        return board.copy(edges = board.edges + BoardEdge(from = from, to = to))
    }

    /**
     * The order items are drawn in: a container before (under) what is inside it, otherwise the
     * order they were added in.
     */
    fun drawOrder(board: Board): List<BoardItem> = board.items.sortedBy { depth(board, it.id) }

    /** The item on top at a point. */
    fun itemAt(board: Board, x: Float, y: Float): BoardItem? =
        drawOrder(board).lastOrNull { it.contains(x, y) }

    /** Removes every stroke the eraser path [points] passes within [radius] of. */
    fun erase(board: Board, points: List<Float>, radius: Float): Board {
        if (points.size < 2) return board
        val kept = board.strokes.filter { stroke ->
            var hit = false
            var i = 0
            while (!hit && i + 1 < stroke.points.size) {
                var j = 0
                while (j + 1 < points.size) {
                    if (hypot(stroke.points[i] - points[j], stroke.points[i + 1] - points[j + 1]) <= radius + stroke.width / 2) {
                        hit = true; break
                    }
                    j += 2
                }
                i += 2
            }
            !hit
        }
        return if (kept.size == board.strokes.size) board else board.copy(strokes = kept)
    }

    /** The words on the board, for search and the note's plain-text mirror. */
    fun plainText(board: Board): String = drawOrder(board)
        .mapNotNull { item ->
            when (item.kind) {
                BoardItemKind.CHECKLIST -> item.text.lines().joinToString("\n") { line ->
                    when {
                        line.startsWith("[x] ") -> "✓ " + line.removePrefix("[x] ")
                        line.startsWith("[ ] ") -> "○ " + line.removePrefix("[ ] ")
                        else -> line
                    }
                }
                BoardItemKind.BLOCK -> item.block?.let { NoteBlocks.toPlainText(listOf(it)) }.orEmpty()
                else -> item.text
            }.trim().ifBlank { null }
        }
        .joinToString("\n")

    /** Everything on the board, as one rectangle: (left, top, right, bottom); `null` when empty. */
    fun bounds(board: Board): FloatArray? {
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        board.items.forEach { l = minOf(l, it.x); t = minOf(t, it.y); r = maxOf(r, it.right); b = maxOf(b, it.bottom) }
        board.strokes.forEach { s ->
            var i = 0
            while (i + 1 < s.points.size) {
                l = minOf(l, s.points[i]); r = maxOf(r, s.points[i]); t = minOf(t, s.points[i + 1]); b = maxOf(b, s.points[i + 1])
                i += 2
            }
        }
        return if (l > r) null else floatArrayOf(l, t, r, b)
    }
}
