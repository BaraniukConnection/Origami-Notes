package com.origaminotes.core.logic

import com.origaminotes.core.model.MediaKind
import com.origaminotes.core.model.NoteBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InsertsTest {

    private val quote = NoteBlock.Quote(id = "q", text = "To be")

    @Test fun `insert splits the text at the caret`() {
        val text = NoteBlock.Text(id = "t", html = "<p>ab</p>")
        val out = NoteInserts.place(listOf(text), "t", "<p>a</p>", "<p>b</p>", quote)
        assertEquals(3, out.size)
        assertEquals("<p>a</p>", (out[0] as NoteBlock.Text).html)
        assertEquals(quote, out[1])
        assertEquals("<p>b</p>", (out[2] as NoteBlock.Text).html)
        assertTrue(out[0].id != "t" && out[2].id != "t")
    }

    @Test fun `empty head is dropped, empty tail kept only at the end`() {
        val a = NoteBlock.Text(id = "a", html = "<p>x</p>")
        val b = NoteBlock.Text(id = "b", html = "<p>y</p>")
        val atStart = NoteInserts.place(listOf(a, NoteBlock.Quote(id = "q0"), b), "a", "<p></p>", "<p>x</p>", quote)
        assertEquals(4, atStart.size)
        assertEquals("q", atStart[0].id)
        assertEquals("<p>x</p>", (atStart[1] as NoteBlock.Text).html)
        assertEquals(listOf("q0", "b"), atStart.drop(2).map { it.id })

        val atEnd = NoteInserts.place(listOf(a), "a", "<p>x</p>", "<p></p>", quote)
        assertEquals(3, atEnd.size)
        assertTrue(atEnd.last() is NoteBlock.Text)

        val inMiddle = NoteInserts.place(listOf(a, b), "a", "<p>x</p>", "<br>", quote)
        assertEquals(3, inMiddle.size)
        assertEquals("b", inMiddle.last().id)
    }

    @Test fun `no caret puts the insert at the end with a line after it`() {
        val out = NoteInserts.place(listOf(NoteBlock.Text(id = "a")), null, "", "", quote)
        assertEquals(listOf("a", "q"), out.take(2).map { it.id })
        assertTrue(out.last() is NoteBlock.Text)
    }

    @Test fun `removing an insert joins the text around it`() {
        val out = NoteInserts.remove(
            listOf(NoteBlock.Text(id = "a", html = "<p>a</p>"), quote, NoteBlock.Text(id = "b", html = "<p>b</p>")), "q"
        )
        assertEquals(1, out.size)
        // The insert had cut one paragraph in two: it is one again.
        assertEquals("<p>ab</p>", (out[0] as NoteBlock.Text).html)

        // Cut at a paragraph's end: the tail starts with the empty rest of that paragraph.
        val atBreak = NoteInserts.remove(
            listOf(NoteBlock.Text(html = "<p>one</p>"), quote, NoteBlock.Text(html = "<p></p><p>two</p>")), "q"
        )
        assertEquals("<p>one</p><p>two</p>", (atBreak[0] as NoteBlock.Text).html)

        val last = NoteInserts.remove(listOf(quote), "q")
        assertEquals(1, last.size)
        assertTrue(last[0] is NoteBlock.Text)
    }

    @Test fun `codec round-trips every insert`() {
        val blocks = listOf(
            NoteBlock.Text(id = "t", html = "<p>x</p>"),
            quote,
            NoteBlock.Code(id = "c", code = "val a = 1\nprint(a)"),
            NoteBlock.Table(id = "tb", cells = listOf(listOf("a", "b"), listOf("c", "d"))),
            NoteBlock.LinkCard(id = "l", url = "https://example.com", title = "Example", image = "l.jpg"),
            NoteBlock.Media(id = "m", kind = MediaKind.AUDIO, uri = "content://x/1", name = "Voice.m4a")
        )
        assertEquals(blocks, NoteBlocks.decode(NoteBlocks.encode(blocks), ""))
        val plain = NoteBlocks.toPlainText(blocks)
        assertTrue("To be" in plain)
        assertTrue("print(a)" in plain)
        assertTrue("a · b" in plain)
        assertTrue("Example — https://example.com" in plain)
        assertTrue("Voice.m4a" in plain)
    }

    @Test fun `table rules keep it rectangular`() {
        var t = TableEdit.normalise(listOf(listOf("a", "b"), listOf("c")))
        assertEquals(listOf(listOf("a", "b"), listOf("c", "")), t)
        t = TableEdit.addColumn(TableEdit.addRow(t))
        assertEquals(3, t.size)
        assertTrue(t.all { it.size == 3 })
        t = TableEdit.moveRow(t, 0, 2)
        assertEquals(listOf("a", "b", ""), t[2])
        t = TableEdit.moveColumn(t, 0, 1)
        assertEquals(listOf("b", "a", ""), t[2])
        t = TableEdit.setCell(t, 0, 0, "z")
        assertEquals("z", t[0][0])
        // A table keeps at least one row and one column.
        assertEquals(listOf(listOf("x")), TableEdit.deleteColumn(TableEdit.deleteRow(listOf(listOf("x")), 0), 0))
    }

    @Test fun `link preview reads open graph, then the title`() {
        val html = """<html><head><title> Fallback </title>
            <meta content="/img/card.png" property="og:image">
            <meta property="og:title" content="Tom &amp; Jerry"></head></html>"""
        val p = LinkPreviews.parse(html, "https://www.example.com/a/b.html?x=1")
        assertEquals("Tom & Jerry", p.title)
        assertEquals("https://www.example.com/img/card.png", p.imageUrl)

        val bare = LinkPreviews.parse("<title>Just a page</title>", "https://example.com")
        assertEquals("Just a page", bare.title)
        assertNull(bare.imageUrl)

        assertEquals("https://example.com/a/pic.jpg", LinkPreviews.resolve("pic.jpg", "https://example.com/a/page"))
        assertEquals("https://example.com/pic.jpg", LinkPreviews.resolve("pic.jpg", "https://example.com"))
        assertEquals("https://cdn.x/p.png", LinkPreviews.resolve("//cdn.x/p.png", "https://example.com"))
        assertEquals("example.com", LinkPreviews.hostOf("https://www.example.com/path?q"))
    }
}
