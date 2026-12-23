package com.origaminotes.core.logic

import com.origaminotes.core.model.NoteBlock

/**
 * Note blocks as Markdown and back: CommonMark with GFM tables, task lists and strikethrough.
 * Colours, sizes and underlining have no Markdown and are left out.
 */
object Markdown {

    // ── Writing ──────────────────────────────────────────────────────────────

    fun of(blocks: List<NoteBlock>): String = buildString {
        blocks.forEachIndexed { i, block ->
            val md = of(block)
            if (md.isBlank()) return@forEachIndexed
            // Tasks next to each other are one list; anything else is a paragraph of its own.
            if (isNotEmpty()) append(if (block is NoteBlock.Task && blocks[i - 1] is NoteBlock.Task) "\n" else "\n\n")
            append(md)
        }
        if (isNotEmpty()) append('\n')
    }

    private fun of(block: NoteBlock): String = when (block) {
        is NoteBlock.Text -> fromHtml(block.html)
        is NoteBlock.Task -> buildString {
            val pad = "  ".repeat(block.indent)
            append(pad).append(if (block.done) "- [x] " else "- [ ] ").append(escape(block.text.replace('\n', ' ')))
            val description = fromHtml(block.description)
            if (description.isNotBlank()) append("\n\n").append(description.prependIndent("$pad  ")).append('\n')
        }
        is NoteBlock.Quote -> block.text.lines().joinToString("  \n") { "> " + escapeLine(it) }
        is NoteBlock.Code -> {
            // Longer than any run of backticks inside, so the code cannot close its own fence.
            val fence = "`".repeat(maxOf(3, (Regex("`+").findAll(block.code).maxOfOrNull { it.value.length } ?: 0) + 1))
            "$fence\n${block.code}\n$fence"
        }
        is NoteBlock.Table -> block.cells.mapIndexed { i, row ->
            val line = row.joinToString(" | ", "| ", " |") { escape(it).replace("|", "\\|").replace("\n", "<br>") }
            if (i == 0) line + "\n" + row.joinToString(" | ", "| ", " |") { "---" } else line
        }.joinToString("\n")
        is NoteBlock.LinkCard -> "[${escape(block.title.ifBlank { block.url })}](${address(block.url)})"
        is NoteBlock.Media -> "*${escape(block.name.ifBlank { block.kind.name.lowercase() })}*"
    }

    /** The HTML Typer writes: `<p>`, `<br>`, `<ul>`/`<ol>`, `<a>` and span tags. */
    fun fromHtml(html: String): String {
        val out = mutableListOf<String>()
        val para = Inline()
        var list: String? = null
        var number = 0
        val open = ArrayDeque<String>()
        var href: String? = null

        fun flush() {
            val text = para.finish()
            if (text.isBlank()) return
            val marker = when (list) { null -> ""; "ul" -> "- "; else -> "${number + 1}. " }
            // Items of one list sit on consecutive lines.
            if (list != null && number++ > 0) out[out.lastIndex] = out.last() + "\n" + marker + text
            else out.add(marker + text)
        }

        TOKEN.findAll(html).forEach { m ->
            val raw = m.value
            if (!raw.startsWith("<") || raw.length < 2) {
                para.add(unescape(raw), open, href)
                return@forEach
            }
            val name = raw.trim('<', '>', '/', ' ').substringBefore(' ').substringBefore('/').lowercase()
            val closing = raw.startsWith("</")
            when (name) {
                "br" -> para.lineBreak()
                "p", "div", "li" -> flush()
                "h1", "h2", "h3", "h4", "h5", "h6" -> { flush(); if (closing) open.remove(name) else open.addLast(name) }
                "ul", "ol" -> { flush(); list = if (closing) null else name; number = 0 }
                "a" -> href = if (closing) null else HREF.find(raw)?.groupValues?.get(1)?.let(::unescape)
                else -> if (closing) { if (name in open) open.removeAt(open.lastIndexOf(name)) } else if (!raw.endsWith("/>")) open.addLast(name)
            }
        }
        flush()
        return out.joinToString("\n\n")
    }

