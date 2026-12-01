package com.origaminotes.core.logic

import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.NoteBlock

/**
 * Keep-style rules for a List note over a flat list of [NoteBlock.Task]s.
 *
 * Nesting is not stored as a tree: an item with indent 1 belongs to the nearest indent-0 item
 * above it in the stored order. Every rule here keeps that reading true, so a move, a tick or a
 * delete never quietly hands a sub-item to the wrong parent — including sub-items that are out of
 * sight in the finished section.
 */
object Checklist {

    /** A rendered row: an item, or a faded copy of an open parent shown above its finished sub-items. */
    data class Line(val item: NoteBlock.Task, val ghost: Boolean = false)

    /**
     * The two blocks a list is drawn in. Rows are dragged within [movable] only; [finished] holds
     * ticked items when the placement separates them, each orphaned sub-item under a ghost of its
     * parent so it is clear where it came from.
     */
    data class Sections(
        val movable: List<Line>,
        val finished: List<Line>,
        val finishedFirst: Boolean
    )

    fun sections(items: List<NoteBlock.Task>, placement: CompletedPlacement): Sections {
        if (placement == CompletedPlacement.IN_PLACE) {
            return Sections(items.map { Line(it) }, emptyList(), finishedFirst = false)
        }
        val movable = mutableListOf<Line>()
        val finished = mutableListOf<Line>()
        families(items).forEach { family ->
            val head = items[family.first]
            val kids = family.drop(1).map { items[it] }
            if (head.done && kids.all { it.done }) {
                finished += (listOf(head) + kids).map { Line(it) }
            } else {
                // A parent stays with its open sub-items even when it is ticked itself, so an open
                // sub-item is never shown without the item it belongs to.
                movable += (listOf(head) + kids.filter { !it.done }).map { Line(it) }
                val doneKids = kids.filter { it.done }
                if (doneKids.isNotEmpty()) finished += listOf(Line(head, ghost = true)) + doneKids.map { Line(it) }
            }
        }
        return Sections(movable, finished, finishedFirst = placement == CompletedPlacement.TOP)
    }

    /** A parent ticks or unticks its whole family; unticking a sub-item reopens its parent. */
    fun toggleDone(items: List<NoteBlock.Task>, id: String): List<NoteBlock.Task> {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return items
        val item = items[index]
        val done = !item.done
        val result = items.toMutableList()
        if (item.indent == 0) {
            familyAt(items, index).forEach { result[it] = result[it].copy(done = done) }
        } else {
            result[index] = item.copy(done = done)
            val parent = parentIndex(items, index)
            if (!done && parent != null) result[parent] = result[parent].copy(done = false)
        }
        return normalized(result)
    }

    /**
     * How many rows of [movable] travel together when the row at [from] is dragged: a parent
     * brings its visible sub-items along.
     */
    fun blockSize(movable: List<NoteBlock.Task>, from: Int): Int {
        if (movable[from].indent > 0) return 1
        var end = from + 1
        while (end < movable.size && movable[end].indent > 0) end++
        return end - from
    }

