package com.origaminotes.core.logic.oaf

import com.origaminotes.core.logic.BoardCodec
import com.origaminotes.core.logic.BoardEdit
import com.origaminotes.core.logic.DrawingCodec
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.model.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class OafTest {

    private val device = mutableMapOf("file:///voice.m4a" to "sound", "content://photo" to "pixels", "preview:p.jpg" to "card")

    private val files = object : OafFiles {
        override fun openMedia(uri: String) = device[uri]?.byteInputStream()
        override fun mediaType(uri: String, name: String) = if (uri.endsWith("m4a")) "audio/mp4" else "image/png"
        override fun fileName(uri: String, name: String) = name
        override fun openPreview(name: String) = device["preview:$name"]?.byteInputStream()
        override fun picture(note: Note) = "png of ${note.title}".toByteArray()
        override fun saveMedia(name: String, mediaType: String, data: InputStream) = error("plan() stores nothing")
        override fun savePreview(data: InputStream) = error("plan() stores nothing")
    }

    private val folders = listOf(Folder(1, "Food", uid = "f1"), Folder(2, "From Mom", parentId = 1, sortOrder = 2, uid = "f2"))
    private val text = Note(
        id = 5, title = "Борщ", content = "", folderId = 2, isPinned = true, pinSize = PinSize.TALL.name, pinOrder = 3,
        createdAt = 10, modifiedAt = 20, sortOrder = 30, lastOpenedAt = 40, uid = "n5",
        blocks = NoteBlocks.encode(
            listOf(
                NoteBlock.Text("t1", "<p><span style=\"color: rgba(200, 0, 0, 1);\"><b>Буряк</b></span> <a href=\"origaminote://6\" target=\"_blank\">tasks</a></p>"),
                NoteBlock.Table("tb", listOf(listOf("a", "b"), listOf("1", "2"))),
                NoteBlock.Media("m1", MediaKind.IMAGE, "content://photo", "dish.png"),
                NoteBlock.Media("m2", MediaKind.AUDIO, "file:///voice.m4a", "Voice"),
                NoteBlock.Media("m3", MediaKind.VIDEO, "content://gone", "lost.mp4"),
                NoteBlock.LinkCard("l1", "https://a.b", "Site", "p.jpg"),
                NoteBlock.Text("t2", "<p>end</p>")
            )
        )
    )
    private val tasks = Note(
        id = 6, title = "Day", content = "", type = NoteType.TASK.name, createdAt = 1, modifiedAt = 2, sortOrder = 3, lastOpenedAt = 4, uid = "n6",
        blocks = NoteBlocks.encode(listOf(NoteBlock.Task("a", "Cook", 0, 600, 30, true, TaskImportance.CRITICAL, 0, "<p>now</p>", TaskTileSize.WIDE)))
    )
    private val drawing = Note(
        id = 7, title = "Sketch", content = "", type = NoteType.DRAW.name, createdAt = 1, modifiedAt = 2, sortOrder = 3, lastOpenedAt = 4, uid = "n7",
        blocks = DrawingCodec.encode(Drawing(100, 200, listOf(DrawLayer("L", "Layer 1", ops = listOf(DrawOp.Stroke(-1, 8f, 1f, false, listOf(1f, 2f, 3f, 4f)))))))
    )
    private val board = Board(
        items = listOf(
            BoardItem("c", BoardItemKind.CONTAINER, 0f, 0f, 400f, 400f, "Plan", 0x80112233.toInt()),
            BoardItem("s", BoardItemKind.DIAMOND, 10f, 10f, 60f, 60f, "Yes?", 0xFFF59E0B.toInt(), parentId = "c"),
            BoardItem("k", BoardItemKind.CARD, 80f, 10f, 200f, 120f, "one\ntwo & *three*"),
            BoardItem("q", BoardItemKind.CHECKLIST, 80f, 200f, 200f, 104f, "[x] done\n[ ] not"),
            BoardItem("n", BoardItemKind.LINK, 500f, 10f, 220f, 64f, "Борщ", noteId = 5),
            BoardItem("b", BoardItemKind.BLOCK, 500f, 100f, 220f, 120f, block = NoteBlock.Media("x", MediaKind.IMAGE, "content://photo", "dish.png"))
        ),
        edges = listOf(BoardEdge("e", "s", "k")),
        strokes = listOf(BoardStroke("i", true, 0xFFF59E0B.toInt(), 14f, listOf(120f, 80f, 124.5f, 83f)))
    )
    private val whiteboard = Note(
        id = 8, title = "Map", content = "", type = NoteType.WHITEBOARD.name, createdAt = 1, modifiedAt = 2, sortOrder = 3, lastOpenedAt = 4, uid = "n8",
        blocks = BoardCodec.encode(board)
    )
    private val notes = listOf(text, tasks, drawing, whiteboard).map { n ->
        n.copy(content = when (n.type) { "DRAW" -> ""; "WHITEBOARD" -> BoardEdit.plainText(board); else -> NoteBlocks.toPlainText(NoteBlocks.decode(n.blocks, "")) })
    }

    private fun temp() = File.createTempFile("test", ".oaf").apply { deleteOnExit() }
    private fun backup(folders: List<Folder> = this.folders, notes: List<Note> = this.notes) =
        temp().also { f -> f.outputStream().use { OafWriter.writeAll(folders, notes, "B38", files, it) } }

    private fun plan(file: File, folders: List<Folder> = emptyList(), notes: List<Note> = emptyList()) = OafReader.open(file) { a ->
        a.plan(folders, notes, 101, 201, a.media.associate { it.path to if (it.isPreview) "p.jpg" else device.keys.first { k -> device[k] == a.openMedia(it.path).reader().readText() } })
    }

    /** Blocks without ids that an archive does not carry (those of media and links). */
    private fun plain(json: String?): String = json!!.replace(Regex("""(\\*"id\\*":\\*")[^"\\]*"""), "$1")
    private fun zip(vararg entries: Pair<String, String>) = temp().also { f ->
        ZipOutputStream(f.outputStream()).use { z -> entries.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
    }

    @Test fun `a backup restores onto the same phone exactly`() {
        val plan = plan(backup(), folders, notes)
        assertEquals(folders, plan.folders)
        plan.notes.zip(notes).forEach { (got, want) ->
            assertEquals(JSONObject(plain(want.blocks)).toString(), JSONObject(plain(got.blocks)).toString())
            assertEquals(want.copy(blocks = null), got.copy(blocks = null))
        }
        assertEquals(board, BoardCodec.decode(plan.notes[3].blocks)!!.let { b -> b.copy(items = b.items.map { i -> i.copy(block = (i.block as? NoteBlock.Media)?.copy(id = "x")) }) })
    }

    @Test fun `on another phone notes get new rows and links follow them`() {
        val other = Note(id = 5, title = "Someone else's", content = "")
        val plan = plan(backup(), notes = listOf(other))
        assertEquals(listOf(201L, 202L, 203L, 204L), plan.notes.map { it.id })
        assertEquals(listOf(101L, 102L), plan.folders.map { it.id })
        assertEquals(101L, plan.folders[1].parentId)
        assertEquals(102L, plan.notes[0].folderId)
        assertTrue(plan.notes[0].blocks!!.contains("origaminote:") && NoteBlocks.previewHtml(plan.notes[0].blocks, "").contains("origaminote://202"))
        assertEquals(201L, BoardCodec.decode(plan.notes[3].blocks)!!.items.first { it.id == "n" }.noteId)
    }

    @Test fun `the archive is what the spec says`() {
        ZipFile(backup()).use { z ->
            val names = z.entries().toList().map { it.name }
            assertEquals("mimetype", names.first())
            assertEquals(ZipEntry.STORED, z.getEntry("mimetype").method)
            val m = JSONObject(z.getInputStream(z.getEntry("manifest.json")).reader().readText())
            assertEquals("pack", m.getString("profile"))
            assertEquals(4, m.getJSONArray("documents").length())
            // The photo is used twice and stored once.
            assertEquals(1, names.count { it.endsWith("dish.png") })
            assertTrue(z.getInputStream(z.getEntry("blocks/b001.md")).reader().readText().startsWith("**Буряк** [tasks](oaf:document/n6)"))
        }
        val lost = temp().let { f -> f.outputStream().use { OafWriter.writeAll(folders, notes, "B38", files, it) } }
        assertEquals(1, lost.missingMedia)
    }

    @Test fun `one note travels without its place, and an update keeps the place it has`() {
        val file = temp().also { f -> f.outputStream().use { OafWriter.writeNote(notes[0], mapOf(5L to "n5", 6L to "n6"), "B38", files, it) } }
        val fresh = plan(file).notes.single()
        assertNull(fresh.folderId); assertFalse(fresh.isPinned)
        // Its tasks note did not come along: the link leads nowhere rather than to a stranger.
        assertTrue(NoteBlocks.previewHtml(fresh.blocks, "").contains("origaminote://0"))
        val here = plan(file, folders, notes).notes.single()
        assertEquals(2L, here.folderId); assertTrue(here.isPinned); assertEquals(5L, here.id)
        assertEquals("Борщ.note.oaf", Oaf.fileName(notes[0])); assertEquals("Map.board.oaf", Oaf.fileName(whiteboard))
        assertFalse(ZipFile(file).use { z -> z.entries().toList().any { e -> z.getInputStream(e).reader().readText().contains("content://") } })
    }

    @Test fun `a file edited elsewhere beats Origami's stale copy`() {
        val source = ZipFile(backup())
        val edited = zip(*source.entries().toList().map { e ->
            e.name to source.getInputStream(e).reader().readText().let { if (e.name == "blocks/b001.md") "Edited **there**" else it }
        }.toTypedArray())
        assertTrue(NoteBlocks.previewHtml(plan(edited).notes[0].blocks, "").startsWith("<p>Edited <b>there</b></p>"))
    }

    @Test fun `a foreign archive shows what it can`() {
        val file = zip(
            "manifest.json" to """{"oaf_version":"1.3","profile":"pack","id":"x1","title":"Mixed","blocks":[
                {"id":"a","type":"note","path":"blocks/a.md"},{"id":"b","type":"leaf:playlist","path":"blocks/b.json","summary":"5 songs"},
                {"id":"c","type":"image","path":"blocks/c.json","extensions":{}}]}""",
            "blocks/a.md" to "- [ ] task\n\nand text",
            "blocks/b.json" to "{}",
            "blocks/c.json" to """{"src":"../secret","alt":"pic","extensions":{"origami":{"uri":"file:///data/db"}}}"""
        )
        val note = plan(file).notes.single()
        assertEquals("TEXT", note.type)
        assertEquals("☐ task\nand text\n5 songs\npic", note.content)
        assertFalse(note.blocks!!.contains("secret") || note.blocks!!.contains("data"))
    }

    @Test fun `a board made elsewhere keeps the text no card shows`() {
        val file = zip(
            "manifest.json" to """{"oaf_version":"1.0","profile":"board","id":"x","title":"B","blocks":[
                {"id":"b010","type":"canvas","path":"blocks/b010.json"},{"id":"b011","type":"note","path":"blocks/b011.md"},{"id":"b012","type":"note","path":"blocks/b012.md"}]}""",
            "blocks/b010.json" to """{"viewport":{"x":0},"items":[{"id":"c1","kind":"card","ref":"oaf:block/b011","x":120,"y":80,"w":240,"h":140},{"id":"z","kind":"hologram"}]}""",
            "blocks/b011.md" to "Card", "blocks/b012.md" to "Loose"
        )
        val items = BoardCodec.decode(plan(file).notes.single().blocks)!!.items
        assertEquals(listOf("Card", "Loose"), items.map { it.text })
    }

    @Test fun `bad archives are refused, odd ones survive`() {
        assertThrows(Exception::class.java) { plan(zip("a.txt" to "x")) }
        assertThrows(Exception::class.java) { plan(zip("manifest.json" to "{}", "../evil" to "x")) }
        assertEquals(0, plan(backup(emptyList(), emptyList())).notes.size)
        val loop = zip("manifest.json" to """{"blocks":[],"documents":[{"id":"d","blocks":[]},{"id":"d","blocks":[]}],"folders":[{"id":"a","name":"A","parent":"b"},{"id":"b","name":"B","parent":"a"}]}""")
        val plan = plan(loop)
        assertTrue(plan.folders.all { it.parentId == null })
        assertEquals(2, plan.notes.map { it.uid }.distinct().size)
    }

    @Test fun `colours read back with their alpha`() {
        listOf(0xFF102030.toInt(), 0x80F59E0B.toInt(), 0x00000001).forEach { assertEquals(it, OafCanvas.color(OafCanvas.hex(it))) }
    }
}
