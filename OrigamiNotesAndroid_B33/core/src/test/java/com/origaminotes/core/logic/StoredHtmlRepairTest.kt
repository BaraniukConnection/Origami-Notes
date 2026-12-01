package com.origaminotes.core.logic

import com.origaminotes.core.model.NoteBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoredHtmlRepairTest {

    @Test fun `named entities become UTF-8`() {
        assertEquals(
            "<p>Резюме на АІ</p>",
            StoredHtmlRepair.decodeCharacters("<p>&Rcy;&iecy;&zcy;&yucy;&mcy;&iecy; &ncy;&acy; &Acy;&Iukcy;</p>")
        )
    }

    @Test fun `numeric entities become UTF-8`() {
        assertEquals("<p>Ня ✓</p>", StoredHtmlRepair.decodeCharacters("<p>&#1053;&#x44F; &#10003;</p>"))
    }

    @Test fun `markup entities stay escaped`() {
        val html = "<p>a &amp; b &lt;tag&gt; &quot;q&quot; &nbsp; &#60; &#x26;</p>"
        assertEquals(html, StoredHtmlRepair.decodeCharacters(html))
    }

    @Test fun `unknown entities are kept`() {
        assertEquals("<p>&nosuchthing;</p>", StoredHtmlRepair.decodeCharacters("<p>&nosuchthing;</p>"))
    }

    @Test fun `repairs text blocks and leaves tasks alone`() {
        val stored = NoteBlocks.encode(
            listOf(
                NoteBlock.Text(id = "a", html = "<p>&Ncy;&ocy;&tcy;&acy;&tcy;&kcy;&acy; &amp; co</p>"),
                NoteBlock.Task(id = "b", text = "&Ncy; stays literal")
            )
        )
        val repaired = StoredHtmlRepair.repairBlocks(stored)!!
        val blocks = NoteBlocks.decode(repaired, "")
        assertEquals("<p>Нотатка &amp; co</p>", (blocks[0] as NoteBlock.Text).html)
        assertEquals("&Ncy; stays literal", (blocks[1] as NoteBlock.Task).text)
        assertEquals(NoteBlocks.decode(stored, "")[1], blocks[1])
    }

    @Test fun `nothing to repair gives null`() {
        assertNull(StoredHtmlRepair.repairBlocks(NoteBlocks.encode(listOf(NoteBlock.Text(html = "<p>Вже UTF-8 &amp;</p>")))))
        assertNull(StoredHtmlRepair.repairBlocks(null))
        assertNull(StoredHtmlRepair.repairBlocks("not json &Ncy;"))
    }

    @Test fun `repair is idempotent`() {
        val once = StoredHtmlRepair.repairBlocks(
            NoteBlocks.encode(listOf(NoteBlock.Text(html = "<p>&Rcy;&iecy;</p>")))
        )!!
        assertNull(StoredHtmlRepair.repairBlocks(once))
    }
}
