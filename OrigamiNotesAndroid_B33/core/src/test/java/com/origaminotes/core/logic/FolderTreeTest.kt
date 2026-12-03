package com.origaminotes.core.logic

import com.origaminotes.core.model.Folder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderTreeTest {

    private fun folder(id: Long, parent: Long? = null, order: Int = 0) =
        Folder(id = id, name = "f$id", parentId = parent, sortOrder = order)

    /**
     * 1 ─ 3 ─ 5
     *   └ 4
     * 2
     */
    private val tree = listOf(
        folder(1, order = 0), folder(2, order = 1),
        folder(3, parent = 1, order = 0), folder(4, parent = 1, order = 1),
        folder(5, parent = 3, order = 0)
    )

    private fun List<Folder>.childIds(parent: Long?) = FolderTree.childrenOf(parent, this).map { it.id }

    @Test fun `panels follow the roots in order with their subtrees`() {
        val panels = FolderTree.panels(tree.shuffled())
        assertEquals(listOf(1L, 2L), panels.map { it.root.id })
        assertEquals(
            listOf(3L to 0, 5L to 1, 4L to 0),
            FolderTree.flatten(panels.first().subtree).map { (f, depth) -> f.id to depth }
        )
        assertTrue(panels.last().subtree.isEmpty())
    }

    @Test fun `descendants are found at any depth`() {
        assertEquals(setOf(3L, 4L, 5L), FolderTree.descendantIds(1, tree))
        assertEquals(emptySet<Long>(), FolderTree.descendantIds(2, tree))
    }

    @Test fun `nesting appends after the target's own sub-folders`() {
        val result = tree.let { FolderTree.nestUnder(2, 1, it) }
        assertEquals(listOf(3L, 4L, 2L), result.childIds(1))
    }

    @Test fun `a folder cannot be nested into itself or into its own subtree`() {
        assertSame(tree, FolderTree.nestUnder(1, 1, tree))
        assertSame(tree, FolderTree.nestUnder(1, 5, tree))
        assertSame(tree, FolderTree.move(1, 5, null, tree))
        assertSame(tree, FolderTree.move(1, 1, null, tree))
    }

    @Test fun `reordering among siblings renumbers them`() {
        val result = FolderTree.move(4, 1, 3, tree)
        assertEquals(listOf(4L, 3L), result.childIds(1))
        assertEquals(listOf(0, 1), FolderTree.childrenOf(1, result).map { it.sortOrder })
    }

    @Test fun `moving to another parent closes the gap it leaves`() {
        val result = FolderTree.move(3, 2, null, tree)
        assertEquals(listOf(4L), result.childIds(1))
        assertEquals(0, result.first { it.id == 4L }.sortOrder)
        assertEquals(listOf(3L), result.childIds(2))
        // Its own sub-folders come along untouched.
        assertEquals(listOf(5L), result.childIds(3))
    }

    @Test fun `un-nesting to the root inserts before the named root`() {
        val result = FolderTree.move(5, null, 2, tree)
        assertEquals(listOf(1L, 5L, 2L), result.childIds(null))
    }

    @Test fun `an unknown insert-before means the end`() {
        val result = FolderTree.move(5, null, 99, tree)
        assertEquals(listOf(1L, 2L, 5L), result.childIds(null))
    }

    @Test fun `path names every ancestor`() {
        assertEquals("f1 / f3 / f5", FolderTree.path(tree.first { it.id == 5L }, tree))
        assertEquals("f2", FolderTree.path(tree.first { it.id == 2L }, tree))
    }

    @Test fun `a looping parent chain does not hang`() {
        val loop = listOf(folder(1, parent = 2), folder(2, parent = 1))
        FolderTree.path(loop.first(), loop)
        assertFalse(FolderTree.isSelfOrDescendant(1, 99, loop))
        assertEquals(setOf(1L, 2L), FolderTree.descendantIds(1, loop))
    }

    @Test fun `parents come before their children whatever order they arrive in`() {
        val sorted = FolderTree.parentsFirst(tree.reversed())
        val position = sorted.withIndex().associate { (i, f) -> f.id to i }
        sorted.forEach { f -> f.parentId?.let { assertTrue(position.getValue(it) < position.getValue(f.id)) } }
        assertEquals(tree.size, sorted.size)
    }

    @Test fun `folders with a missing parent are kept, last`() {
        val orphan = folder(7, parent = 42)
        assertEquals(listOf(1L, 7L), FolderTree.parentsFirst(listOf(orphan, folder(1))).map { it.id })
    }
}