    /** One paragraph being written: markers open and close around the runs, never around spaces. */
    private class Inline {
        private val out = StringBuilder()
        private var open = emptyList<String>()
        private var link: String? = null
        private var spaces = ""
        private var heading = 0

        fun add(text: String, tags: Collection<String>, href: String?) {
            val flat = text.replace('\n', ' ')
            if (flat.isBlank()) { spaces += flat; return }
            if (out.isEmpty()) heading = tags.firstOrNull { it.length == 2 && it[0] == 'h' && it[1] in '1'..'6' }?.get(1)?.digitToInt() ?: 0
            val wanted = buildList {
                if (tags.any { it == "b" || it == "strong" }) add("**")
                if (tags.any { it == "i" || it == "em" }) add("*")
                if (tags.any { it == "s" || it == "strike" || it == "del" }) add("~~")
                if ("code" in tags) add("`")
            }
            if (href != link) closeAll()
            val keep = open.zip(wanted).takeWhile { (a, b) -> a == b }.size
            close(keep)
            val lineStart = out.isEmpty() || out.last() == '\n'
            if (!lineStart) out.append(spaces).append(flat.takeWhile { it.isWhitespace() })
            if (href != null && link == null) { out.append('['); link = href }
            wanted.drop(keep).forEach { out.append(it) }
            open = wanted
            val core = flat.trim()
            out.append(if ("`" in wanted) core.replace('`', '\'') else if (lineStart && wanted.isEmpty() && href == null) escapeLine(core) else escape(core))
            spaces = flat.takeLastWhile { it.isWhitespace() }
        }

        fun lineBreak() {
            if (out.isEmpty()) return
            closeAll()
            spaces = ""
            out.append("  \n")
        }

        private fun close(keep: Int) {
            open.drop(keep).reversed().forEach { out.append(it) }
            open = open.take(keep)
        }

        private fun closeAll() {
            close(0)
            link?.let { out.append("](").append(address(it)).append(')') }
            link = null
        }

        fun finish(): String {
            closeAll()
            val text = out.toString().trim()
            val prefix = if (heading > 0 && text.isNotEmpty()) "#".repeat(heading) + " " else ""
            out.clear(); spaces = ""; heading = 0
            return prefix + text
        }
    }

    private fun address(url: String) = url.replace(" ", "%20").replace("(", "%28").replace(")", "%29")

    private fun escape(text: String): String = text.replace(SPECIAL) { "\\" + it.value }

    /** [escape], plus what means something only at the start of a line: `#`, `-`, `+`, `1.`, `---`. */
    private fun escapeLine(text: String): String {
        val safe = escape(text)
        return when {
            safe.startsWith("#") || safe.startsWith("-") || safe.startsWith("+") || safe.startsWith("|") -> "\\$safe"
            NUMBERED.containsMatchIn(safe) -> safe.replaceFirst(Regex("([.)])"), "\\\\$1")
            else -> safe
        }
    }

    // ── Reading ──────────────────────────────────────────────────────────────

