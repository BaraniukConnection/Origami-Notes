package com.origaminotes.core.logic

import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note

/**
 * Arranging the Branches tree by dragging one row: next to another row, or into a folder. Everything
 * Assign Mode used to do, as one move at a time.
 *
 * The order the tree shows — and so the order this writes:
 *  - the top level mixes folders and notes in one order, ascending [Folder.sortOrder] /
 *    [Note.sortOrder] (folders first on a tie), the way Assign Mode always stored it;
 *  - inside a folder, its sub-folders come first (ascending [Folder.sortOrder]), then its notes,
 *    newest-placed first (descending [Note.sortOrder]: moving a note into a folder from elsewhere
 *    stamps it with the time, which puts it on top).
 */
object TreeArrange {

    /** One row of the tree. */
    sealed interface Key {
        data class F(val id: Long) : Key
        data class N(val id: Long) : Key
    }

    /** Where a held row lands. */
    sealed interface Spot {
        /** At the end of [folderId]'s contents (`null` = the end of the top level). */
        data class Into(val folderId: Long?) : Spot
        data class Before(val key: Key) : Spot
        data class After(val key: Key) : Spot
    }

    /** What a drop writes: only the rows that changed. */
    data class Change(
        val folders: List<Folder>,
        /** Notes whose folder or place changed: id → (folder, sortOrder). */
        val notes: Map<Long, Pair<Long?, Long>>
    ) {
        val isEmpty: Boolean get() = folders.isEmpty() && notes.isEmpty()
    }

    /** The folder [key] sits in (`null` = the top level). */
    fun parentOf(key: Key, folders: List<Folder>, notes: List<Note>): Long? = when (key) {
        is Key.F -> folders.firstOrNull { it.id == key.id }?.parentId
        is Key.N -> notes.firstOrNull { it.id == key.id }?.folderId
    }

    /** The rows directly inside [parentId], in the order the tree shows them. */
    fun siblings(parentId: Long?, folders: List<Folder>, notes: List<Note>): List<Key> {
        val subFolders = folders.filter { it.parentId == parentId }
        val subNotes = notes.filter { it.folderId == parentId }
        return if (parentId == null) {
            (subFolders.map { Triple<Key, Long, Int>(Key.F(it.id), it.sortOrder.toLong(), 0) } +
                subNotes.map { Triple<Key, Long, Int>(Key.N(it.id), it.sortOrder, 1) })
                .sortedWith(compareBy({ it.second }, { it.third }))
                .map { it.first }
        } else {
            subFolders.sortedBy { it.sortOrder }.map { Key.F(it.id) } +
                subNotes.sortedByDescending { it.sortOrder }.map { Key.N(it.id) }
        }
    }

    /** The folder a [spot] puts things in. */
    fun targetParent(spot: Spot, folders: List<Folder>, notes: List<Note>): Long? = when (spot) {
        is Spot.Into -> spot.folderId
        is Spot.Before -> parentOf(spot.key, folders, notes)
        is Spot.After -> parentOf(spot.key, folders, notes)
    }

    /** Whether [key] may land at [spot]: never next to itself, never inside itself. */
    fun canDrop(key: Key, spot: Spot, folders: List<Folder>, notes: List<Note>): Boolean {
        if (spot is Spot.Before && spot.key == key) return false
        if (spot is Spot.After && spot.key == key) return false
        val parent = targetParent(spot, folders, notes)
        if (parent != null && folders.none { it.id == parent }) return false
        if (key is Key.F && parent != null && FolderTree.isSelfOrDescendant(parent, key.id, folders)) return false
        return !arrange(key, spot, folders, notes).isEmpty
    }

    /**
     * The rows after [key] lands at [spot]. The siblings it leaves keep their order; the ones it
     * joins are renumbered. Empty when the drop is not allowed or changes nothing.
     */
    fun arrange(key: Key, spot: Spot, folders: List<Folder>, notes: List<Note>): Change {
        val parent = targetParent(spot, folders, notes)
        if (key is Key.F && parent != null && FolderTree.isSelfOrDescendant(parent, key.id, folders)) {
            return Change(emptyList(), emptyMap())
        }
        val row = siblings(parent, folders, notes).filter { it != key }.toMutableList()
        val at = when (spot) {
            is Spot.Into -> row.size
            is Spot.Before -> row.indexOf(spot.key).takeIf { it >= 0 } ?: row.size
            is Spot.After -> row.indexOf(spot.key).takeIf { it >= 0 }?.plus(1) ?: row.size
        }
        row.add(at, key)

        val newFolders = mutableMapOf<Long, Folder>()
        val newNotes = mutableMapOf<Long, Pair<Long?, Long>>()
        if (parent == null) {
            row.forEachIndexed { i, k ->
                when (k) {
                    is Key.F -> folders.firstOrNull { it.id == k.id }?.let { newFolders[it.id] = it.copy(parentId = null, sortOrder = i) }
                    is Key.N -> newNotes[k.id] = null to i.toLong()
                }
            }
        } else {
            // Inside a folder its sub-folders always come before its notes, whatever the drop said.
            val folderKeys = row.filterIsInstance<Key.F>()
            val noteKeys = row.filterIsInstance<Key.N>()
            folderKeys.forEachIndexed { i, k ->
                folders.firstOrNull { it.id == k.id }?.let { newFolders[it.id] = it.copy(parentId = parent, sortOrder = i) }
            }
            noteKeys.forEachIndexed { i, k -> newNotes[k.id] = parent to (noteKeys.size - i).toLong() }
        }
        // A folder that left a parent: the siblings it left renumber, closing the gap.
        if (key is Key.F) {
            val oldParent = parentOf(key, folders, notes)
            if (oldParent != parent && oldParent != null) {
                FolderTree.childrenOf(oldParent, folders).filter { it.id != key.id }.forEachIndexed { i, f ->
                    newFolders[f.id] = f.copy(sortOrder = i)
                }
            }
        }

        val byId = folders.associateBy { it.id }
        val noteById = notes.associateBy { it.id }
        return Change(
            folders = newFolders.values.filter { it != byId[it.id] },
            notes = newNotes.filter { (id, v) -> noteById[id]?.let { it.folderId != v.first || it.sortOrder != v.second } ?: false }
        )
    }
}
