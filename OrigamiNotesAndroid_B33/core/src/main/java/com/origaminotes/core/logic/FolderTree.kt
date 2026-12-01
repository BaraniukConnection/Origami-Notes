package com.origaminotes.core.logic

import com.origaminotes.core.model.Folder

/**
 * The folder hierarchy, read out of the flat list Room stores it as. A folder names its parent in
 * [Folder.parentId] and its place among its siblings in [Folder.sortOrder]; everything here is a
 * pure function over such a list, so the tree, Assign Mode and the pickers agree on one reading.
 */
object FolderTree {

    /** A folder with the folders inside it, each level in sibling order. */
    data class Node(val folder: Folder, val children: List<Node>)

    /** A root folder and everything under it — one panel of Assign Mode. */
    data class Panel(val root: Folder, val subtree: List<Node>)

    /** One panel per root folder, in order. */
    fun panels(folders: List<Folder>): List<Panel> {
        val byParent = folders.groupBy { it.parentId }
        fun subtree(parentId: Long): List<Node> =
            byParent[parentId].orEmpty().sortedBy { it.sortOrder }.map { Node(it, subtree(it.id)) }
        return byParent[null].orEmpty().sortedBy { it.sortOrder }.map { Panel(it, subtree(it.id)) }
    }

    /** [nodes] as rows, top to bottom, each with how deep it sits. */
    fun flatten(nodes: List<Node>, depth: Int = 0): List<Pair<Folder, Int>> =
        nodes.flatMap { listOf(it.folder to depth) + flatten(it.children, depth + 1) }

    /** Sub-folders of [parentId] (`null` = the roots), in order. */
    fun childrenOf(parentId: Long?, folders: List<Folder>): List<Folder> =
        folders.filter { it.parentId == parentId }.sortedBy { it.sortOrder }

    /** Ids of every folder under [rootId], at any depth. [rootId] itself is not included. */
    fun descendantIds(rootId: Long, folders: List<Folder>): Set<Long> {
        val byParent = folders.groupBy { it.parentId }
        val result = mutableSetOf<Long>()
        val queue = ArrayDeque(listOf(rootId))
        while (queue.isNotEmpty()) {
            byParent[queue.removeFirst()].orEmpty().forEach {
                // `add` is false for a folder already seen, so a malformed loop cannot spin here.
                if (result.add(it.id)) queue.add(it.id)
            }
        }
        return result
    }

    /** True when [folderId] is [ancestorId] or sits anywhere under it. */
    fun isSelfOrDescendant(folderId: Long?, ancestorId: Long, folders: List<Folder>): Boolean {
        val byId = folders.associateBy { it.id }
        var current = byId[folderId]
        var hops = 0
        while (current != null && hops++ <= folders.size) {
            if (current.id == ancestorId) return true
            current = byId[current.parentId]
        }
        return false
    }

    /**
     * Moves [folderId] into [targetId], after the target's own sub-folders — where the drop preview
     * shows it. Keeping its old sortOrder would drop it somewhere arbitrary among them.
     */
    fun nestUnder(folderId: Long, targetId: Long, folders: List<Folder>): List<Folder> {
        // A folder cannot go inside itself or inside something it contains.
        if (isSelfOrDescendant(targetId, folderId, folders)) return folders
        val end = (folders.filter { it.parentId == targetId }.maxOfOrNull { it.sortOrder } ?: -1) + 1
        return folders.map { if (it.id == folderId) it.copy(parentId = targetId, sortOrder = end) else it }
    }

    /**
     * Moves [folderId] to [newParentId] (`null` = root), in front of [insertBeforeId] (`null` = at
     * the end). One operation covers every folder drag: reordering among siblings, re-parenting,
     * and un-nesting to the root. The siblings it leaves and the ones it joins are both renumbered.
     */
    fun move(folderId: Long, newParentId: Long?, insertBeforeId: Long?, folders: List<Folder>): List<Folder> {
        if (newParentId != null && isSelfOrDescendant(newParentId, folderId, folders)) return folders
        val folder = folders.firstOrNull { it.id == folderId } ?: return folders
        val moved = folder.copy(parentId = newParentId)

        val oldSiblings = childrenOf(folder.parentId, folders).filter { it.id != folderId }
        val newSiblings = childrenOf(newParentId, folders).filter { it.id != folderId }.toMutableList()
        val at = newSiblings.indexOfFirst { it.id == insertBeforeId }.takeIf { it >= 0 } ?: newSiblings.size
        newSiblings.add(at, moved)

        // The new siblings last: when the parent did not change they are the same folders, and
        // theirs is the order that counts.
        val updated = (renumbered(oldSiblings) + renumbered(newSiblings)).associateBy { it.id }
        return folders.map { updated[it.id] ?: it }
    }

    private fun renumbered(siblings: List<Folder>) = siblings.mapIndexed { i, folder -> folder.copy(sortOrder = i) }

    /** "Parent / Child / Leaf" for a folder. Bounded so a malformed parent chain can't hang. */
    fun path(folder: Folder, folders: List<Folder>, separator: String = " / "): String {
        val segments = ArrayDeque(listOf(folder.name))
        var parentId = folder.parentId
        var hops = 0
        while (parentId != null && hops++ <= folders.size) {
            val parent = folders.firstOrNull { it.id == parentId } ?: break
            segments.addFirst(parent.name)
            parentId = parent.parentId
        }
        return segments.joinToString(separator)
    }

    /**
     * [folders] ordered so that every folder comes after its parent — the order they can be
     * inserted in without tripping the parent foreign key. Folders whose parent is missing come
     * last, as they are.
     */
    fun parentsFirst(folders: List<Folder>): List<Folder> {
        val result = mutableListOf<Folder>()
        val remaining = folders.toMutableList()
        val inserted = mutableSetOf<Long>()
        while (remaining.isNotEmpty()) {
            val batch = remaining.filter { it.parentId == null || it.parentId in inserted }
            if (batch.isEmpty()) { result.addAll(remaining); break }
            result.addAll(batch)
            batch.forEach { inserted.add(it.id) }
            remaining.removeAll(batch.toSet())
        }
        return result
    }
}
