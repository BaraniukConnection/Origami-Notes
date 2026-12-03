package com.origaminotes.core.data

import androidx.room.withTransaction
import com.origaminotes.core.data.db.AppDatabase
import com.origaminotes.core.data.db.FolderDao
import com.origaminotes.core.data.db.NoteDao
import com.origaminotes.core.logic.BackupCodec
import com.origaminotes.core.logic.FolderTree
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.logic.NoteInserts
import com.origaminotes.core.logic.StoredHtmlRepair
import com.origaminotes.core.logic.TreeArrange
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.PinSize
import kotlinx.coroutines.flow.Flow

/**
 * Every read and write of notes and folders. Screens and widgets go through here and nowhere else,
 * so a rule about a write — what stamps `modifiedAt`, what a move does to the order — is written
 * once.
 */
class NotesRepository(
    private val db: AppDatabase,
    private val noteDao: NoteDao,
    private val folderDao: FolderDao,
    /**
     * Invoked once after any write. Home screen widgets cannot observe a Flow — they are only
     * redrawn when told to — so the hook lives here, where every write path passes.
     */
    private val onDataChanged: suspend () -> Unit = {}
) {

    // ── Notes: reading ───────────────────────────────────────────────────────

    fun observeNotes(): Flow<List<Note>> = noteDao.observeAll()

    /** Notes of one folder; `null` is Home — the notes that belong to no folder. */
    fun observeNotesIn(folderId: Long?): Flow<List<Note>> =
        if (folderId != null) noteDao.observeInFolder(folderId) else noteDao.observeUncategorized()

    suspend fun getNotes(): List<Note> = noteDao.getAll()
    suspend fun getNote(id: Long): Note? = noteDao.getById(id)

    // ── Notes: writing ───────────────────────────────────────────────────────

    /** Returns the stored note, id included. */
    suspend fun insertNote(note: Note): Note =
        note.copy(id = noteDao.insert(note)).also { onDataChanged() }

    /** An edit: stamps [Note.modifiedAt]. Returns the note as stored. */
    suspend fun saveNote(note: Note): Note {
        val stored = note.copy(modifiedAt = System.currentTimeMillis())
        noteDao.update(stored)
        onDataChanged()
        return stored
    }

    suspend fun deleteNote(note: Note) {
        noteDao.delete(note)
        onDataChanged()
    }

    suspend fun renameNote(id: Long, title: String) {
        noteDao.rename(id, title, System.currentTimeMillis())
        onDataChanged()
    }

    /** A newly pinned note goes in front of the pinned ones, where it is seen. */
    suspend fun togglePin(id: Long) {
        db.withTransaction {
            val note = noteDao.getById(id) ?: return@withTransaction
            val pinOrder = if (note.isPinned) note.pinOrder else (noteDao.firstPinOrder() ?: 1L) - 1L
            noteDao.setPinned(id, !note.isPinned, pinOrder, System.currentTimeMillis())
        }
        onDataChanged()
    }

    /**
     * Stamps [Note.lastOpenedAt] for the "Last Open" sort mode. Deliberately does not touch
     * modifiedAt — merely opening a note must not make it look edited.
     */
    suspend fun markNoteOpened(id: Long, openedAt: Long) {
        // No onDataChanged: no widget shows when a note was last opened.
        noteDao.setLastOpened(id, openedAt)
    }

    /** Moves a note to [folderId] (`null` = Home). It lands first in its new folder. */
    suspend fun moveNote(id: Long, folderId: Long?) {
        noteDao.setFolder(id, folderId, System.currentTimeMillis())
        onDataChanged()
    }

    /** Resizes a pinned note. Layout, not editing — so modifiedAt stays as it was. */
    suspend fun setPinSize(id: Long, size: PinSize) {
        val note = noteDao.getById(id) ?: return
        if (noteDao.setPinLayout(id, size.name, note.pinOrder) > 0) onDataChanged()
    }

    /** Commits an Arrange session: [order] is the pinned ids front to back, [sizes] what changed. */
    suspend fun savePinnedArrangement(order: List<Long>, sizes: Map<Long, PinSize>) {
        var changed = 0
        db.withTransaction {
            order.forEachIndexed { index, id ->
                val note = noteDao.getById(id) ?: return@forEachIndexed
                changed += noteDao.setPinLayout(id, sizes[id]?.name ?: note.pinSize, index.toLong())
            }
        }
        if (changed > 0) onDataChanged()
    }

    /**
     * Rewrites the plain-text mirrors named in [contents] (note id → text). A repair, not an edit:
     * modifiedAt is left alone.
     */
    suspend fun rewriteContents(contents: Map<Long, String>) {
        if (contents.isEmpty()) return
        db.withTransaction { contents.forEach { (id, content) -> noteDao.setContent(id, content) } }
        onDataChanged()
    }

    /** Rewrites the stored blocks named in [blocks] (note id → JSON). A repair: modifiedAt is left alone. */
    suspend fun rewriteBlocks(blocks: Map<Long, String>) {
        if (blocks.isEmpty()) return
        db.withTransaction { blocks.forEach { (id, json) -> noteDao.setBlocks(id, json) } }
        onDataChanged()
    }

    /**
     * Puts [block] in place of the block with its id in note [noteId], leaving the rest of the
     * note as stored — for content that arrives after the editor may have closed (a link card's
     * preview). Not a user edit: "Last Changed" stays.
     */
    suspend fun patchBlock(noteId: Long, block: NoteBlock) {
        val note = noteDao.getById(noteId) ?: return
        val blocks = NoteBlocks.decode(note.blocks, note.content)
        if (blocks.none { it.id == block.id }) return
        rewriteBlocks(mapOf(noteId to NoteBlocks.encode(NoteInserts.update(blocks, block))))
    }

    /** Flips one task's done flag — what a widget checkbox does, with no editor open. */
    suspend fun toggleTask(noteId: Long, taskId: String) {
        val note = noteDao.getById(noteId) ?: return
        val blocks = NoteBlocks.decode(note.blocks, note.content)
        // Nothing to write if the note changed underneath us and the task is gone.
        if (blocks.none { it is NoteBlock.Task && it.id == taskId }) return

        val updated = blocks.map { block ->
            if (block is NoteBlock.Task && block.id == taskId) block.copy(done = !block.done) else block
        }
        saveNote(note.copy(blocks = NoteBlocks.encode(updated), content = NoteBlocks.toPlainText(updated)))
    }

    // ── Folders ──────────────────────────────────────────────────────────────

    fun observeFolders(): Flow<List<Folder>> = folderDao.observeAll()
    suspend fun getFolders(): List<Folder> = folderDao.getAll()
    suspend fun getFolder(id: Long): Folder? = folderDao.getById(id)

    suspend fun createFolder(name: String, parentId: Long?) {
        if (name.isBlank()) return
        folderDao.insert(Folder(name = name.trim(), parentId = parentId))
    }

    suspend fun renameFolder(id: Long, name: String) {
        folderDao.rename(id, name)
        onDataChanged()
    }

    /**
     * Puts one row of the Branches tree in a new place — next to another row or inside a folder —
     * in one transaction, rewriting only the rows whose folder or order changed ([TreeArrange]).
     * Arranging is layout, not editing: modifiedAt is left alone.
     */
    suspend fun arrangeTree(key: TreeArrange.Key, spot: TreeArrange.Spot) {
        var changed = false
        db.withTransaction {
            val change = TreeArrange.arrange(key, spot, folderDao.getAll(), noteDao.getAll())
            change.folders.forEach { folderDao.update(it) }
            change.notes.forEach { (id, place) -> noteDao.setPlace(id, place.first, place.second) }
            changed = !change.isEmpty
        }
        if (changed) onDataChanged()
    }

    /** Sub-folders go with it; its notes fall back to Home (the foreign keys say so). */
    suspend fun deleteFolder(folder: Folder) {
        folderDao.delete(folder)
        onDataChanged()
    }

    // ── Backup ───────────────────────────────────────────────────────────────

    suspend fun exportBackup(): String = BackupCodec.encode(folderDao.getAll(), noteDao.getAll())

    /** Restores a backup over what is there: rows with the same id are replaced. */
    suspend fun importBackup(json: String) {
        val backup = BackupCodec.decode(json)
        db.withTransaction {
            // Parents before children, or the foreign key refuses the child.
            FolderTree.parentsFirst(backup.folders).forEach { folderDao.insert(it) }
            // A backup made before B33 holds entity-encoded HTML; store it as UTF-8 like the rest.
            backup.notes.forEach { note ->
                noteDao.insert(StoredHtmlRepair.repairBlocks(note.blocks)?.let { note.copy(blocks = it) } ?: note)
            }
        }
        onDataChanged()
    }
}
