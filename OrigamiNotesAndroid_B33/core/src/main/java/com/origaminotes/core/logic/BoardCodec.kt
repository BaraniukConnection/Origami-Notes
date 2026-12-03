package com.origaminotes.core.logic

import com.origaminotes.core.model.Board
import com.origaminotes.core.model.BoardEdge
import com.origaminotes.core.model.BoardItem
import com.origaminotes.core.model.BoardItemKind
import com.origaminotes.core.model.BoardStroke
import com.origaminotes.core.model.NoteBlock
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/** A [Board] as the JSON kept in a Whiteboard note's `blocks` column. */
object BoardCodec {

    const val KIND = "board"

    fun encode(board: Board): String = JSONObject().apply {
        put("v", 1)
        put("kind", KIND)
        put("items", JSONArray().apply {
            board.items.forEach { i ->
                put(JSONObject().apply {
                    put("id", i.id); put("k", i.kind.name)
                    put("x", r(i.x)); put("y", r(i.y)); put("w", r(i.w)); put("h", r(i.h))
                    if (i.text.isNotEmpty()) put("t", i.text)
                    i.color?.let { put("c", it) }
                    i.noteId?.let { put("n", it) }
                    i.parentId?.let { put("p", it) }
                    // The block in the note codec's own form: one format for a block, wherever it is.
                    i.block?.let { put("b", NoteBlocks.encode(listOf(it))) }
                })
            }
        })
        put("edges", JSONArray().apply {
            board.edges.forEach { e -> put(JSONObject().apply { put("id", e.id); put("f", e.from); put("t", e.to) }) }
        })
        put("ink", JSONArray().apply {
            board.strokes.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); if (s.highlighter) put("hl", true)
                    put("c", s.color); put("w", r(s.width))
                    put("p", s.points.joinToString(",") { r(it).toString() })
                })
            }
        })
    }.toString()

    /** The board in [json], or `null` when it is not one. */
    fun decode(json: String?): Board? {
        if (json.isNullOrBlank()) return null
        return try {
            val root = JSONObject(json)
            if (root.optString("kind") != KIND) return null
            val items = root.optJSONArray("items") ?: JSONArray()
            val edges = root.optJSONArray("edges") ?: JSONArray()
            val ink = root.optJSONArray("ink") ?: JSONArray()
            val parsed = (0 until items.length()).mapNotNull { idx ->
                val o = items.getJSONObject(idx)
                val kind = BoardItemKind.entries.firstOrNull { it.name == o.optString("k") } ?: return@mapNotNull null
                val block = o.optString("b").takeIf { it.isNotBlank() }?.let { NoteBlocks.decode(it, "").firstOrNull { b -> b !is NoteBlock.Text } }
                // An insert whose block did not survive has nothing to show.
                if (kind == BoardItemKind.BLOCK && block == null) return@mapNotNull null
                BoardItem(
                    id = o.optString("id").ifBlank { NoteBlock.newId() },
                    kind = kind,
                    x = o.optDouble("x", 0.0).toFloat(), y = o.optDouble("y", 0.0).toFloat(),
                    w = o.optDouble("w", 160.0).toFloat().coerceAtLeast(kind.minW),
                    h = o.optDouble("h", 96.0).toFloat().coerceAtLeast(kind.minH),
                    text = o.optString("t", ""),
                    color = if (o.has("c")) o.getInt("c") else null,
                    noteId = if (o.has("n")) o.getLong("n") else null,
                    parentId = o.optString("p").ifBlank { null },
                    block = block
                )
            }
            val ids = parsed.map { it.id }.toSet()
            Board(
                // A parent that is gone is no parent: the item stays where it is, on its own.
                items = parsed.map { if (it.parentId != null && it.parentId !in ids) it.copy(parentId = null) else it },
                edges = (0 until edges.length()).map { edges.getJSONObject(it) }
                    .map { BoardEdge(it.optString("id").ifBlank { NoteBlock.newId() }, it.optString("f"), it.optString("t")) }
                    .filter { it.from in ids && it.to in ids },
                strokes = (0 until ink.length()).map { ink.getJSONObject(it) }.map { o ->
                    BoardStroke(
                        id = o.optString("id").ifBlank { NoteBlock.newId() },
                        highlighter = o.optBoolean("hl", false),
                        color = o.optInt("c", 0xFF000000.toInt()),
                        width = o.optDouble("w", 4.0).toFloat(),
                        points = o.optString("p").split(',').mapNotNull { it.toFloatOrNull() }
                    )
                }
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun r(v: Float): Double = (v * 10).roundToInt() / 10.0
}
