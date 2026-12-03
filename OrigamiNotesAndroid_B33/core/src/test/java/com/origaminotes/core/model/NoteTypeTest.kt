package com.origaminotes.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The stored string is a contract: renaming a constant would silently retype every saved note. */
class NoteTypeTest {

    @Test fun `stored names round trip`() {
        NoteType.entries.forEach { type ->
            assertEquals(type, NoteType.fromName(type.name))
        }
    }

    @Test fun `unknown and missing fall back to the default`() {
        assertEquals(NoteType.DEFAULT, NoteType.fromName("SPREADSHEET"))
        assertEquals(NoteType.DEFAULT, NoteType.fromName(null))
    }

    @Test fun `of reads the note's own column`() {
        assertEquals(
            NoteType.TASK_LIST,
            NoteType.of(Note(title = "", content = "", type = NoteType.TASK_LIST.name))
        )
    }

    @Test fun `task kinds are the ones holding tasks`() {
        assertTrue(NoteType.TASK_LIST.holdsTasks)
        assertTrue(!NoteType.TEXT.holdsTasks)
    }

    @Test fun `every task kind names a layout and text names none`() {
        NoteType.entries.forEach { type ->
            assertEquals(type.holdsTasks, type.taskLayout != null)
        }
    }

    @Test fun `only the time grid shows task times`() {
        assertTrue(NoteType.TASK_LIST.showsTaskTime)
        assertTrue(!NoteType.TASK.showsTaskTime)
        assertTrue(!NoteType.LIST.showsTaskTime)
        assertTrue(!NoteType.TEXT.showsTaskTime)
    }

    @Test fun `the legacy time table is not offered when creating`() {
        assertTrue(NoteType.TASK_LIST !in NoteType.offered)
        assertEquals(
            listOf(NoteType.TEXT, NoteType.TASK, NoteType.LIST, NoteType.DRAW, NoteType.WHITEBOARD),
            NoteType.offered
        )
    }

    @Test fun `notes saved as PANELS still open as Task`() {
        assertEquals(NoteType.TASK, NoteType.fromName("PANELS"))
    }
}