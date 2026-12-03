package com.origaminotes.core.logic

import com.origaminotes.core.model.DrawLayer
import com.origaminotes.core.model.DrawOp
import com.origaminotes.core.model.DrawShape
import com.origaminotes.core.model.Drawing
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * A [Drawing] as the JSON kept in a Draw note's `blocks` column. Points are written as one string
 * of numbers rounded to a tenth of a pixel — far smaller than a JSON array of them.
 *
 * ponytail: the drawing lives in the note's row. A very large drawing (≈1 MB) would strain Room's
 * cursor window; move layer ops to files next to the database if that ever happens.
 */
object DrawingCodec {

    const val KIND = "draw"

    fun encode(drawing: Drawing): String = JSONObject().apply {
        put("v", 1)
        put("kind", KIND)
        put("w", drawing.width)
        put("h", drawing.height)
        put("layers", JSONArray().apply {
            drawing.layers.forEach { layer ->
                put(JSONObject().apply {
                    put("id", layer.id)
                    put("name", layer.name)
                    put("vis", layer.visible)
                    put("op", layer.opacity.toDouble())
                    put("ops", JSONArray().apply { layer.ops.forEach { put(encodeOp(it)) } })
                })
            }
        })
    }.toString()

    /** The drawing in [json], or `null` when it is not one (a new note, a damaged row). */
    fun decode(json: String?): Drawing? {
        if (json.isNullOrBlank()) return null
        return try {
            val root = JSONObject(json)
            if (root.optString("kind") != KIND) return null
            val layers = root.getJSONArray("layers")
            Drawing(
                width = root.getInt("w").coerceIn(1, 4096),
                height = root.getInt("h").coerceIn(1, 8192),
                layers = (0 until layers.length()).map { i ->
                    val o = layers.getJSONObject(i)
                    val ops = o.optJSONArray("ops") ?: JSONArray()
                    DrawLayer(
                        id = o.optString("id").ifBlank { com.origaminotes.core.model.NoteBlock.newId() },
                        name = o.optString("name", "Layer ${i + 1}"),
                        visible = o.optBoolean("vis", true),
                        opacity = o.optDouble("op", 1.0).toFloat().coerceIn(0f, 1f),
                        ops = (0 until ops.length()).mapNotNull { decodeOp(ops.getJSONObject(it)) }
                    )
                }.take(Drawing.MAX_LAYERS).ifEmpty { listOf(DrawLayer(name = "Layer 1")) }
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun encodeOp(op: DrawOp): JSONObject = JSONObject().apply {
        when (op) {
            is DrawOp.Stroke -> {
                put("t", "s"); put("c", op.color); put("w", op.width.toDouble()); put("a", op.alpha.toDouble())
                if (op.erase) put("e", true)
                put("p", writePoints(op.points))
            }
            is DrawOp.Shape -> {
                put("t", "g"); put("k", op.kind.name); put("c", op.color); put("w", op.width.toDouble())
                put("a", op.alpha.toDouble()); put("p", writePoints(listOf(op.x1, op.y1, op.x2, op.y2)))
            }
            is DrawOp.Fill -> {
                put("t", "f"); put("x", op.x); put("y", op.y); put("c", op.color); put("a", op.alpha.toDouble())
            }
        }
    }

    private fun decodeOp(o: JSONObject): DrawOp? {
        val color = o.optInt("c", 0xFF000000.toInt())
        val alpha = o.optDouble("a", 1.0).toFloat().coerceIn(0f, 1f)
        return when (o.optString("t")) {
            "s" -> DrawOp.Stroke(color, o.optDouble("w", 8.0).toFloat(), alpha, o.optBoolean("e", false), readPoints(o.optString("p")))
            "g" -> {
                val p = readPoints(o.optString("p"))
                if (p.size < 4) return null
                DrawOp.Shape(
                    DrawShape.entries.firstOrNull { it.name == o.optString("k") } ?: DrawShape.LINE,
                    color, o.optDouble("w", 8.0).toFloat(), alpha, p[0], p[1], p[2], p[3]
                )
            }
            "f" -> DrawOp.Fill(o.optInt("x"), o.optInt("y"), color, alpha)
            else -> null
        }
    }

    private fun writePoints(points: List<Float>): String = points.joinToString(",") { v ->
        val tenths = (v * 10).roundToInt()
        if (tenths % 10 == 0) (tenths / 10).toString() else (tenths / 10.0).toString()
    }

    private fun readPoints(s: String): List<Float> =
        if (s.isBlank()) emptyList() else s.split(',').mapNotNull { it.toFloatOrNull() }
}
