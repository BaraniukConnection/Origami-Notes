package com.origaminotes.core.logic

import com.origaminotes.core.model.Board
import com.origaminotes.core.model.BoardItem
import com.origaminotes.core.model.BoardItemKind
import com.origaminotes.core.model.BoardStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardEditTest {

    private val box = BoardItem(id = "box", kind = BoardItemKind.CONTAINER, x = 0f, y = 0f, w = 400f, h = 300f, text = "Plans")
    private val inner = BoardItem(id = "inner", kind = BoardItemKind.CONTAINER, x = 20f, y = 40f, w = 200f, h = 200f)
    private val shape = BoardItem(id = "sq", kind = BoardItemKind.RECT, x = 600f, y = 0f, w = 80f, h = 80f, text = "Idea")

    @Test fun `an item dropped on a container goes into the innermost one`() {
        var b = BoardEdit.add(BoardEdit.add(Board(), box), inner)
        assertEquals("box", b.items.first { it.id == "inner" }.parentId)
        b = BoardEdit.add(b, shape)
        assertNull(b.items.first { it.id == "sq" }.parentId)
        b = BoardEdit.settle(BoardEdit.move(b, "sq", -520f, 60f), "sq")
        assertEquals("inner", b.items.first { it.id == "sq" }.parentId)
    }

    @Test fun `a container takes what is in it along`() {
        var b = BoardEdit.add(BoardEdit.add(BoardEdit.add(Board(), box), inner), shape.copy(x = 60f, y = 80f))
        b = BoardEdit.move(b, "box", 100f, 10f)
        assertEquals(160f, b.items.first { it.id == "sq" }.x)
        assertEquals(120f, b.items.first { it.id == "inner" }.x)
    }

    @Test fun `a container never lands inside itself`() {
        var b = BoardEdit.add(BoardEdit.add(Board(), box), inner)
        b = BoardEdit.settle(BoardEdit.move(b, "box", 50f, 50f), "box")
        assertNull(b.items.first { it.id == "box" }.parentId)
    }

    @Test fun `deleting a container keeps what was in it, and its arrows go`() {
        var b = BoardEdit.add(BoardEdit.add(BoardEdit.add(Board(), box), inner), shape)
        b = BoardEdit.connect(b, "inner", "sq")
        b = BoardEdit.delete(b, "inner")
        assertTrue(b.edges.isEmpty())
        b = BoardEdit.delete(BoardEdit.add(b, shape.copy(id = "in", x = 50f, y = 50f)), "box")
        assertNull(b.items.first { it.id == "in" }.parentId)
    }

    @Test fun `one arrow between two items, none to itself`() {
        var b = Board(items = listOf(box, shape))
        b = BoardEdit.connect(b, "box", "sq")
        b = BoardEdit.connect(b, "sq", "box")
        b = BoardEdit.connect(b, "sq", "sq")
        assertEquals(1, b.edges.size)
    }

    @Test fun `the eraser takes the strokes it touches`() {
        val near = BoardStroke(id = "n", highlighter = false, color = 0, width = 4f, points = listOf(0f, 0f, 10f, 0f))
        val far = BoardStroke(id = "f", highlighter = false, color = 0, width = 4f, points = listOf(500f, 500f))
        val b = BoardEdit.erase(Board(strokes = listOf(near, far)), listOf(9f, 3f), radius = 8f)
        assertEquals(listOf("f"), b.strokes.map { it.id })
    }

    @Test fun `round trips, and the words are searchable`() {
        val list = BoardItem(id = "l", kind = BoardItemKind.CHECKLIST, x = 0f, y = 400f, w = 160f, h = 80f, text = "[x] Milk\n[ ] Bread")
        val b = BoardEdit.connect(Board(items = listOf(box, shape, list)), "box", "sq")
        assertEquals(b, BoardCodec.decode(BoardCodec.encode(b)))
        assertEquals("Plans\nIdea\n✓ Milk\n○ Bread", BoardEdit.plainText(b))
    }

    @Test fun `an insert travels with the board, block and all`() {
        val table = BoardItem(id = "t", kind = BoardItemKind.BLOCK, x = 0f, y = 0f, w = 320f, h = 160f,
            block = com.origaminotes.core.model.NoteBlock.Table(id = "tb", cells = listOf(listOf("a", "b"))))
        val back = BoardCodec.decode(BoardCodec.encode(Board(items = listOf(table))))!!
        assertEquals(table, back.items.single())
        assertTrue("a · b" in BoardEdit.plainText(back))
    }

    @Test fun `a table, photo or video only scales, other inserts reflow`() {
        val photo = BoardItem(id = "p", kind = BoardItemKind.BLOCK, x = 0f, y = 0f, w = 200f, h = 100f,
            block = com.origaminotes.core.model.NoteBlock.Media(kind = com.origaminotes.core.model.MediaKind.IMAGE, uri = "content://x"))
        val quote = photo.copy(id = "q", block = com.origaminotes.core.model.NoteBlock.Quote(text = "q"))
        val b = BoardEdit.resizeWidth(Board(items = listOf(photo, quote)), "p", 400f)
        assertEquals(400f, b.items[0].w); assertEquals(200f, b.items[0].h)
        val c = BoardEdit.resizeWidth(b, "q", 300f)
        assertEquals(300f, c.items[1].w); assertEquals(100f, c.items[1].h)
        assertEquals(240f, BoardEdit.fitHeight(c, "q", 240f).items[1].h)
    }
}
