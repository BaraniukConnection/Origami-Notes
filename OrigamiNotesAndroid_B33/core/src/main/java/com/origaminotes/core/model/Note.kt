package com.origaminotes.core.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ForeignKey
import androidx.room.Index
import java.util.UUID

@Entity(
    tableName = "notes",
    foreignKeys = [
        ForeignKey(
            entity = Folder::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["folderId"])]
)
data class Note(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    /**
     * Plain-text mirror of the body. Kept authoritative for search, grid previews and export,
     * so those paths never have to parse [blocks].
     */
    val content: String,
    /** Block structure as JSON — see `NoteBlocks`. Null for notes written before the block model. */
    val blocks: String? = null,
    /** Which editor this note opens in. Stored as [NoteType.name]. */
    val type: String = NoteType.DEFAULT.name,
    val folderId: Long? = null,
    val isPinned: Boolean = false,
    /**
     * Legacy, superseded by [pinSize] and read by nothing but the v8→v9 migration and old backups.
     * The column stays: dropping one needs a full table rebuild on these SQLite versions.
     */
    val isFullWidth: Boolean = false,
    /** Size on the Dashboard while pinned — a [PinSize] name. Ordinary notes have no size. */
    val pinSize: String = PinSize.DEFAULT.name,
    /** Position among pinned notes, ascending. Set by pinning and by arranging, nothing else. */
    val pinOrder: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val modifiedAt: Long = System.currentTimeMillis(),
    /** Manual position, set once at creation and rewritten only by Assign Mode drags. */
    val sortOrder: Long = System.currentTimeMillis(),
    /** Touched every time the note is opened in the editor; drives [NoteSortMode.LAST_OPEN]. */
    val lastOpenedAt: Long = System.currentTimeMillis(),
    /**
     * Who this note is outside this database. [id] is only a row number — another phone has its own
     * note 12 — so archives and the links in them name a note by this. Never changes.
     */
    val uid: String = UUID.randomUUID().toString()
)

/**
 * Whether the note's title or text contains [lowercaseQuery]. An empty query matches everything.
 * Search reads the plain mirror, never the blocks.
 */
fun Note.matches(lowercaseQuery: String): Boolean =
    lowercaseQuery.isEmpty() ||
        title.lowercase().contains(lowercaseQuery) ||
        content.lowercase().contains(lowercaseQuery)
