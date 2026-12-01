package com.origaminotes.core.logic

import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteSearchTest {

    private val folders = listOf(
        Folder(id = 1, name = "Food"),
        Folder(id = 2, name = "Home", parentId = 1),
        Folder(id = 3, name = "Робота")
    )

    private fun note(id: Long, title: String, content: String = "", folder: Long? = null, type: NoteType = NoteType.DEFAULT) =
        Note(id = id, title = title, content = content, folderId = folder, type = type.name)

    private fun ids(query: String, notes: List<Note>) = NoteSearch.search(query, notes, folders).map { it.note.id }

    @Test fun `finds notes in every folder and at Home`() {
        val notes = listOf(
            note(1, "Borscht", "beets", folder = 2),
            note(2, "Shopping", "beets, bread"),
            note(3, "Other", "nothing here", folder = 3)
        )
        assertEquals(listOf(1L, 2L), ids("BEETS", notes))
    }

    @Test fun `matches title and content, every word in any order`() {
        val notes = listOf(note(1, "Plan", "buy milk and eggs"), note(2, "Milk", "only"))
        assertEquals(listOf(1L), ids("eggs milk", notes))
        assertEquals(listOf(1L), ids("plan  eggs", notes))
    }

    @Test fun `cyrillic is case-insensitive and keeps its own letters`() {
        val notes = listOf(note(1, "Резюме на АІ тренінг"), note(2, "Мий посуд"), note(3, "Мии"))
        assertEquals(listOf(1L), ids("резюме аі", notes))
        assertEquals(listOf(2L), ids("мий", notes))
        assertEquals(listOf(3L), ids("мии", notes))
    }

    @Test fun `latin accents are ignored`() {
        val notes = listOf(note(1, "Café crème"))
        assertEquals(listOf(1L), ids("cafe creme", notes))
        assertEquals(listOf(1L), ids("CAFÉ", notes))
    }

    @Test fun `task and list text is found through the plain mirror`() {
        val notes = listOf(
            note(1, "Day", "○ call the bank", type = NoteType.entries.first { it.holdsTasks }),
        )
        assertEquals(listOf(1L), ids("bank", notes))
    }

    @Test fun `results carry the folder path`() {
        val hits = NoteSearch.search("x", listOf(note(1, "x", folder = 2), note(2, "x")), folders)
        assertEquals("Food > Home", hits[0].folderPath)
        assertEquals(null, hits[1].folderPath)
    }

    @Test fun `a blank query finds nothing`() {
        assertTrue(NoteSearch.search("   ", listOf(note(1, "a")), folders).isEmpty())
    }
}
