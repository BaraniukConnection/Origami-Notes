package com.origaminotes.core.logic

import com.origaminotes.core.logic.Markdown.escapeHtml
import com.origaminotes.core.model.NoteBlock

/** A note as one web page, for the system's "Save as PDF". Black on white whatever the app's theme. */
object NoteHtml {

    /** [images] are the photos as `data:` addresses, by block id. */
    fun page(title: String, blocks: List<NoteBlock>, showTime: Boolean, images: Map<String, String>): String = buildString {
        append("<!DOCTYPE html><html><head><meta charset=\"utf-8\"><title>").append(escapeHtml(title)).append("</title><style>").append(CSS).append("</style></head><body>")
        if (title.isNotBlank()) append("<h1>").append(escapeHtml(title)).append("</h1>")
        blocks.forEach { append(of(it, showTime, images)) }
        append("</body></html>")
    }

    private fun of(b: NoteBlock, showTime: Boolean, images: Map<String, String>): String = when (b) {
        is NoteBlock.Text -> b.html
        is NoteBlock.Task -> buildString {
            append("<div class=\"task\" style=\"margin-left:").append(b.indent * 24).append("px\">").append(if (b.done) "☑ " else "☐ ")
            if (showTime) append("<b>").append(NoteBlocks.formatTime(b.startMinute)).append("–").append(NoteBlocks.formatTime(b.endMinute)).append("</b> ")
            append(if (b.done) "<s>${lines(b.text)}</s>" else lines(b.text))
            if (b.description.isNotBlank()) append("<div class=\"about\">").append(b.description).append("</div>")
            append("</div>")
        }
        is NoteBlock.Quote -> "<blockquote>${lines(b.text)}</blockquote>"
        is NoteBlock.Code -> "<pre>${escapeHtml(b.code)}</pre>"
        is NoteBlock.Table -> b.cells.joinToString("", "<table>", "</table>") { row -> row.joinToString("", "<tr>", "</tr>") { "<td>${lines(it)}</td>" } }
        is NoteBlock.LinkCard -> "<p><a href=\"${escapeHtml(b.url)}\">${escapeHtml(b.title.ifBlank { b.url })}</a></p>"
        is NoteBlock.Media -> images[b.id]?.let { "<p><img src=\"$it\"></p>" } ?: "<p class=\"file\">${escapeHtml(b.name)}</p>"
    }

    /** Links between notes work only inside the app; outside it their words stay, the link does not. */
    fun withoutNoteLinks(blocks: List<NoteBlock>): List<NoteBlock> = blocks.map { b ->
        fun strip(html: String) = NOTE_LINK.replace(html, "$1")
        when (b) {
            is NoteBlock.Text -> b.copy(html = strip(b.html))
            is NoteBlock.Task -> b.copy(description = strip(b.description))
            else -> b
        }
    }

    private val NOTE_LINK = Regex("<a href=\"${NoteBlock.NOTE_LINK_SCHEME}://[^\"]*\"[^>]*>(.*?)</a>")

    private fun lines(text: String) = escapeHtml(text).replace("\n", "<br>")

    private const val CSS =
        "body{font:12pt sans-serif;color:#000;line-height:1.5}h1{font-size:20pt}p{margin:0 0 6pt}" +
            "img{max-width:100%;max-height:230mm}table{border-collapse:collapse;margin:8pt 0}td{border:1px solid #999;padding:4pt 8pt}" +
            "pre{white-space:pre-wrap;background:#f2f2f2;padding:8pt;font:10pt monospace}blockquote{font-style:italic;border-left:3px solid #999;margin:8pt 0;padding-left:10pt}" +
            ".task{margin-bottom:4pt}.about{margin-left:20px;color:#444}.file{color:#666;font-style:italic}.task,tr,img,blockquote{break-inside:avoid}"
}
