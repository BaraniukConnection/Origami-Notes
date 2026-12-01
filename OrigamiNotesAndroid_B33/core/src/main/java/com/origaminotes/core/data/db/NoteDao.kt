package com.origaminotes.core.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.origaminotes.core.model.Note
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE folderId IS NULL ORDER BY isPinned DESC, sortOrder DESC")
    fun observeUncategorized(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE folderId = :folderId ORDER BY isPinned DESC, sortOrder DESC")
    fun observeInFolder(folderId: Long): Flow<List<Note>>

    @Query("SELECT * FROM notes ORDER BY isPinned DESC, sortOrder DESC")
    fun observeAll(): Flow<List<Note>>

    @Query("SELECT * FROM notes ORDER BY isPinned DESC, sortOrder DESC")
    suspend fun getAll(): List<Note>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getById(id: Long): Note?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: Note): Long

    @Update
    suspend fun update(note: Note)

    @Delete
    suspend fun delete(note: Note)

    // ── One-column writes ────────────────────────────────────────────────────
    // Each touches only what it names, so a write made from a stale copy of a note (a card that
    // was long-pressed a while ago, an editor still open) cannot undo a newer one.

    @Query("UPDATE notes SET title = :title, modifiedAt = :now WHERE id = :id")
    suspend fun rename(id: Long, title: String, now: Long)

    @Query("UPDATE notes SET lastOpenedAt = :openedAt WHERE id = :id")
    suspend fun setLastOpened(id: Long, openedAt: Long)

    @Query("UPDATE notes SET folderId = :folderId, sortOrder = :now, modifiedAt = :now WHERE id = :id")
    suspend fun setFolder(id: Long, folderId: Long?, now: Long)

    @Query("UPDATE notes SET folderId = :folderId, sortOrder = :sortOrder WHERE id = :id")
    suspend fun setPlace(id: Long, folderId: Long?, sortOrder: Long)

    @Query("UPDATE notes SET content = :content WHERE id = :id")
    suspend fun setContent(id: Long, content: String)

    @Query("UPDATE notes SET blocks = :blocks WHERE id = :id")
    suspend fun setBlocks(id: Long, blocks: String)

    @Query("UPDATE notes SET isPinned = :pinned, pinOrder = :pinOrder, modifiedAt = :now WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, pinOrder: Long, now: Long)

    /** Returns the rows changed: 0 when the note already has that size and order. */
    @Query(
        """
        UPDATE notes SET pinSize = :pinSize, pinOrder = :pinOrder
        WHERE id = :id AND (pinSize != :pinSize OR pinOrder != :pinOrder)
        """
    )
    suspend fun setPinLayout(id: Long, pinSize: String, pinOrder: Long): Int

    /** The front of the pinned notes, or null when nothing is pinned. */
    @Query("SELECT MIN(pinOrder) FROM notes WHERE isPinned = 1")
    suspend fun firstPinOrder(): Long?
}
