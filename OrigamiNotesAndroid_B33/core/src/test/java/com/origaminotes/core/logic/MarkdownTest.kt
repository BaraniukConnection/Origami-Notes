package com.origaminotes.core.logic

import com.origaminotes.core.model.NoteBlock
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownTest {

    private fun md(html: String) = Markdown.fromHtml(html)

    @Test fun `Typer's HTML becomes Markdown`() {
        assertEquals("**bold *both*** plain", md("<p><b>bold <i>both</i></b> plain</p>"))
        // Markers never open or close on a space.
        assertEquals("**bold** next", md("<p><b>bold </b>next</p>"))
        assertEquals("Один\n\nДва", md("<p>Один</p><br><p><span style=\"color: rgba(1, 2, 3, 1);\">Два</span></p>"))
        assertEquals("- a\n- b\n\nafter\n\n1. c\n2. d", md("<ul><li>a</li><li>b</li></ul><p>after</p><ol><li>c</li><li>d</li></ol>"))
        assertEquals("see [**the** site](https://a.b/c_%28d%29)", md("<p>see <a href=\"https://a.b/c_(d)\" target=\"_blank\"><b>the</b> site</a></p>"))
        assertEquals("a  \nb", md("a<br>b"))
        assertEquals("", md("<p></p><br>"))
    }

    @Test fun `text that looks like Markdown stays text`() {
        listOf("# not a heading", "- not a list", "1. not a list", "2*3*4 snake_case_name", "[x](y)", "a < b & c > d", "&lt; stays", "~~no~~", "\\ back`tick").forEach { text ->
            val written = Markdown.of(listOf(NoteBlock.Text(html = "<p>${Markdown.escapeHtml(text)}</p>")))
            assertEquals(written, text, NoteBlocks.toPlainText(Markdown.parse(written)))
        }
    }

    @Test fun `every block that is text reads back`() {
        val blocks = listOf(
            NoteBlock.Text("1", "<p>Привіт, <b>жирний <i>і похилий</i></b> <s>ні</s></p><ul><li>a</li><li>b</li></ul>"),
            NoteBlock.Code("2", "val x = \"```\"\n\n  indented"),
            NoteBlock.Quote("3", "line one\nline *two*"),
            NoteBlock.Table("4", listOf(listOf("a|b", "c"), listOf("1", "two\nlines"))),
            NoteBlock.Text("5", "<p>end</p>")
        )
        assertEquals(blocks, Markdown.parse(Markdown.of(blocks)).mapIndexed { i, b -> withId(b, "${i + 1}") })

        val tasks = listOf(
            NoteBlock.Task("1", "Buy *milk*", order = 0, done = true, description = "<p>two <b>litres</b></p><p>fresh</p>"),
            NoteBlock.Task("2", "sub", order = 1, indent = 1),
            NoteBlock.Task("3", "last", order = 2)
        )
        assertEquals(tasks, Markdown.parse(Markdown.of(tasks)).mapIndexed { i, b -> withId(b, "${i + 1}") }.map { (it as NoteBlock.Task).copy(startMinute = 540) })
    }

    @Test fun `a file from elsewhere reads as well as it can`() {
        val blocks = Markdown.parse("---\nrole: system\n---\n# Title\nsoft\nwrap __b__ *i*\n\n* one\n* two\n\n| h |\n|:-:|\n| c |")
        assertEquals(NoteBlock.Code("", "role: system"), withId(blocks[0], ""))
        assertEquals("<h1>Title</h1><p>soft wrap <b>b</b> <i>i</i></p><ul><li>one</li><li>two</li></ul>", (blocks[1] as NoteBlock.Text).html)
        assertEquals(listOf(listOf("h"), listOf("c")), (blocks[2] as NoteBlock.Table).cells)
    }

    private fun withId(b: NoteBlock, id: String): NoteBlock = when (b) {
        is NoteBlock.Text -> b.copy(id = id)
        is NoteBlock.Task -> b.copy(id = id)
        is NoteBlock.Quote -> b.copy(id = id)
        is NoteBlock.Code -> b.copy(id = id)
        is NoteBlock.Table -> b.copy(id = id)
        else -> b
    }
}