    /**
     * [md] as note blocks. Not a full CommonMark reader: what it does not know stays as the text
     * it was written as, so nothing is lost.
     */
    fun parse(md: String): List<NoteBlock> {
        val lines = md.replace("\r\n", "\n").lines()
        val blocks = mutableListOf<NoteBlock>()
        val html = StringBuilder()
        val para = mutableListOf<String>()
        var list: String? = null
        var i = 0

        fun endParagraph() {
            if (para.isNotEmpty()) html.append("<p>").append(inlineHtml(para.joinToString("\n"))).append("</p>")
            para.clear()
        }
        fun endList() { list?.let { html.append("</$it>") }; list = null }
        fun endText() {
            endParagraph(); endList()
            if (html.isNotEmpty()) blocks.add(NoteBlock.Text(html = html.toString()))
            html.clear()
        }
        fun item(tag: String, text: String) {
            endParagraph()
            if (list != tag) { endList(); html.append("<$tag>"); list = tag }
            html.append("<li>").append(inlineHtml(text)).append("</li>")
        }

        // YAML front matter (an `instruction` block) is kept, as code.
        if (lines.first() == "---") {
            val end = lines.drop(1).indexOf("---")
            if (end >= 0) { blocks.add(NoteBlock.Code(code = lines.subList(1, end + 1).joinToString("\n"))); i = end + 2 }
        }
        while (i < lines.size) {
            val line = lines[i]
            val fence = FENCE.find(line)?.groupValues?.get(1)
            val task = TASK.find(line)
            when {
                fence != null -> {
                    endText()
                    val code = lines.drop(i + 1).takeWhile { !(it.trim().startsWith(fence) && it.trim().all { c -> c == fence[0] }) }
                    blocks.add(NoteBlock.Code(code = code.joinToString("\n")))
                    i += code.size + 1
                }
                task != null -> {
                    endText()
                    val (pad, tick, text) = task.destructured
                    // A description: the indented lines under the task.
                    var next = i + 1
                    val about = mutableListOf<String>()
                    while (next < lines.size && (lines[next].isBlank() || lines[next].startsWith("$pad  ")) && !TASK.containsMatchIn(lines[next])) {
                        about.add(lines[next].removePrefix("$pad  ")); next++
                    }
                    val description = about.joinToString("\n").trim()
                    blocks.add(
                        NoteBlock.Task(
                            text = plain(text), done = tick != " ",
                            order = blocks.count { it is NoteBlock.Task },
                            indent = (pad.length / 2).coerceIn(0, NoteBlock.MAX_INDENT),
                            description = if (description.isEmpty()) "" else parse(description).joinToString("") { (it as? NoteBlock.Text)?.html ?: "<p>${escapeHtml(NoteBlocks.toPlainText(listOf(it)))}</p>" }
                        )
                    )
                    i = next - 1
                }
                line.startsWith(">") -> {
                    endText()
                    val quote = lines.drop(i).takeWhile { it.startsWith(">") }
                    blocks.add(NoteBlock.Quote(text = quote.joinToString("\n") { plain(it.removePrefix(">").removePrefix(" ").trimEnd()) }))
                    i += quote.size - 1
                }
                '|' in line && lines.getOrNull(i + 1)?.let { DELIMITER.matches(it) } == true -> {
                    endText()
                    val rows = lines.drop(i + 2).takeWhile { '|' in it && it.isNotBlank() }
                    blocks.add(NoteBlock.Table(cells = TableEdit.normalise((listOf(line) + rows).map(::cells))))
                    i += rows.size + 1
                }
                line.isBlank() -> { endParagraph(); endList() }
                HEADING.containsMatchIn(line) -> {
                    endParagraph(); endList()
                    val (marks, text) = HEADING.find(line)!!.destructured
                    html.append("<h${marks.length}>").append(inlineHtml(text)).append("</h${marks.length}>")
                }
                BULLET.containsMatchIn(line) -> item("ul", BULLET.find(line)!!.groupValues[1])
                NUMBERED_ITEM.containsMatchIn(line) -> item("ol", NUMBERED_ITEM.find(line)!!.groupValues[1])
                else -> { endList(); para.add(line) }
            }
            i++
        }
        endText()
        return blocks
    }

    private fun cells(row: String): List<String> =
        row.trim().removePrefix("|").removeSuffix("|").split(Regex("(?<!\\\\)\\|"))
            .map { plain(it.trim().replace("\\|", "|").replace("<br>", "\\\n")) }

    /** Inline Markdown as plain text — for what holds no formatting: a task, a cell, a quote. */
    private fun plain(text: String): String =
        unescape(inlineHtml(text).replace("<br>", "\n").replace(Regex("<[^>]*>"), ""))

