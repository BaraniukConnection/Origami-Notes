package com.origaminotes.app.feature.board

import kotlin.math.hypot
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.MediaKind
import android.text.TextUtils
import android.text.TextPaint
import android.text.StaticLayout
import android.text.Layout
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
 * A whiteboard as a still picture: for the Dashboard card, the widget and an exported PNG. Items
 * are plain frames with their words, tables, photos, arrows and ink — not the editor's rendering.
 */
object BoardRenderer {

    /** The colours a picture is drawn in: the theme's, read by the caller. */
    data class Palette(val ink: Int, val muted: Int, val line: Int, val fill: Int, val accent: Int, val card: Int)

    /**
     * The board fitted into [widthPx] (height follows its shape, up to twice the width); `null` when
     * empty. [photo] loads an inserted photo; without it a photo is its name on a card.
     */
    fun picture(board: Board, widthPx: Int, palette: Palette, photo: (NoteBlock.Media) -> Bitmap? = { null }): Bitmap? {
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
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 14f; color = palette.ink }

        val byId = board.items.associateBy { it.id }
        stroke.color = palette.muted
        board.edges.forEach { e ->
            val from = byId[e.from] ?: return@forEach
            val to = byId[e.to] ?: return@forEach
            val s = edgeEnd(to, from); val t = edgeEnd(from, to)
            canvas.drawLine(s.x, s.y, t.x, t.y, stroke)
            val length = hypot(t.x - s.x, t.y - s.y)
            if (length > 1f) {
                val ux = (t.x - s.x) / length; val uy = (t.y - s.y) / length
                fill.color = palette.muted
                canvas.drawPath(Path().apply {
                    moveTo(t.x, t.y)
                    lineTo(t.x - ux * 12 - uy * 6, t.y - uy * 12 + ux * 6)
                    lineTo(t.x - ux * 12 + uy * 6, t.y - uy * 12 - ux * 6)
                    close()
                }, fill)
            }
        }

        BoardEdit.drawOrder(board).forEach { item ->
            val r = RectF(item.x, item.y, item.right, item.bottom)
            val tint = item.color
            val block = item.block
            val picture = (block as? NoteBlock.Media)?.takeIf { it.kind == MediaKind.IMAGE }?.let(photo)
            when {
                picture != null -> {
                    canvas.drawBitmap(picture, null, r, Paint(Paint.FILTER_BITMAP_FLAG))
                    picture.recycle()
                }
                block is NoteBlock.Table -> table(canvas, block, r, text, stroke.apply { color = palette.muted; strokeWidth = 1f }).also { stroke.strokeWidth = 2f }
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

    /** Equal columns, and rows sharing the height — as the editor lays a table out. */
    private fun table(canvas: Canvas, table: NoteBlock.Table, r: RectF, text: TextPaint, line: Paint) {
        val rowH = r.height() / table.cells.size
        table.cells.forEachIndexed { y, row ->
            val columnW = r.width() / row.size
            row.forEachIndexed { x, cell ->
                val box = RectF(r.left + x * columnW, r.top + y * rowH, r.left + (x + 1) * columnW, r.top + (y + 1) * rowH)
                canvas.drawRect(box, line)
                label(canvas, cell, box, text, centred = false)
            }
        }
    }

    /** The lines of [words], wrapped, that fit in [r]; the last one ends in "…" when more follow. */
    private fun label(canvas: Canvas, words: String, r: RectF, paint: TextPaint, centred: Boolean) {
        if (words.isBlank()) return
        val width = (r.width() - 20f).toInt().coerceAtLeast(1)
        val lines = ((r.height() - 12f) / (paint.textSize * 1.3f)).toInt().coerceAtLeast(1)
        val layout = StaticLayout.Builder.obtain(words, 0, words.length, paint, width)
            .setAlignment(if (centred) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).build()
        canvas.save()
        canvas.translate(r.left + 10f, if (centred) r.centerY() - layout.height / 2f else r.top + 8f)
        layout.draw(canvas)
        canvas.restore()
    }
}