    /**
     * The indent a dragged item will land with in [slot] — the gap it would fill in the movable
     * rows with its own block taken out. A sub-item needs a row above it to belong to, and an item
     * that has sub-items of its own stays top-level: the list nests one level deep, as Keep does.
     */
    fun dropIndent(items: List<NoteBlock.Task>, id: String, slot: Int, wanted: Int): Int {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0 || wanted <= 0) return 0
        val hasKids = familyAt(items, index).count() > 1
        val canNest = slot > 0 && !hasKids
        return if (canNest) NoteBlock.MAX_INDENT else 0
    }

    /** Moves the item [id] — with its whole family — into [slot] of the movable rows. */
    fun move(
        items: List<NoteBlock.Task>,
        placement: CompletedPlacement,
        id: String,
        slot: Int,
        wantedIndent: Int
    ): List<NoteBlock.Task> {
        val movable = sections(items, placement).movable.map { it.item }
        val from = movable.indexOfFirst { it.id == id }
        val index = items.indexOfFirst { it.id == id }
        if (from < 0 || index < 0) return items

        val rest = movable.toMutableList().apply { subList(from, from + blockSize(movable, from)).clear() }
        val at = slot.coerceIn(0, rest.size)
        val indent = dropIndent(items, id, at, wantedIndent)

        // The family as stored, finished sub-items included: they belong to it even off-screen.
        val family = familyAt(items, index).map { items[it] }
        val head = family.first().copy(indent = indent)
        val storedRest = items.filterNot { member -> family.any { it.id == member.id } }

        // A sub-item goes straight under the row above it. A top-level item goes right before the
        // row below it — inserting after the row above would put it between that row and its own
        // finished sub-items, and take them over.
        val insertAt = if (indent > 0) {
            storedRest.indexOf(rest[at - 1]) + 1
        } else {
            rest.getOrNull(at)?.let { storedRest.indexOf(it) } ?: storedRest.size
        }
        val result = storedRest.toMutableList().apply { addAll(insertAt, listOf(head) + family.drop(1)) }
        return normalized(result)
    }

    /** The indent buttons: the same rules as a horizontal drag, without leaving the row. */
    fun setIndent(
        items: List<NoteBlock.Task>,
        placement: CompletedPlacement,
        id: String,
        indent: Int
    ): List<NoteBlock.Task> {
        val movable = sections(items, placement).movable.map { it.item }
        val from = movable.indexOfFirst { it.id == id }
        return if (from < 0) items else move(items, placement, id, from, indent)
    }

    /**
     * Enter at the end of a row. A parent showing sub-items gets a new first sub-item; otherwise
     * the new row is a sibling placed after the whole family, so it never adopts sub-items that
     * belong to the row above. Returns the new list and the new item's id.
     */
    fun insertAfter(
        items: List<NoteBlock.Task>,
        placement: CompletedPlacement,
        id: String
    ): Pair<List<NoteBlock.Task>, String> {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return append(items)
        val item = items[index]
        val s = sections(items, placement)
        val section = if (s.movable.any { it.item.id == id }) s.movable else s.finished
        val at = section.indexOfFirst { !it.ghost && it.item.id == id }
        val showsKids = item.indent == 0 &&
            section.getOrNull(at + 1)?.let { !it.ghost && it.item.indent > 0 } == true

        val fresh = NoteBlock.Task(indent = if (item.indent > 0 || showsKids) NoteBlock.MAX_INDENT else 0)
        val insertAt = if (item.indent > 0 || showsKids) index + 1 else familyAt(items, index).last + 1
        val result = items.toMutableList().apply { add(insertAt, fresh) }
        return normalized(result) to fresh.id
    }

    fun append(items: List<NoteBlock.Task>): Pair<List<NoteBlock.Task>, String> {
        val fresh = NoteBlock.Task()
        return normalized(items + fresh) to fresh.id
    }

    /** Removing a parent lifts its sub-items to the top level instead of giving them to a neighbour. */
    fun remove(items: List<NoteBlock.Task>, id: String): List<NoteBlock.Task> {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return items
        val kids = if (items[index].indent == 0) familyAt(items, index).drop(1).toSet() else emptySet()
        return normalized(items.mapIndexedNotNull { i, item ->
            when {
                i == index -> null
                i in kids -> item.copy(indent = 0)
                else -> item
            }
        })
    }

    /** Stored indices of the item at [index] and, if it is a parent, the sub-items under it. */
    fun familyAt(items: List<NoteBlock.Task>, index: Int): IntRange {
        if (items[index].indent > 0) return index..index
        var end = index + 1
        while (end < items.size && items[end].indent > 0) end++
        return index until end
    }

    private fun parentIndex(items: List<NoteBlock.Task>, index: Int): Int? =
        (index - 1 downTo 0).firstOrNull { items[it].indent == 0 }

    /** Stored order split into families. A sub-item with no parent above it heads its own. */
    private fun families(items: List<NoteBlock.Task>): List<IntRange> {
        val result = mutableListOf<IntRange>()
        var i = 0
        while (i < items.size) {
            val family = if (items[i].indent == 0) familyAt(items, i) else i..i
            result += family
            i = family.last + 1
        }
        return result
    }

    /** Order renumbered to match the list; the first row can never be a sub-item. */
    private fun normalized(items: List<NoteBlock.Task>) = items.mapIndexed { i, item ->
        item.copy(
            order = i,
            indent = if (i == 0) 0 else item.indent.coerceIn(0, NoteBlock.MAX_INDENT)
        )
    }
}
