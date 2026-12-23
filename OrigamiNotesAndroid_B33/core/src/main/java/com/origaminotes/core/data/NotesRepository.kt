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
import com.origaminotes.core.logic.oaf.Oaf
import com.origaminotes.core.logic.oaf.OafFiles
import com.origaminotes.core.logic.oaf.OafReader
import com.origaminotes.core.logic.oaf.OafResult
import com.origaminotes.core.logic.oaf.OafWriter
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.PinSize
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.OutputStream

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

    /** Every note and folder, with the media they use, as one `.oaf` archive. */
    suspend fun exportAll(out: OutputStream, files: OafFiles, appVersion: String): OafResult =
        OafWriter.writeAll(folderDao.getAll(), noteDao.getAll(), appVersion, files, out)

    /** One note as `.note.oaf` or `.board.oaf`; `null` when it is gone. */
    suspend fun exportNote(id: Long, out: OutputStream, files: OafFiles, appVersion: String): OafResult? {
        val notes = noteDao.getAll()
        val note = notes.firstOrNull { it.id == id } ?: return null
        return OafWriter.writeNote(note, notes.associate { it.id to it.uid }, appVersion, files, out)
    }

    /**
     * Brings in an `.oaf` archive — a backup or a single note. What is already here under the same
     * stable id is brought up to date; everything else is added, and nothing is removed.
     */
    suspend fun importArchive(file: File, files: OafFiles): OafResult = OafReader.open(file) { archive ->
        // Media first: once the notes are written, everything they point at is in place.
        val here = mediaHere(archive.noteUids, files)
        val stored = archive.media.associate { m ->
            m.path to (here[m.sha256]?.takeUnless { m.isPreview }
                ?: archive.openMedia(m.path).use { if (m.isPreview) files.savePreview(it) else files.saveMedia(m.name, m.type, it) })
        }
        val plan = db.withTransaction {
            archive.plan(folderDao.getAll(), noteDao.getAll(), nextId("folders"), nextId("notes"), stored).also { plan ->
                storeFolders(plan.folders)
                plan.notes.forEach { noteDao.insert(it) }
            }
        }
        onDataChanged()
        OafResult(plan.notes.size, plan.folders.size, archive.missingMedia, archive.newerVersion)
    }

    /**
     * The media the notes being replaced already use, by hash: restoring a backup on the phone it
     * was made on must not store every video a second time.
     */
    private suspend fun mediaHere(uids: Set<String>, files: OafFiles): Map<String, String> = buildMap {
        noteDao.getAll().filter { it.uid in uids }.flatMap { NoteBlocks.mediaOf(it) }.distinct().forEach { uri ->
            runCatching { files.openMedia(uri)?.use { put(Oaf.sha256(it), uri) } }
        }
    }

    /** The next unused row id. Past every id ever given, so no old link meets a new note. */
    private fun nextId(table: String): Long =
        db.openHelper.writableDatabase.query("SELECT seq FROM sqlite_sequence WHERE name = ?", arrayOf(table))
            .use { if (it.moveToFirst()) it.getLong(0) else 0L } + 1

    /**
     * Parents before children, or the foreign key refuses the child. A folder already here is
     * updated in place: replacing its row would delete its sub-folders and empty it of notes.
     */
    private suspend fun storeFolders(folders: List<Folder>) = FolderTree.parentsFirst(folders).forEach { folder ->
        val old = folderDao.getById(folder.id)
        if (old == null) folderDao.insert(folder) else folderDao.update(folder.copy(uid = old.uid))
    }

    /** Whether any stored note points at the file at [uri]. */
    suspend fun isMediaUsed(uri: String): Boolean = noteDao.getAll().any { uri in NoteBlocks.mediaOf(it) }

    /** Waits until a stored note points at the file at [uri] — for as long as that takes. */
    suspend fun awaitMediaStored(uri: String) {
        observeNotes().first { notes -> notes.any { uri in NoteBlocks.mediaOf(it) } }
    }

    /** Restores a JSON backup from before B38 over what is there: rows with the same id are replaced. */
    suspend fun importJson(json: String): OafResult {
        val backup = BackupCodec.decode(json)
        db.withTransaction {
            storeFolders(backup.folders)
            // A backup made before B33 holds entity-encoded HTML; store it as UTF-8 like the rest.
            backup.notes.forEach { note ->
                val kept = noteDao.getById(note.id)?.let { note.copy(uid = it.uid) } ?: note
                noteDao.insert(StoredHtmlRepair.repairBlocks(kept.blocks)?.let { kept.copy(blocks = it) } ?: kept)
            }
        }
        onDataChanged()
        return OafResult(backup.notes.size, backup.folders.size)
    }
}
