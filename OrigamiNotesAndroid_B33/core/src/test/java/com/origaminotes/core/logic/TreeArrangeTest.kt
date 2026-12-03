package com.origaminotes.core.logic

import com.origaminotes.core.logic.TreeArrange.Key
import com.origaminotes.core.logic.TreeArrange.Spot
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TreeArrangeTest {

    private fun folder(id: Long, parent: Long? = null, order: Int = 0) =
        Folder(id = id, name = "f$id", parentId = parent, sortOrder = order)

    private fun note(id: Long, folder: Long? = null, order: Long = 0) =
        Note(id = id, title = "n$id", content = "", folderId = folder, sortOrder = order)

    /** Top: F1, N10, F2.  F1: F3, then N11, N12 (N11 newest). */
    private val folders = listOf(folder(1, order = 0), folder(2, order = 2), folder(3, parent = 1))
    private val notes = listOf(note(10, order = 1), note(11, folder = 1, order = 900), note(12, folder = 1, order = 500))

    /** The tree as the user sees it after a change. */
    private fun after(change: TreeArrange.Change): Pair<List<Folder>, List<Note>> {
        val f = folders.map { f -> change.folders.firstOrNull { it.id == f.id } ?: f }
        val n = notes.map { n -> change.notes[n.id]?.let { (p, o) -> n.copy(folderId = p, sortOrder = o) } ?: n }
        return f to n
    }

    @Test fun `reads the top level mixed, and a folder as sub-folders then newest notes`() {
        assertEquals(listOf(Key.F(1), Key.N(10), Key.F(2)), TreeArrange.siblings(null, folders, notes))
        assertEquals(listOf(Key.F(3), Key.N(11), Key.N(12)), TreeArrange.siblings(1, folders, notes))
    }

    @Test fun `reorders the top level`() {
        val (f, n) = after(TreeArrange.arrange(Key.F(2), Spot.Before(Key.F(1)), folders, notes))
        assertEquals(listOf(Key.F(2), Key.F(1), Key.N(10)), TreeArrange.siblings(null, f, n))
    }

    @Test fun `moves a note out of a folder next to a top-level row`() {
        val (f, n) = after(TreeArrange.arrange(Key.N(12), Spot.After(Key.F(1)), folders, notes))
        assertEquals(listOf(Key.F(1), Key.N(12), Key.N(10), Key.F(2)), TreeArrange.siblings(null, f, n))
        assertEquals(listOf(Key.F(3), Key.N(11)), TreeArrange.siblings(1, f, n))
    }

    @Test fun `reorders notes inside a folder`() {
        val (f, n) = after(TreeArrange.arrange(Key.N(12), Spot.Before(Key.N(11)), folders, notes))
        assertEquals(listOf(Key.F(3), Key.N(12), Key.N(11)), TreeArrange.siblings(1, f, n))
    }

    @Test fun `a note dropped before a sub-folder still comes after the sub-folders`() {
        val (f, n) = after(TreeArrange.arrange(Key.N(10), Spot.Before(Key.F(3)), folders, notes))
        assertEquals(listOf(Key.F(3), Key.N(10), Key.N(11), Key.N(12)), TreeArrange.siblings(1, f, n))
    }

    @Test fun `nests a folder at the end of another`() {
        val (f, n) = after(TreeArrange.arrange(Key.F(2), Spot.Into(1), folders, notes))
        assertEquals(listOf(Key.F(3), Key.F(2), Key.N(11), Key.N(12)), TreeArrange.siblings(1, f, n))
        assertEquals(listOf(Key.F(1), Key.N(10)), TreeArrange.siblings(null, f, n))
    }

    @Test fun `never into itself, never next to itself, never a no-op`() {
        assertFalse(TreeArrange.canDrop(Key.F(1), Spot.Into(3), folders, notes))
        assertFalse(TreeArrange.canDrop(Key.F(1), Spot.Before(Key.N(11)), folders, notes))
        assertFalse(TreeArrange.canDrop(Key.F(2), Spot.Before(Key.F(2)), folders, notes))
        assertFalse(TreeArrange.canDrop(Key.N(10), Spot.After(Key.F(1)), folders, notes))
        assertTrue(TreeArrange.canDrop(Key.N(10), Spot.Into(2), folders, notes))
    }
}
