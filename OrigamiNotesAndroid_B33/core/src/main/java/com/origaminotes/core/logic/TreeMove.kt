package com.origaminotes.core.logic

import com.origaminotes.core.model.Folder

/**
 * Moving one row of the Branches tree by dragging it onto a folder, outside Assign Mode. The
 * rules are the tree's own ([FolderTree]): a folder never goes inside itself or anything it
 * contains, and a drop that changes nothing is not a drop.
 */
object TreeMove {

    /** Can folder [folderId] go into [targetId] (`null` = the top level)? */
    fun canMoveFolder(folderId: Long, targetId: Long?, folders: List<Folder>): Boolean {
        val folder = folders.firstOrNull { it.id == folderId } ?: return false
        if (folder.parentId == targetId) return false
        if (targetId == null) return true
        if (folders.none { it.id == targetId }) return false
        return !FolderTree.isSelfOrDescendant(targetId, folderId, folders)
    }

    /** Can a note now in [currentFolderId] go into [targetId] (`null` = Home)? */
    fun canMoveNote(currentFolderId: Long?, targetId: Long?, folders: List<Folder>): Boolean =
        currentFolderId != targetId && (targetId == null || folders.any { it.id == targetId })

    /**
     * The folders after moving [folderId] into [targetId], at the end of its new siblings; the
     * siblings it leaves are renumbered. Unchanged when the move is not allowed.
     */
    fun moveFolder(folderId: Long, targetId: Long?, folders: List<Folder>): List<Folder> =
        if (canMoveFolder(folderId, targetId, folders)) FolderTree.move(folderId, targetId, null, folders)
        else folders

    /** Just the folders whose parent or order [after] changed against [before]. */
    fun changed(before: List<Folder>, after: List<Folder>): List<Folder> {
        val old = before.associateBy { it.id }
        return after.filter { it != old[it.id] }
    }
}
