package com.origaminotes.app.feature.board

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.origaminotes.app.feature.draw.DrawingRenderer
import com.origaminotes.core.logic.BoardEdit
import com.origaminotes.core.model.Board
import com.origaminotes.core.model.BoardItemKind
import kotlin.math.roundToInt

/**
 * A whiteboard as a still picture, for the Dashboard card and the widget: items as plain frames
 * with their first words, arrows, and ink. Not the editor's rendering — just enough to recognise it.
 */
object BoardRenderer {

    /** The colours a picture is drawn in: the theme's, read by the caller. */
    data class Palette(val ink: Int, val muted: Int, val line: Int, val fill: Int, val accent: Int, val card: Int)

    /** The board fitted into [widthPx] (height follows its shape, up to twice the width); `null` when empty. */
    fun picture(board: Board, widthPx: Int, palette: Palette): Bitmap? {
        val b = BoardEdit.bounds(board) ?: return null
        val pad = 16f
        val w = (b[2] - b[0] + 2 * pad).coerceAtLeast(1f)
        val h = (b[3] - b[1] + 2 * pad).coerceAtLeast(1f)
        val heightPx = (widthPx * h / w).roundToInt().coerceIn(widthPx / 3, widthPx * 2)
        val scale = minOf(widthPx / w, heightPx / h)
        val out = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.translate((widthPx - w * scale) / 2, (heightPx - h * scale) / 2)
        canvas.scale(scale, scale)
        canvas.translate(pad - b[0], pad - b[1])

        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 14f; color = palette.ink }

        val byId = board.items.associateBy { it.id }
        stroke.color = palette.muted
        board.edges.forEach { e ->
            val from = byId[e.from] ?: return@forEach
            val to = byId[e.to] ?: return@forEach
            val s = edgeEnd(to, from); val t = edgeEnd(from, to)
            canvas.drawLine(s.x, s.y, t.x, t.y, stroke)
        }

        BoardEdit.drawOrder(board).forEach { item ->
            val r = RectF(item.x, item.y, item.right, item.bottom)
            val tint = item.color
            when {
                item.kind.isShape -> {
                    fill.color = tint?.let { (it and 0x00FFFFFF) or 0x38000000 } ?: palette.fill
                    stroke.color = tint ?: palette.accent
                    val path = Path()
                    when (item.kind) {
                        BoardItemKind.CIRCLE -> path.addOval(r, Path.Direction.CW)
                        BoardItemKind.TRIANGLE -> { path.moveTo(r.centerX(), r.top); path.lineTo(r.right, r.bottom); path.lineTo(r.left, r.bottom); path.close() }
                        BoardItemKind.DIAMOND -> { path.moveTo(r.centerX(), r.top); path.lineTo(r.right, r.centerY()); path.lineTo(r.centerX(), r.bottom); path.lineTo(r.left, r.centerY()); path.close() }
                        else -> { val k = minOf(r.width(), r.height()) * 0.14f; path.addRoundRect(r, k, k, Path.Direction.CW) }
                    }
                    canvas.drawPath(path, fill)
                    canvas.drawPath(path, stroke)
                    label(canvas, item.text, r, text, centred = true)
                }
                item.kind == BoardItemKind.TEXT -> label(canvas, item.text, r, text.apply { textSize = 16f }, centred = false).also { text.textSize = 14f }
                item.kind == BoardItemKind.CONTAINER -> {
                    stroke.color = tint ?: palette.line
                    canvas.drawRoundRect(r, 16f, 16f, stroke)
                    label(canvas, item.text, RectF(r.left, r.top, r.right, r.top + 36f), text, centred = false)
                }
                else -> {
                    fill.color = palette.card
                    canvas.drawRoundRect(r, 14f, 14f, fill)
                    stroke.color = tint ?: palette.line
                    canvas.drawRoundRect(r, 14f, 14f, stroke)
                    // A checklist's and an insert's words as the board's text has them; a photo,
                    // video or sound without words shows what it is.
                    val words = when (item.kind) {
                        BoardItemKind.CHECKLIST -> BoardEdit.plainText(Board(items = listOf(item)))
                        BoardItemKind.BLOCK -> BoardEdit.plainText(Board(items = listOf(item))).ifBlank { item.kind.label }
                        else -> item.text
                    }
                    label(canvas, words, r, text, centred = false)
                }
            }
        }

        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        (board.strokes.filter { it.highlighter } + board.strokes.filter { !it.highlighter }).forEach { s ->
            ink.color = s.color
            ink.alpha = if (s.highlighter) 102 else 255
            ink.strokeWidth = s.width
            canvas.drawPath(DrawingRenderer.strokePath(s.points), ink)
        }
        return out
    }

    /** The first lines of [words] that fit in [r]. */
    private fun label(canvas: Canvas, words: String, r: RectF, paint: Paint, centred: Boolean) {
        if (words.isBlank()) return
        val lineH = paint.textSize * 1.3f
        val lines = words.lines().filter { it.isNotBlank() }.take(((r.height() - 12f) / lineH).toInt().coerceAtLeast(1))
        var y = if (centred) r.centerY() - (lines.size - 1) * lineH / 2 + paint.textSize / 3 else r.top + 10f + paint.textSize
        lines.forEach { l ->
            val n = paint.breakText(l, true, r.width() - 20f, null)
            val shown = if (n < l.length) l.take((n - 1).coerceAtLeast(0)) + "…" else l
            val x = if (centred) r.centerX() - paint.measureText(shown) / 2 else r.left + 10f
            canvas.drawText(shown, x, y, paint)
            y += lineH
        }
    }
}
