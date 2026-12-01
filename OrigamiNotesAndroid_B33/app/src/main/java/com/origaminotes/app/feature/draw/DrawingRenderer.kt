package com.origaminotes.app.feature.draw

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import com.origaminotes.core.logic.FloodFill
import com.origaminotes.core.model.DrawLayer
import com.origaminotes.core.model.DrawOp
import com.origaminotes.core.model.DrawShape
import com.origaminotes.core.model.Drawing
import kotlin.math.roundToInt

/**
 * Turns a [Drawing]'s ops into pixels with android.graphics, so the editor, the Dashboard card and
 * the widget all draw it the same way. A layer is replayed op by op onto its own bitmap; a fill
 * looks at the layer as it is at that moment, so the replay order is the drawing order.
 */
object DrawingRenderer {

    /** The page colour under every layer. A drawing is on paper, in both themes. */
    const val PAPER = 0xFFFFFFFF.toInt()

    fun newLayerBitmap(drawing: Drawing, scale: Float = 1f): Bitmap = Bitmap.createBitmap(
        (drawing.width * scale).roundToInt().coerceAtLeast(1),
        (drawing.height * scale).roundToInt().coerceAtLeast(1),
        Bitmap.Config.ARGB_8888
    )

    /** Clears [bitmap] and draws every op of [layer] onto it. */
    fun replay(layer: DrawLayer, bitmap: Bitmap, scale: Float = 1f) {
        bitmap.eraseColor(0)
        val canvas = Canvas(bitmap)
        layer.ops.forEach { apply(it, canvas, bitmap, scale) }
    }

    /** Draws one op onto a layer's [bitmap] through its [canvas]. */
    fun apply(op: DrawOp, canvas: Canvas, bitmap: Bitmap, scale: Float = 1f) {
        when (op) {
            is DrawOp.Stroke -> canvas.drawPath(strokePath(op.points, scale), strokePaint(op.color, op.width * scale, op.alpha, op.erase))
            is DrawOp.Shape -> shape(op, canvas, scale)
            is DrawOp.Fill -> fill(bitmap, (op.x * scale).roundToInt(), (op.y * scale).roundToInt(), withAlpha(op.color, op.alpha))
        }
    }

    /** A figure, outlined. Also how the editor draws one live while it is being dragged out. */
    fun shape(op: DrawOp.Shape, canvas: Canvas, scale: Float = 1f) {
        val paint = strokePaint(op.color, op.width * scale, op.alpha, erase = false)
        val l = minOf(op.x1, op.x2) * scale; val t = minOf(op.y1, op.y2) * scale
        val r = maxOf(op.x1, op.x2) * scale; val b = maxOf(op.y1, op.y2) * scale
        when (op.kind) {
            DrawShape.LINE -> canvas.drawLine(op.x1 * scale, op.y1 * scale, op.x2 * scale, op.y2 * scale, paint)
            DrawShape.RECT -> canvas.drawRect(RectF(l, t, r, b), paint)
            DrawShape.ELLIPSE -> canvas.drawOval(RectF(l, t, r, b), paint)
        }
    }

    // ponytail: a fill reads and writes the whole layer (≈2M pixels) on the calling thread — fine for
    // a tap; replaying many fills after an undo can take a moment. Cache per-op snapshots if it drags.
    private fun fill(bitmap: Bitmap, x: Int, y: Int, color: Int) {
        val w = bitmap.width; val h = bitmap.height
        if (x !in 0 until w || y !in 0 until h) return
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        FloodFill.fill(pixels, w, h, x, y, color)
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    fun withAlpha(color: Int, alpha: Float): Int =
        (((color ushr 24) * alpha).roundToInt().coerceIn(0, 255) shl 24) or (color and 0xFFFFFF)

    fun strokePaint(color: Int, width: Float, alpha: Float, erase: Boolean) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        if (erase) xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        else this.color = withAlpha(color, alpha)
    }

    /** A smooth path through the points: quadratic curves through the midpoints, like a pen. */
    fun strokePath(points: List<Float>, scale: Float = 1f): Path {
        val path = Path()
        if (points.size < 2) return path
        val x0 = points[0] * scale; val y0 = points[1] * scale
        path.moveTo(x0, y0)
        if (points.size == 2) { path.lineTo(x0 + 0.1f, y0); return path }
        var i = 2
        var px = x0; var py = y0
        while (i + 1 < points.size) {
            val x = points[i] * scale; val y = points[i + 1] * scale
            path.quadTo(px, py, (px + x) / 2, (py + y) / 2)
            px = x; py = y
            i += 2
        }
        path.lineTo(px, py)
        return path
    }

    /**
     * The whole drawing as one picture [widthPx] wide, on paper: for the Dashboard card and the
     * widget. Every visible layer is replayed at that size and laid down with its opacity.
     */
    fun picture(drawing: Drawing, widthPx: Int): Bitmap {
        val scale = widthPx.toFloat() / drawing.width
        val out = newLayerBitmap(drawing, scale)
        out.eraseColor(PAPER)
        val canvas = Canvas(out)
        val layer = newLayerBitmap(drawing, scale)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        drawing.layers.filter { it.visible && it.ops.isNotEmpty() }.forEach {
            replay(it, layer, scale)
            paint.alpha = (it.opacity * 255).roundToInt()
            canvas.drawBitmap(layer, 0f, 0f, paint)
        }
        layer.recycle()
        return out
    }
}
