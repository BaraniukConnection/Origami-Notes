package com.origaminotes.core.logic

import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.TaskImportance
import com.origaminotes.core.model.TaskLayout
import com.origaminotes.core.model.TaskTileSize
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class NoteBlocksTest {

    private fun plainOf(html: String) =
        NoteBlocks.toPlainText(listOf(NoteBlock.Text(html = html)))

    @Test fun `strips paragraph wrappers`() {
        assertEquals("Hello", plainOf("<p>Hello</p>"))
    }

    @Test fun `strips inline formatting`() {
        assertEquals("bold and italic", plainOf("<p><b>bold</b> and <i>italic</i></p>"))
    }

    @Test fun `strips span styles`() {
        assertEquals(
            "colored",
            plainOf("<p><span style=\"color: #13ECA4;\">colored</span></p>")
        )
    }

    @Test fun `keeps link text but drops markup`() {
        assertEquals(
            "see Recipes here",
            plainOf("<p>see <a href=\"origaminote://4\">Recipes</a> here</p>")
        )
    }

    @Test fun `multiple paragraphs become newlines`() {
        assertEquals("one\ntwo", plainOf("<p>one</p><p>two</p>"))
    }

    @Test fun `unescapes entities`() {
        assertEquals("a < b & c", plainOf("<p>a &lt; b &amp; c</p>"))
    }

    @Test fun `nbsp becomes a space`() {
        assertEquals("a b", plainOf("<p>a&nbsp;b</p>"))
    }

    // ── Task blocks ─────────────────────────────────────────────────────────

    @Test fun `task survives an encode decode round trip`() {
        val task = NoteBlock.Task(
            text = "Standup", startMinute = 9 * 60 + 30, durationMinutes = 45, done = true
        )
        val decoded = NoteBlocks.decode(NoteBlocks.encode(listOf(task)), "")
        assertEquals(listOf(task), decoded)
    }

    @Test fun `mixed text and task blocks round trip in order`() {
        val blocks = listOf(
            NoteBlock.Text(html = "<p>hi</p>"),
            NoteBlock.Task(text = "Call", startMinute = 60, durationMinutes = 30)
        )
        assertEquals(blocks, NoteBlocks.decode(NoteBlocks.encode(blocks), ""))
    }

    @Test fun `out of range start is clamped on read`() {
        val json = """{"v":1,"blocks":[{"id":"a","t":"task","text":"x","start":99999,"dur":30}]}"""
        val task = NoteBlocks.decode(json, "").single() as NoteBlock.Task
        assertEquals(NoteBlock.DAY_MINUTES - 1, task.startMinute)
    }

    @Test fun `task end never runs past midnight`() {
        val task = NoteBlock.Task(startMinute = 23 * 60, durationMinutes = 600)
        assertEquals(NoteBlock.DAY_MINUTES, task.endMinute)
    }

    @Test fun `tasks are returned in list order not time order`() {
        // Deliberately reversed times: order wins, the clock does not.
        val first = NoteBlock.Task(text = "first", order = 0, startMinute = 18 * 60)
        val second = NoteBlock.Task(text = "second", order = 1, startMinute = 7 * 60)
        val json = NoteBlocks.encode(listOf(second, first))
        assertEquals(listOf("first", "second"), NoteBlocks.tasksOf(json).map { it.text })
    }

    @Test fun `notes written before order keep their stored sequence`() {
        val json = """{"v":1,"blocks":[
            {"id":"a","t":"task","text":"one","start":600},
            {"id":"b","t":"task","text":"two","start":540}]}"""
        assertEquals(listOf("one", "two"), NoteBlocks.tasksOf(json).map { it.text })
    }

    @Test fun `order survives a round trip`() {
        val tasks = listOf(
            NoteBlock.Task(text = "a", order = 5),
            NoteBlock.Task(text = "b", order = 9)
        )
        assertEquals(tasks, NoteBlocks.decode(NoteBlocks.encode(tasks), ""))
    }

    @Test fun `task plain text reads like the grid`() {
        val task = NoteBlock.Task(text = "Gym", startMinute = 7 * 60 + 5, done = false)
        assertEquals("○ Gym", NoteBlocks.toPlainText(listOf(task)))
    }

    // ── Nearest task ────────────────────────────────────────────────────────

    private fun task(text: String, hour: Int, done: Boolean = false) =
        NoteBlock.Task(text = text, startMinute = hour * 60, durationMinutes = 60, done = done)

    @Test fun `picks the next task still ahead`() {
        val tasks = listOf(task("morning", 8), task("noon", 12), task("evening", 18))
        assertEquals("noon", NoteBlocks.nextTask(tasks, 11 * 60)?.text)
    }

    @Test fun `a task in progress is still the next one`() {
        val tasks = listOf(task("standup", 9), task("lunch", 13))
        // 09:30 — inside the standup, which has not ended
        assertEquals("standup", NoteBlocks.nextTask(tasks, 9 * 60 + 30)?.text)
    }

    @Test fun `skips completed tasks`() {
        val tasks = listOf(task("done thing", 8, done = true), task("real one", 9))
        assertEquals("real one", NoteBlocks.nextTask(tasks, 7 * 60)?.text)
    }

    @Test fun `falls back to overdue work when nothing is ahead`() {
        val tasks = listOf(task("missed", 8), task("finished", 9, done = true))
        assertEquals("missed", NoteBlocks.nextTask(tasks, 23 * 60)?.text)
    }

    @Test fun `all done shows the last task`() {
        val tasks = listOf(task("a", 8, done = true), task("b", 9, done = true))
        assertEquals("b", NoteBlocks.nextTask(tasks, 23 * 60)?.text)
    }

    @Test fun `empty list has no next task`() {
        assertEquals(null, NoteBlocks.nextTask(emptyList(), 12 * 60))
    }

    @Test fun `done task is marked in plain text`() {
        val task = NoteBlock.Task(text = "Gym", startMinute = 7 * 60, done = true)
        assertEquals("✓ Gym", NoteBlocks.toPlainText(listOf(task)))
    }

    // ── Free slot search ────────────────────────────────────────────────────

    private fun at(hour: Int, mins: Int = 60, id: String = NoteBlock.newId()) =
        NoteBlock.Task(id = id, startMinute = hour * 60, durationMinutes = mins)

    @Test fun `empty day keeps the requested time`() {
        assertEquals(14 * 60, NoteBlocks.firstFreeStart(emptyList(), 14 * 60, 60))
    }

    @Test fun `a free gap keeps the requested time`() {
        val busy = listOf(at(9), at(16))
        assertEquals(12 * 60, NoteBlocks.firstFreeStart(busy, 12 * 60, 60))
    }

    @Test fun `lands after the task it would overlap`() {
        // 12:00-15:00 busy, asked for 14:30 -> 15:00
        val busy = listOf(at(12, mins = 180))
        assertEquals(15 * 60, NoteBlocks.firstFreeStart(busy, 14 * 60 + 30, 60))
    }

    @Test fun `skips past a run of back to back tasks`() {
        val busy = listOf(at(9), at(10), at(11))
        assertEquals(12 * 60, NoteBlocks.firstFreeStart(busy, 9 * 60, 60))
    }

    @Test fun `a task does not collide with itself when edited`() {
        val self = at(13, id = "self")
        assertEquals(13 * 60, NoteBlocks.firstFreeStart(listOf(self), 13 * 60, 60, ignoreId = "self"))
    }

    @Test fun `never runs past midnight`() {
        val busy = listOf(at(23, mins = 60))
        val start = NoteBlocks.firstFreeStart(busy, 23 * 60, 60)
        assertEquals(NoteBlock.DAY_MINUTES - 60, start)
    }

    @Test fun `importance survives a round trip`() {
        val tasks = listOf(
            NoteBlock.Task(text = "big", importance = TaskImportance.CRITICAL),
            NoteBlock.Task(text = "tall", order = 1, importance = TaskImportance.MEDIUM)
        )
        assertEquals(tasks, NoteBlocks.decode(NoteBlocks.encode(tasks), ""))
    }

    @Test fun `tasks written before importance read as normal`() {
        val json = """{"v":1,"blocks":[{"id":"a","t":"task","text":"old","start":540}]}"""
        val task = NoteBlocks.decode(json, "").single() as NoteBlock.Task
        assertEquals(TaskImportance.NORMAL, task.importance)
    }

    @Test fun `indent survives a round trip`() {
        val items = listOf(
            NoteBlock.Task(text = "top", order = 0),
            NoteBlock.Task(text = "sub", order = 1, indent = 1)
        )
        assertEquals(items, NoteBlocks.decode(NoteBlocks.encode(items), ""))
    }

    @Test fun `indent is clamped to one level`() {
        val json = """{"v":1,"blocks":[{"id":"a","t":"task","text":"x","indent":9}]}"""
        val task = NoteBlocks.decode(json, "").single() as NoteBlock.Task
        assertEquals(NoteBlock.MAX_INDENT, task.indent)
    }

    // ── split ────────────────────────────────────────────────────────────────

    private fun tasks(vararg done: Boolean) =
        done.mapIndexed { i, d -> NoteBlock.Task(id = "t$i", order = i, done = d) }

    @Test
    fun `split keeps every task and puts done last by default`() {
        val (before, after) = NoteBlocks.split(tasks(false, true, false), CompletedPlacement.BOTTOM)
        assertEquals(listOf("t0", "t2"), before.map { it.id })
        assertEquals(listOf("t1"), after.map { it.id })
    }

    @Test
    fun `split TOP puts done first`() {
        val (before, after) = NoteBlocks.split(tasks(false, true, false), CompletedPlacement.TOP)
        assertEquals(listOf("t1"), before.map { it.id })
        assertEquals(listOf("t0", "t2"), after.map { it.id })
    }

    @Test
    fun `split IN_PLACE leaves the list alone`() {
        val all = tasks(false, true, false)
        val (before, after) = NoteBlocks.split(all, CompletedPlacement.IN_PLACE)
        assertEquals(all, before)
        assertTrue(after.isEmpty())
    }

    @Test
    fun `split never reorders within a group`() {
        val (before, _) = NoteBlocks.split(tasks(false, false, true), CompletedPlacement.BOTTOM)
        assertEquals(listOf(0, 1), before.map { it.order })
    }

    // ── previewTasks ─────────────────────────────────────────────────────────

    @Test
    fun `a task board previews in its own order, finished last`() {
        val tasks = listOf(
            NoteBlock.Task(id = "n", order = 0),
            NoteBlock.Task(id = "done", order = 1, importance = TaskImportance.CRITICAL, done = true),
            NoteBlock.Task(id = "c", order = 2, importance = TaskImportance.CRITICAL),
            NoteBlock.Task(id = "m", order = 3, importance = TaskImportance.MEDIUM)
        )
        val ids = NoteBlocks.previewTasks(tasks, TaskLayout.PANELS, CompletedPlacement.BOTTOM, 0).map { it.id }
        assertEquals(listOf("n", "c", "m", "done"), ids)
    }

    // ── Task board: description, size, order ───────────────────────────────

    @Test
    fun `description and size survive a round trip`() {
        val task = NoteBlock.Task(id = "t", text = "Call", description = "<p><b>Bank</b> at 9</p>", size = TaskTileSize.WIDE)
        val back = NoteBlocks.decode(NoteBlocks.encode(listOf(task)), "").single() as NoteBlock.Task
        assertEquals(task, back)
    }

    @Test
    fun `tasks saved before sizes keep the size their importance gave them`() {
        val json = NoteBlocks.encode(listOf(NoteBlock.Task(id = "t", importance = TaskImportance.MEDIUM)))
        val back = NoteBlocks.decode(json, "").single() as NoteBlock.Task
        assertEquals(null, back.size)
        assertEquals("", back.description)
        assertEquals(TaskTileSize.TALL, TaskTileSize.of(back))
        assertEquals(TaskTileSize.FULL, TaskTileSize.of(back.copy(importance = TaskImportance.CRITICAL)))
        assertEquals(TaskTileSize.SMALL, TaskTileSize.of(back.copy(importance = TaskImportance.CRITICAL, size = TaskTileSize.SMALL)))
    }

    @Test
    fun `moving a task puts it where the target was and renumbers the order`() {
        val tasks = listOf("a", "b", "c", "d").mapIndexed { i, id -> NoteBlock.Task(id = id, order = i) }
        val moved = NoteBlocks.moveTask(tasks, "d", "b")
        assertEquals(listOf("a", "d", "b", "c"), moved.sortedBy { it.order }.map { it.id })
        assertEquals(listOf(0, 1, 2, 3), moved.map { it.order })
        assertEquals(listOf("b", "c", "d", "a"), NoteBlocks.moveTask(tasks, "a", "d").sortedBy { it.order }.map { it.id })
        assertSame(tasks, NoteBlocks.moveTask(tasks, "a", "a"))
    }

    @Test
    fun `the plain mirror carries a task's description`() {
        val plain = NoteBlocks.toPlainText(listOf(NoteBlock.Task(text = "Call", description = "<p>the <b>bank</b></p>")))
        assertEquals("○ Call — the bank", plain)
    }

    @Test
    fun `a list previews in its own order, finished where the setting puts them`() {
        val tasks = listOf(
            NoteBlock.Task(id = "a", order = 0, done = true),
            NoteBlock.Task(id = "b", order = 1),
            NoteBlock.Task(id = "c", order = 2)
        )
        assertEquals(listOf("b", "c", "a"),
            NoteBlocks.previewTasks(tasks, TaskLayout.CHECKLIST, CompletedPlacement.BOTTOM, 0).map { it.id })
        assertEquals(listOf("a", "b", "c"),
            NoteBlocks.previewTasks(tasks, TaskLayout.CHECKLIST, CompletedPlacement.IN_PLACE, 0).map { it.id })
    }

    @Test fun `copied text is the title, an empty line, then the body`() {
        assertEquals("Trip\n\nPack\nfun main() {}", NoteBlocks.copyText(" Trip ", "Pack\nfun main() {}\n"))
    }

    @Test fun `copied text leaves out a missing title or body`() {
        assertEquals("Pack", NoteBlocks.copyText("", "Pack"))
        assertEquals("Trip", NoteBlocks.copyText("Trip", "  "))
    }

    @Test fun `copied text keeps the text of inserts`() {
        val blocks = listOf(
            NoteBlock.Text(id = "a", html = "Before"),
            NoteBlock.Code(id = "b", code = "val x = 1"),
            NoteBlock.Text(id = "c", html = "After")
        )
        assertEquals("T\n\nBefore\nval x = 1\nAfter", NoteBlocks.copyText("T", NoteBlocks.toPlainText(blocks)))
    }
}
