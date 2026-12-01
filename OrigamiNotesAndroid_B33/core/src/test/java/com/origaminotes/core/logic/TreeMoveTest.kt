package com.origaminotes.core.logic

import com.origaminotes.core.model.Folder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TreeMoveTest {

    private fun folder(id: Long, parent: Long? = null, order: Int = 0) =
        Folder(id = id, name = "f$id", parentId = parent, sortOrder = order)

    /** 1 ─ 3 ─ 5,  1 ─ 4,  2 */
    private val tree = listOf(
        folder(1, order = 0), folder(2, order = 1),
        folder(3, parent = 1, order = 0), folder(4, parent = 1, order = 1),
        folder(5, parent = 3, order = 0)
    )

    @Test fun `a folder cannot go into itself or below itself`() {
        assertFalse(TreeMove.canMoveFolder(1, 1, tree))
        assertFalse(TreeMove.canMoveFolder(1, 5, tree))
        assertFalse(TreeMove.canMoveFolder(3, 5, tree))
    }

    @Test fun `dropping on the current parent is not a move`() {
        assertFalse(TreeMove.canMoveFolder(3, 1, tree))
        assertFalse(TreeMove.canMoveFolder(2, null, tree))
        assertFalse(TreeMove.canMoveNote(4, 4, tree))
    }

    @Test fun `moves a folder into another one, at the end`() {
        val after = TreeMove.moveFolder(4, 2, tree)
        assertEquals(2L, after.first { it.id == 4L }.parentId)
        val changed = TreeMove.changed(tree, after).map { it.id }
        assertTrue(4L in changed)
    }

    @Test fun `moves a sub-folder to the top level, after the roots`() {
        val after = TreeMove.moveFolder(5, null, tree)
        val moved = after.first { it.id == 5L }
        assertEquals(null, moved.parentId)
        assertEquals(2, moved.sortOrder)
    }

    @Test fun `a refused move leaves the folders as they were`() {
        assertSame(tree, TreeMove.moveFolder(1, 5, tree))
    }

    @Test fun `notes go into any existing folder or Home`() {
        assertTrue(TreeMove.canMoveNote(null, 5, tree))
        assertTrue(TreeMove.canMoveNote(5, null, tree))
        assertFalse(TreeMove.canMoveNote(null, 99, tree))
    }
}