    /**
     * ponytail: matches each marker with the nearest closing one, no CommonMark flanking rules;
     * swap in a real parser if foreign files start reading wrong.
     */
    internal fun inlineHtml(text: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            val mark = listOf("**", "__", "~~", "*", "_").firstOrNull { text.startsWith(it, i) }
            val link = if (c == '[') LINK.find(text, i)?.takeIf { it.range.first == i } else null
            when {
                c == '\\' && text.getOrNull(i + 1) == '\n' -> { out.append("<br>"); i += 2 }
                c == '\\' && text.getOrNull(i + 1)?.let { it in PUNCTUATION } == true -> { out.append(escapeHtml(text[i + 1].toString())); i += 2 }
                text.startsWith("  \n", i) -> { out.append("<br>"); i += 3 }
                c == '\n' -> { out.append(' '); i++ }
                c == '`' && text.indexOf('`', i + 1) > 0 -> {
                    val end = text.indexOf('`', i + 1)
                    out.append("<code>").append(escapeHtml(text.substring(i + 1, end))).append("</code>"); i = end + 1
                }
                link != null -> {
                    out.append("<a href=\"").append(escapeHtml(link.groupValues[2])).append("\" target=\"_blank\">")
                        .append(inlineHtml(link.groupValues[1])).append("</a>")
                    i = link.range.last + 1
                }
                mark != null -> {
                    val end = closing(text, mark, i + mark.length)
                    val inWord = c == '_' && text.getOrNull(i - 1)?.isLetterOrDigit() == true
                    if (end < 0 || inWord) { out.append(mark); i += mark.length }
                    else {
                        val tag = when (mark) { "**", "__" -> "b"; "~~" -> "s"; else -> "i" }
                        out.append("<$tag>").append(inlineHtml(text.substring(i + mark.length, end))).append("</$tag>")
                        i = end + mark.length
                    }
                }
                else -> { out.append(escapeHtml(c.toString())); i++ }
            }
        }
        return out.toString()
    }

    /** Where [mark] closes, or -1. In a run of three the outer pair closes last: `**a *b***`. */
    private fun closing(text: String, mark: String, from: Int): Int {
        if (text.getOrNull(from)?.isWhitespace() != false) return -1
        var i = from
        while (i < text.length) {
            when {
                text[i] == '\\' -> i += 2
                text.startsWith(mark, i) && i > from && !text[i - 1].isWhitespace() -> {
                    if (mark.length == 2) {
                        var end = i
                        while (text.getOrNull(end + 2) == mark[0]) end++
                        return end
                    }
                    // A single marker does not close on half of a double one.
                    if (text.getOrNull(i + 1) == mark[0]) i += 2 else return i
                }
                else -> i++
            }
        }
        return -1
    }

    fun escapeHtml(text: String): String =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun unescape(text: String): String = text
        .replace("&nbsp;", " ").replace("&quot;", "\"").replace("&apos;", "'").replace("&#39;", "'")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")

    private val TOKEN = Regex("<[a-zA-Z/][^>]*>|[^<]+|<")
    private val HREF = Regex("href=\"([^\"]*)\"")
    private val SPECIAL = Regex("[\\\\`*_\\[\\]<>~]|&(?=#?\\w+;)")
    private val NUMBERED = Regex("^\\d{1,9}[.)](\\s|$)")
    private const val PUNCTUATION = "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~"
    private val FENCE = Regex("^\\s{0,3}(`{3,}|~{3,})")
    private val TASK = Regex("^(\\s*)[-*+] \\[([ xX])] ?(.*)$")
    private val HEADING = Regex("^(#{1,6})\\s+(.*?)\\s*#*$")
    private val BULLET = Regex("^\\s*[-*+]\\s+(.*)$")
    private val NUMBERED_ITEM = Regex("^\\s*\\d{1,9}[.)]\\s+(.*)$")
    private val DELIMITER = Regex("^\\s*\\|?\\s*:?-+:?\\s*(\\|\\s*:?-+:?\\s*)*\\|?\\s*$")
    private val LINK = Regex("\\[((?:[^\\[\\]\\\\]|\\\\.)*)]\\(\\s*<?([^\\s)>]*)>?[^)]*\\)")
}
