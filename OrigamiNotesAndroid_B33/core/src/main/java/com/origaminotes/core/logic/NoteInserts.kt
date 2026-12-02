package com.origaminotes.core.logic

import com.origaminotes.core.model.NoteBlock

/**
 * Where an insert goes among a note's blocks, and what is left when one is taken out. The screen
 * splits the text at the caret (it owns the live editors); these rules place the pieces.
 */
object NoteInserts {

    /**
     * [insert] goes where the caret is in text block [textId]: [head] is that block's text before
     * the caret, [tail] what follows it. Both halves get new ids, so the editors are built afresh
     * from them. An empty head is dropped; an empty tail is kept only when the insert would
     * otherwise end the note — there must be somewhere to go on typing. With no [textId] (no
     * caret), the insert goes at the end, followed by an empty line.
     */
    fun place(blocks: List<NoteBlock>, textId: String?, head: String, tail: String, insert: NoteBlock): List<NoteBlock> {
        val at = blocks.indexOfFirst { it.id == textId && it is NoteBlock.Text }
        if (at < 0) return blocks + insert + NoteBlock.Text()
        val pieces = buildList {
            if (!isBlankHtml(head)) add(NoteBlock.Text(html = head))
            add(insert)
            if (!isBlankHtml(tail) || at == blocks.lastIndex) add(NoteBlock.Text(html = tail))
        }
        return blocks.take(at) + pieces + blocks.drop(at + 1)
    }

    /**
     * Takes block [id] out. Two runs of text left next to each other become one, so removing an
     * insert puts the text back the way it was before it went in.
     */
    fun remove(blocks: List<NoteBlock>, id: String): List<NoteBlock> {
        val at = blocks.indexOfFirst { it.id == id }
        if (at < 0) return blocks
        val before = blocks.getOrNull(at - 1)
        val after = blocks.getOrNull(at + 1)
        val rest = blocks.filterIndexed { i, _ -> i != at }
        if (before is NoteBlock.Text && after is NoteBlock.Text) {
            val joined = NoteBlock.Text(html = joinHtml(before.html, after.html))
            return rest.take(at - 1) + joined + rest.drop(at + 1)
        }
        return rest.ifEmpty { listOf(NoteBlock.Text()) }
    }

    /** Replaces block [id] with [updated] (same id). */
    fun update(blocks: List<NoteBlock>, updated: NoteBlock): List<NoteBlock> =
        blocks.map { if (it.id == updated.id) updated else it }

    /**
     * The two halves an insert was put between, made one again. An insert cut a paragraph in two,
     * so the last paragraph of [a] and the first of [b] become one paragraph — what was a single
     * line before the insert is a single line after it is gone.
     */
    private fun joinHtml(a: String, b: String): String {
        if (isBlankHtml(a)) return b
        if (isBlankHtml(b)) return a
        val open = OPEN_P.find(b)
        return if (a.endsWith("</p>") && open != null) a.removeSuffix("</p>") + b.substring(open.range.last + 1) else a + b
    }

    private val OPEN_P = Regex("^<p(\\s[^>]*)?>")

    /** No text at all: nothing, or only empty paragraphs and line breaks. */
    fun isBlankHtml(html: String): Boolean =
        html.replace(Regex("<[^>]*>"), "").replace("&nbsp;", "").isBlank()
}
