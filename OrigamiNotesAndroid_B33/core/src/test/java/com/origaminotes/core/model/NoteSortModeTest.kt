package com.origaminotes.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class NoteSortModeTest {

    private fun note(id: Long, created: Long, pinned: Boolean = false, pinOrder: Long = 0) = Note(
        id = id, title = "n$id", content = "", isPinned = pinned, pinOrder = pinOrder,
        createdAt = created, modifiedAt = 100 - created, lastOpenedAt = 0, sortOrder = 0
    )

    private fun List<Note>.ordered(mode: NoteSortMode) = sortedWith(mode.dashboardOrder()).map { it.id }

    @Test fun `each mode puts its newest first`() {
        val notes = listOf(note(1, created = 10), note(2, created = 30), note(3, created = 20))
        assertEquals(listOf(2L, 3L, 1L), notes.ordered(NoteSortMode.LAST_CREATED))
        // modifiedAt runs the other way round here.
        assertEquals(listOf(1L, 3L, 2L), notes.ordered(NoteSortMode.LAST_CHANGED))
    }

    @Test fun `pinned notes come first, in the order they were arranged`() {
        val notes = listOf(
            note(1, created = 50),
            note(2, created = 10, pinned = true, pinOrder = 1),
            note(3, created = 20, pinned = true, pinOrder = 0)
        )
        assertEquals(listOf(3L, 2L, 1L), notes.ordered(NoteSortMode.LAST_CREATED))
    }

    @Test fun `pinned notes never arranged fall back to the mode`() {
        val notes = listOf(note(1, created = 10, pinned = true), note(2, created = 30, pinned = true))
        assertEquals(listOf(2L, 1L), notes.ordered(NoteSortMode.LAST_CREATED))
    }

    @Test fun `an unknown stored name is the default, not a crash`() {
        assertEquals(NoteSortMode.DEFAULT, NoteSortMode.fromName("GONE"))
        assertEquals(NoteSortMode.DEFAULT, NoteSortMode.fromName(null))
    }
}
