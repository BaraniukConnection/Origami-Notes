package com.origaminotes.core.logic.oaf

import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.model.Board
import com.origaminotes.core.model.BoardEdge
import com.origaminotes.core.model.BoardItem
import com.origaminotes.core.model.BoardItemKind
import com.origaminotes.core.model.BoardStroke
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.logic.Markdown
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/** A [Board] as OAF's `canvas` block. The words on cards live in blocks of their own. */
internal object OafCanvas {

    private val SHAPES = mapOf(
        BoardItemKind.RECT to "rectangle", BoardItemKind.CIRCLE to "ellipse",
        BoardItemKind.TRIANGLE to "triangle", BoardItemKind.DIAMOND to "diamond"
    )

    /** [cardRef] stores a card's content and returns the link to it; [uidOf] names a linked note. */
    fun write(board: Board, cardRef: (List<NoteBlock>) -> String, uidOf: (Long) -> String?): JSONObject {
        val items = JSONArray()
        board.items.forEach { i ->
            items.put(JSONObject().apply {
                put("id", i.id)
                when {
                    i.kind.isShape -> { put("kind", "shape"); put("shape", SHAPES.getValue(i.kind)); label(i.text) }
                    i.kind == BoardItemKind.CONTAINER -> { put("kind", "group"); label(i.text) }
                    else -> {
                        put("kind", "card")
                        put("ref", if (i.kind == BoardItemKind.LINK) i.noteId?.let(uidOf)?.let { Oaf.DOCUMENT_LINK + it } ?: JSONObject.NULL else cardRef(contentOf(i)))
                        // A linked note may not be in the archive: its name still says what was linked.
                        if (i.kind == BoardItemKind.LINK) label(i.text)
                        put("extensions", JSONObject().put(Oaf.APP, JSONObject().put("kind", i.kind.name)))
                    }
                }
                put("x", r(i.x)); put("y", r(i.y)); put("w", r(i.w)); put("h", r(i.h))
                i.color?.let { put("color", hex(it)) }
                i.parentId?.let { put("parent", it) }
            })
        }
        board.edges.forEach { e ->
            items.put(JSONObject().put("id", e.id).put("kind", "arrow").put("from", e.from).put("to", e.to))
        }
        board.strokes.forEach { s ->
            items.put(
                JSONObject().put("id", s.id).put("kind", "stroke")
                    .put("tool", if (s.highlighter) "highlighter" else "pen")
                    .put("color", hex(s.color)).put("width", r(s.width))
                    .put("points", JSONArray().apply { s.points.forEach { put(r(it)) } })
            )
        }
        return JSONObject().put("items", items)
    }

    /** A board read back, with the notes its link cards point at by uid: item id → uid. */
    data class Read(val board: Board, val links: Map<String, String>)

