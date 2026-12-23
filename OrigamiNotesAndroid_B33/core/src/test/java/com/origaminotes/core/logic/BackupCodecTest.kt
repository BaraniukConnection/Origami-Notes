package com.origaminotes.core.logic

import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteType
import com.origaminotes.core.model.PinSize
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The file format is a contract with every backup already on someone's phone. */
class BackupCodecTest {

    @Test fun `a backup reads back exactly as written`() {
        val folders = listOf(Folder(1, "Food"), Folder(2, "Meat", parentId = 1, sortOrder = 3))
        val notes = listOf(
            Note(
                id = 7, title = "Борщ", content = "буряк", blocks = """{"v":1,"blocks":[]}""",
                type = NoteType.LIST.name, folderId = 2, isPinned = true, pinSize = PinSize.TALL.name,
                pinOrder = 4, createdAt = 10, modifiedAt = 20, sortOrder = 30, lastOpenedAt = 40
            ),
            Note(id = 8, title = "", content = "", createdAt = 1, modifiedAt = 2, sortOrder = 3, lastOpenedAt = 4)
        )
        val backup = BackupCodec.decode(encode(folders, notes))
        // Those files knew no stable id; the import keeps the one a note here already has.
        assertEquals(folders.map { it.copy(uid = "") }, backup.folders.map { it.copy(uid = "") })
        assertEquals(notes.map { it.copy(uid = "") }, backup.notes.map { it.copy(uid = "") })
    }

    @Test fun `an old backup falls back to what its version meant`() {
        val old = """
            {"version":1,
             "folders":[{"id":1,"name":"A","parentId":null}],
             "notes":[{"id":5,"title":"t","content":"c","folderId":null,"isFullWidth":true,"modifiedAt":123}]}
        """.trimIndent()
        val backup = BackupCodec.decode(old)

        assertNull(backup.folders.single().parentId)
        assertEquals(0, backup.folders.single().sortOrder)

        val note = backup.notes.single()
        assertNull(note.folderId)
        assertNull(note.blocks)
        assertEquals(NoteType.TEXT.name, note.type)
        // Before sizes existed, full width was the only other size — today's Wide.
        assertEquals(PinSize.WIDE.name, note.pinSize)
        assertEquals(123L, note.lastOpenedAt)
    }

    @Test fun `a file with neither list is an empty backup`() {
        val backup = BackupCodec.decode("{}")
        assertEquals(emptyList<Folder>(), backup.folders)
        assertEquals(emptyList<Note>(), backup.notes)
    }

    /** What the app wrote until B38. */
    private fun encode(folders: List<Folder>, notes: List<Note>): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("folders", JSONArray().apply {
            folders.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id); put("name", f.name)
                    put("parentId", f.parentId ?: JSONObject.NULL)
                    put("sortOrder", f.sortOrder)
                })
            }
        })
        root.put("notes", JSONArray().apply {
            notes.forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id); put("title", n.title); put("content", n.content)
                    put("folderId", n.folderId ?: JSONObject.NULL)
                    put("isPinned", n.isPinned); put("isFullWidth", n.isFullWidth)
                    put("pinSize", n.pinSize); put("pinOrder", n.pinOrder)
                    put("createdAt", n.createdAt); put("modifiedAt", n.modifiedAt)
                    put("sortOrder", n.sortOrder); put("lastOpenedAt", n.lastOpenedAt)
                    // Without these two a restored task list comes back as a text note holding its
                    // own plain rendering, and all formatting is gone.
                    put("type", n.type); put("blocks", n.blocks ?: JSONObject.NULL)
                })
            }
        })
        return root.toString(2)
    }
}
