package com.origaminotes.core.logic

import com.origaminotes.core.model.CompletedPlacement.BOTTOM
import com.origaminotes.core.model.CompletedPlacement.IN_PLACE
import com.origaminotes.core.model.NoteBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecklistTest {

    /** "A", ">a1" (sub-item), "A+" (done) — compact enough to read a whole list in one line. */
    private fun list(vararg spec: String) = spec.map { s ->
        val indent = if (s.startsWith(">")) 1 else 0
        val name = s.removePrefix(">").removeSuffix("+")
        NoteBlock.Task(id = name, text = name, indent = indent, done = s.endsWith("+"))
    }

    private fun List<NoteBlock.Task>.spec() =
        map { (if (it.indent > 0) ">" else "") + it.id + (if (it.done) "+" else "") }

    private fun Checklist.Sections.specs() =
        movable.map { it.item.id } to finished.map { (if (it.ghost) "~" else "") + it.item.id }

    // ── sections ─────────────────────────────────────────────────────────────

    @Test
    fun `a finished sub-item moves to the finished block under a ghost of its parent`() {
        val s = Checklist.sections(list("A", ">a1", ">a2+", "B"), BOTTOM)
        assertEquals(listOf("A", "a1", "B") to listOf("~A", "a2"), s.specs())
    }

    @Test
    fun `a parent finished with all its sub-items moves as one family, no ghost`() {
        val s = Checklist.sections(list("A+", ">a1+", "B"), BOTTOM)
        assertEquals(listOf("B") to listOf("A", "a1"), s.specs())
    }

    @Test
    fun `a ticked parent stays with its open sub-items`() {
        val s = Checklist.sections(list("A+", ">a1"), BOTTOM)
        assertEquals(listOf("A", "a1") to emptyList<String>(), s.specs())
    }

    @Test
    fun `in place keeps one block and no ghosts`() {
        val s = Checklist.sections(list("A", ">a1+", "B+"), IN_PLACE)
        assertEquals(listOf("A", "a1", "B") to emptyList<String>(), s.specs())
    }

    // ── ticking ──────────────────────────────────────────────────────────────

    @Test
    fun `ticking a parent ticks its family`() {
        assertEquals(listOf("A+", ">a1+", ">a2+", "B"), Checklist.toggleDone(list("A", ">a1", ">a2", "B"), "A").spec())
    }

    @Test
    fun `unticking a sub-item reopens its parent`() {
        assertEquals(listOf("A", ">a1", ">a2+"), Checklist.toggleDone(list("A+", ">a1+", ">a2+"), "a1").spec())
    }

    // ── moving ───────────────────────────────────────────────────────────────

    @Test
    fun `a parent moves with its sub-items, finished ones included`() {
        // Movable rows are A, a1, B; A's block is two rows, so B alone is left and slot 1 is after it.
        val moved = Checklist.move(list("A", ">a1", ">a2+", "B"), BOTTOM, "A", slot = 1, wantedIndent = 0)
        assertEquals(listOf("B", "A", ">a1", ">a2+"), moved.spec())
    }

    @Test
    fun `dragging right nests under the row above`() {
        val moved = Checklist.move(list("A", "B"), IN_PLACE, "B", slot = 1, wantedIndent = 1)
        assertEquals(listOf("A", ">B"), moved.spec())
    }

    @Test
    fun `dragging left takes a sub-item out from under its parent`() {
        val moved = Checklist.move(list("A", ">a1"), IN_PLACE, "a1", slot = 1, wantedIndent = 0)
        assertEquals(listOf("A", "a1"), moved.spec())
    }

    @Test
    fun `the top row cannot nest, and neither can a parent`() {
        assertEquals(0, Checklist.dropIndent(list("A", "B"), "B", slot = 0, wanted = 1))
        assertEquals(0, Checklist.dropIndent(list("A", "B", ">b1"), "B", slot = 1, wanted = 1))
    }

    @Test
    fun `a nested drop lands under the visible row above, not a finished one in between`() {
        // Stored A, D+ (finished, hidden below the line), B. Nesting X under A must not give it to D.
        val moved = Checklist.move(list("A", "D+", "B", "X"), BOTTOM, "X", slot = 1, wantedIndent = 1)
        assertEquals(listOf("A", ">X", "D+", "B"), moved.spec())
    }

    @Test
    fun `a top-level drop does not take over the finished sub-items of the row above`() {
        val moved = Checklist.move(list("A", ">a1+", "B", "X"), BOTTOM, "X", slot = 1, wantedIndent = 0)
        assertEquals(listOf("A", ">a1+", "X", "B"), moved.spec())
    }

    // ── enter / remove ───────────────────────────────────────────────────────

    @Test
    fun `enter on a parent with hidden finished sub-items adds a sibling after the family`() {
        val (result, id) = Checklist.insertAfter(list("A", ">a1+", "B"), BOTTOM, "A")
        assertEquals(listOf("A", ">a1+", id, "B"), result.spec())
    }

    @Test
    fun `enter on a parent showing sub-items adds its first sub-item`() {
        val (result, id) = Checklist.insertAfter(list("A", ">a1"), BOTTOM, "A")
        assertEquals(listOf("A", ">$id", ">a1"), result.spec())
    }

    @Test
    fun `removing a parent lifts its sub-items to the top level`() {
        assertEquals(listOf("a1", "a2", "B"), Checklist.remove(list("A", ">a1", ">a2", "B"), "A").spec())
    }

    @Test
    fun `order always matches the list`() {
        val moved = Checklist.move(list("A", "B", "C"), IN_PLACE, "C", slot = 0, wantedIndent = 0)
        assertTrue(moved.mapIndexed { i, t -> t.order == i }.all { it })
    }
}