    /** [content] gives the note blocks behind a card's `ref`. */
    fun read(json: JSONObject, content: (String) -> List<NoteBlock>): Read {
        val array = json.optJSONArray("items") ?: JSONArray()
        val items = mutableListOf<BoardItem>()
        val edges = mutableListOf<BoardEdge>()
        val strokes = mutableListOf<BoardStroke>()
        val links = mutableMapOf<String, String>()
        (0 until array.length()).mapNotNull { array.optJSONObject(it) }.forEach { o ->
            val id = o.optString("id").ifBlank { NoteBlock.newId() }
            fun add(kind: BoardItemKind, text: String = "", block: NoteBlock? = null) {
                items += BoardItem(
                    id = id, kind = kind, text = text, block = block,
                    x = o.float("x", 0f), y = o.float("y", 0f),
                    w = o.float("w", 160f).coerceAtLeast(kind.minW), h = o.float("h", 96f).coerceAtLeast(kind.minH),
                    color = color(o.optString("color")), parentId = o.optString("parent").ifBlank { null }
                )
            }
            when (o.optString("kind")) {
                "shape" -> add(SHAPES.entries.firstOrNull { it.value == o.optString("shape") }?.key ?: BoardItemKind.RECT, o.optString("label"))
                "group" -> add(BoardItemKind.CONTAINER, o.optString("label"))
                "arrow" -> edges += BoardEdge(id, o.optString("from"), o.optString("to"))
                "stroke" -> {
                    val points = o.optJSONArray("points") ?: JSONArray()
                    strokes += BoardStroke(
                        id = id, highlighter = o.optString("tool") == "highlighter",
                        color = color(o.optString("color")) ?: 0xFF000000.toInt(), width = o.float("width", 4f),
                        points = (0 until points.length()).map { points.optDouble(it, 0.0).toFloat() }.let { it.take(it.size / 2 * 2) }
                    )
                }
                "card" -> {
                    val ref = o.optString("ref")
                    val stored = o.optJSONObject("extensions")?.optJSONObject(Oaf.APP)?.optString("kind")
                    val kind = BoardItemKind.entries.firstOrNull { it.name == stored }
                    if (ref.startsWith(Oaf.DOCUMENT_LINK) || kind == BoardItemKind.LINK) {
                        links[id] = ref.removePrefix(Oaf.DOCUMENT_LINK)
                        add(BoardItemKind.LINK, o.optString("label"))
                    } else {
                        val blocks = content(ref)
                        val insert = blocks.singleOrNull()?.takeIf { it !is NoteBlock.Text && it !is NoteBlock.Task }
                        when {
                            kind == BoardItemKind.CODE && insert is NoteBlock.Code -> add(kind, insert.code)
                            kind == BoardItemKind.QUOTE && insert is NoteBlock.Quote -> add(kind, insert.text)
                            insert != null -> add(BoardItemKind.BLOCK, block = insert)
                            blocks.isNotEmpty() && blocks.all { it is NoteBlock.Task } ->
                                add(BoardItemKind.CHECKLIST, blocks.joinToString("\n") { (it as NoteBlock.Task).let { t -> (if (t.done) "[x] " else "[ ] ") + t.text } })
                            else -> add(if (kind == BoardItemKind.TEXT) kind else BoardItemKind.CARD, NoteBlocks.toPlainText(blocks))
                        }
                    }
                }
            }
        }
        val ids = items.map { it.id }.toSet()
        return Read(
            Board(
                items.map { if (it.parentId != null && it.parentId !in ids) it.copy(parentId = null) else it },
                edges.filter { it.from in ids && it.to in ids },
                strokes
            ),
            links
        )
    }

    /** What is on a card, as the note blocks that say the same. */
    private fun contentOf(item: BoardItem): List<NoteBlock> = when (item.kind) {
        BoardItemKind.BLOCK -> listOfNotNull(item.block)
        BoardItemKind.CODE -> listOf(NoteBlock.Code(code = item.text))
        BoardItemKind.QUOTE -> listOf(NoteBlock.Quote(text = item.text))
        BoardItemKind.CHECKLIST -> item.text.lines().mapIndexed { i, line ->
            NoteBlock.Task(text = line.removePrefix("[x] ").removePrefix("[ ] "), done = line.startsWith("[x] "), order = i)
        }
        else -> listOf(NoteBlock.Text(html = Markdown.escapeHtml(item.text).replace("\n", "<br>")))
    }

    private fun JSONObject.label(text: String) { if (text.isNotEmpty()) put("label", text) }
    private fun JSONObject.float(key: String, fallback: Float) = optDouble(key, fallback.toDouble()).toFloat()

    private fun r(v: Float): Double = (v * 10).roundToInt() / 10.0

    /** ARGB → `#RRGGBB`, or `#RRGGBBAA` when it is not opaque. */
    internal fun hex(argb: Int): String {
        val alpha = argb ushr 24
        return "#%06X".format(argb and 0xFFFFFF) + if (alpha == 0xFF) "" else "%02X".format(alpha)
    }

    internal fun color(text: String): Int? {
        val hex = text.removePrefix("#")
        val value = hex.toLongOrNull(16) ?: return null
        return when (hex.length) {
            6 -> (0xFF000000 or value).toInt()
            8 -> ((value and 0xFF shl 24) or (value ushr 8)).toInt()
            else -> null
        }
    }
}
