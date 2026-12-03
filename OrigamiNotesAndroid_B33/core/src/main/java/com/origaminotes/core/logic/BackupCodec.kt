package com.origaminotes.core.logic

import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteType
import com.origaminotes.core.model.PinSize
import org.json.JSONArray
import org.json.JSONObject

/** What a backup file holds. */
data class Backup(val folders: List<Folder>, val notes: List<Note>)

/**
 * The JSON a backup file is written in. Reading stays tolerant of every older backup: a field a
 * past version did not write falls back to what that version meant by leaving it out.
 */
object BackupCodec {

    private const val VERSION = 1

    fun encode(folders: List<Folder>, notes: List<Note>): String {
        val root = JSONObject()
        root.put("version", VERSION)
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

    /** Throws on text that is not a backup at all; a backup missing fields is read as far as it goes. */
    fun decode(json: String): Backup {
        val root = JSONObject(json)
        val now = System.currentTimeMillis()

        val folders = root.optJSONArray("folders").objects().map { o ->
            Folder(
                id        = o.getLong("id"),
                name      = o.getString("name"),
                parentId  = o.optLong("parentId", -1L).takeIf { it != -1L },
                sortOrder = o.optInt("sortOrder", 0)
            )
        }
        val notes = root.optJSONArray("notes").objects().map { o ->
            Note(
                id          = o.getLong("id"),
                title       = o.optString("title", ""),
                content     = o.optString("content", ""),
                folderId    = o.optLong("folderId", -1L).takeIf { it != -1L },
                isPinned    = o.optBoolean("isPinned", false),
                isFullWidth = o.optBoolean("isFullWidth", false),
                // Backups from before sizes existed carry only isFullWidth: that was Wide.
                pinSize     = o.optString("pinSize").takeIf { it.isNotBlank() }
                    ?: if (o.optBoolean("isFullWidth", false)) PinSize.WIDE.name else PinSize.DEFAULT.name,
                pinOrder    = o.optLong("pinOrder", 0L),
                createdAt   = o.optLong("createdAt", now),
                modifiedAt  = o.optLong("modifiedAt", now),
                sortOrder   = o.optLong("sortOrder", now),
                // Backups written before v5 have no lastOpenedAt; fall back to modifiedAt,
                // matching how MIGRATION_4_5 seeds the column.
                lastOpenedAt = o.optLong("lastOpenedAt", o.optLong("modifiedAt", now)),
                // Backups written before these were exported have neither; such a note is a
                // plain text note, which is what the defaults already say.
                type   = o.optString("type", NoteType.DEFAULT.name),
                blocks = o.optString("blocks").takeIf { it.isNotBlank() }
            )
        }
        return Backup(folders, notes)
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }
}
