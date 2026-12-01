package com.origaminotes.app.feature.branches.assign

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import com.origaminotes.core.logic.FolderTree
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note

/** A top-level row of Assign Mode: a root folder's panel, or a note that is in no folder. */
internal sealed interface RootKey {
    val id: Long

    data class OfFolder(override val id: Long) : RootKey
    data class OfNote(override val id: Long) : RootKey
}

/**
 * Everything Assign Mode knows while it is open: the working copy of the folders, the order of the
 * top-level rows, and — while something is held — what is dragged, where it is, and what it would
 * land on.
 *
 * Four things can be dragged, each with its own rules for what counts as a target:
 *  - a **root folder panel**: reordered among the top-level rows, or nested into another folder;
 *  - a **sub-folder row**: reordered, re-parented, nested, or pulled out to the top level;
 *  - a **note inside a panel**: moved to another folder, or out to Home;
 *  - a **root note** (one in no folder): reordered among the top-level rows, or put into a folder.
 *
 * Each has the same four steps — start, drag, drop, cancel — and a `retarget…` that works out the
 * target from where the dragged row's centre is. Nothing here draws; the composables read it.
 */
@Stable
internal class AssignDragState(initialFolders: List<Folder>) {

    // ── Fed in by the list on every composition ──────────────────────────────
    var notes by mutableStateOf<List<Note>>(emptyList())
    var noteAssignments by mutableStateOf<Map<Long, Long?>>(emptyMap())
    var onFoldersChange: (List<Folder>) -> Unit = {}
    var onNoteAssign: (noteId: Long, folderId: Long?) -> Unit = { _, _ -> }
    var onNoteSortOrdersChange: (Map<Long, Long>) -> Unit = {}

    // ── The working arrangement ──────────────────────────────────────────────
    var folders by mutableStateOf(initialFolders)
        private set

    /** Folder panels and root notes, in the order they are shown. */
    val rootOrder = mutableStateListOf<RootKey>()
    val expandedPanels = mutableStateMapOf<Long, Boolean>()

    // ── Where things are on screen (window coordinates) ──────────────────────
    // Only recorded while nothing is dragged: the preview slots open real space and push rows
    // around, and if the targets moved with them a slot would chase the finger and flicker.
    val panelBounds = mutableStateMapOf<Long, Rect>()
    val rootItemBounds = mutableStateMapOf<RootKey, Rect>()
    val rootHeaderBounds = mutableStateMapOf<Long, Rect>()
    val childBounds = mutableStateMapOf<Long, Rect>()
    val noteBounds = mutableStateMapOf<Long, Rect>()
    var listTopY by mutableFloatStateOf(0f)
    var listBoxHeight by mutableFloatStateOf(0f)

    // ── Root row drag (a folder panel or a root note) ────────────────────────
    var draggingRoot by mutableStateOf<RootKey?>(null)
        private set
    var ghostRootY by mutableFloatStateOf(0f)
        private set
    /** The folder a dragged root panel would be nested into. */
    var dropTargetId by mutableStateOf<Long?>(null)
        private set
    /** The root row a dragged root row would be placed in front of; null with nothing nested = the end. */
    var insertBeforeRoot by mutableStateOf<RootKey?>(null)
        private set

    // ── Sub-folder drag ──────────────────────────────────────────────────────
    var draggingChildId by mutableStateOf<Long?>(null)
        private set
    var ghostChildY by mutableFloatStateOf(0f)
        private set
    var childNestTargetId by mutableStateOf<Long?>(null)
        private set
    var childInsertParentId by mutableStateOf<Long?>(null)
        private set
    var childInsertBeforeId by mutableStateOf<Long?>(null)
        private set

    // ── Note drag (a note inside a panel) ────────────────────────────────────
    var draggingNoteId by mutableStateOf<Long?>(null)
        private set
    var ghostNoteY by mutableFloatStateOf(0f)
        private set
    /** The folder a dragged note — of either kind — would go into. */
    var noteHoveredPanelId by mutableStateOf<Long?>(null)
        private set
    /** A dragged note is over nothing: letting go takes it out to Home. */
    var noteHoveredDefault by mutableStateOf(false)
        private set

    // ── Auto-scroll ──────────────────────────────────────────────────────────
    /** How far the list has scrolled since the drag began; added to every search over the frozen bounds. */
    var dragScroll by mutableFloatStateOf(0f)
    /** The active drag's target search, re-run when auto-scroll moves the list under a still finger. */
    var retarget: (() -> Unit)? = null
        private set

    // ── Reading the arrangement ──────────────────────────────────────────────

    /** The folder a note is in as things stand in this session, not as stored. */
    fun effectiveFolderId(note: Note): Long? =
        if (noteAssignments.containsKey(note.id)) noteAssignments[note.id] else note.folderId

    /** Notes in [folderId] as this session has them; `null` = the root notes. */
    fun notesIn(folderId: Long?): List<Note> = notes.filter { effectiveFolderId(it) == folderId }

    /**
     * Brings [rootOrder] in line with the folders and notes: rows that are gone leave, new ones
     * are slotted in by their stored sortOrder. Rows already there keep the place the user gave them.
     */
    fun syncRootOrder() {
        val valid: Set<RootKey> =
            FolderTree.panels(folders).mapTo(mutableSetOf<RootKey>()) { RootKey.OfFolder(it.root.id) } +
                notesIn(null).map { RootKey.OfNote(it.id) }
        rootOrder.removeAll { it !in valid }
        val added = valid - rootOrder.toSet()
        if (added.isEmpty()) return

        val folderOrder = folders.associate { it.id to it.sortOrder.toLong() }
        val noteOrder = notes.associate { it.id to it.sortOrder }
        fun sortOrderOf(key: RootKey): Long = when (key) {
            is RootKey.OfFolder -> folderOrder[key.id]
            is RootKey.OfNote -> noteOrder[key.id]
        } ?: Long.MAX_VALUE

        added.sortedBy(::sortOrderOf).forEach { key ->
            val order = sortOrderOf(key)
            val index = rootOrder.indexOfFirst { sortOrderOf(it) > order }
            if (index == -1) rootOrder.add(key) else rootOrder.add(index, key)
        }
    }

    // ── What is being dragged, and the preview it calls for ──────────────────

    val dragActive: Boolean get() = draggingRoot != null || draggingChildId != null || draggingNoteId != null

    /** A note of either kind is held. */
    val noteHeld: Boolean get() = draggingNoteId != null || draggingRoot is RootKey.OfNote

    val draggedFolderId: Long? get() = (draggingRoot as? RootKey.OfFolder)?.id ?: draggingChildId
    val draggedNoteId: Long? get() = draggingNoteId ?: (draggingRoot as? RootKey.OfNote)?.id

    /** What the landing slot says: the dragged thing's own name. */
    val previewLabel: String
        get() = draggedFolderId?.let { id -> folders.firstOrNull { it.id == id }?.name }
            ?: draggedNoteId?.let { id -> notes.firstOrNull { it.id == id }?.title?.ifBlank { "(Untitled)" } }
            ?: ""

    /** The Y of whichever ghost is up, in window coordinates. */
    val ghostY: Float
        get() = when {
            draggingRoot != null -> ghostRootY
            draggingChildId != null -> ghostChildY
            else -> ghostNoteY
        }

    /** A root row is being reordered — not hovering a folder it would go into. */
    val rootReorder: Boolean
        get() = draggingRoot != null && dropTargetId == null && noteHoveredPanelId == null && !noteHoveredDefault

    // Dropping back between its current neighbours changes nothing, so no slot is shown: the
    // faded original already says where it is.
    val rootNoop: Boolean
        get() = draggingRoot != null &&
            rootOrder.getOrNull(rootOrder.indexOf(draggingRoot) + 1) == insertBeforeRoot

    val childNoop: Boolean
        get() {
            val id = draggingChildId ?: return false
            val dragged = folders.firstOrNull { it.id == id } ?: return false
            val siblings = FolderTree.childrenOf(dragged.parentId, folders)
            val next = siblings.getOrNull(siblings.indexOfFirst { it.id == id } + 1)?.id
            val parent = childNestTargetId ?: childInsertParentId
            val before = if (childNestTargetId != null) null else childInsertBeforeId
            return parent == dragged.parentId && before == next
        }

    /**
     * The folder a dragged folder is about to land at the end of: nesting appends, and so does a
     * reorder that found no row below it.
     */
    val endGroup: Long?
        get() = when {
            childNoop -> null
            draggingChildId != null && childNestTargetId != null -> childNestTargetId
            draggingChildId != null && childInsertBeforeId == null -> childInsertParentId
            draggingRoot is RootKey.OfFolder -> dropTargetId
            else -> null
        }

    /** A folder is about to be nested into [folderId]. */
    fun isFolderDropTarget(folderId: Long): Boolean =
        dropTargetId == folderId || (childNestTargetId == folderId && draggingChildId != null)

    /** A note is about to be put into [folderId]. */
    fun isNoteDropTarget(folderId: Long): Boolean = noteHoveredPanelId == folderId && noteHeld

    /** A dragged folder would be placed right above the root row [key]. */
    fun insertsAboveRoot(key: RootKey): Boolean =
        (rootReorder && insertBeforeRoot == key && !rootNoop) ||
            (key is RootKey.OfFolder && childLandsAtRoot && childInsertBeforeId == key.id)

    /** A dragged folder would be placed after the last root row. */
    val insertsAtRootEnd: Boolean
        get() = (rootReorder && insertBeforeRoot == null && !rootNoop) ||
            (childLandsAtRoot && childInsertBeforeId == null)

    /** A sub-folder is being pulled out to the top level. */
    private val childLandsAtRoot: Boolean
        get() = draggingChildId != null && childNestTargetId == null && childInsertParentId == null

    /** A dragged sub-folder would be placed right above the sub-folder row [child]. */
    fun insertsAboveChild(child: Folder): Boolean =
        draggingChildId != null && childNestTargetId == null &&
            childInsertParentId == child.parentId && childInsertBeforeId == child.id && !childNoop

    /** Where a dragged note would sit among [folderNotes] once moved into [folderId], or -1. */
    fun noteSlot(folderId: Long, folderNotes: List<Note>): Int {
        val id = draggedNoteId ?: return -1
        if (noteHoveredPanelId != folderId || folderNotes.any { it.id == id }) return -1
        return notes.filter { n -> n.id == id || folderNotes.any { it.id == n.id } }.indexOfFirst { it.id == id }
    }

    // ── Root folder panel ────────────────────────────────────────────────────

    fun startRootFolderDrag(key: RootKey.OfFolder) {
        if (draggingChildId != null || draggingNoteId != null) return
        retarget = { retargetRootFolder(key) }
        draggingRoot = key
        ghostRootY = rootItemBounds[key]?.top ?: panelBounds[key.id]?.top ?: 0f
    }

    /** Returns whether the movement was this drag's to take. */
    fun dragRootFolder(key: RootKey.OfFolder, deltaY: Float): Boolean {
        if (draggingRoot != key) return false
        ghostRootY += deltaY
        retargetRootFolder(key)
        return true
    }

    private fun retargetRootFolder(key: RootKey.OfFolder) {
        if (draggingRoot != key) return
        val y = ghostRootY + (rootItemBounds[key]?.height ?: 0f) / 2f + dragScroll
        // Over the middle of another panel: nest into it. Anywhere else: reorder.
        val nestInto = panelBounds.entries.firstOrNull { (id, b) -> id != key.id && b.middleHalfHas(y) }?.key
        dropTargetId = nestInto
        insertBeforeRoot = if (nestInto != null) null else rootRowBelow(key, y)
    }

    fun dropRootFolder(key: RootKey.OfFolder) {
        if (draggingRoot != key) return
        val nestInto = dropTargetId
        if (nestInto != null) {
            commitFolders(FolderTree.nestUnder(key.id, nestInto, folders))
            rootOrder.remove(key)
        } else {
            commitRootReorder(key)
        }
        endRootDrag()
    }

    fun cancelRootDrag(key: RootKey) {
        if (draggingRoot == key) endRootDrag()
    }

    private fun endRootDrag() {
        draggingRoot = null
        dropTargetId = null
        insertBeforeRoot = null
        noteHoveredPanelId = null
        noteHoveredDefault = false
        retarget = null
    }

    /** The first root row whose middle is below [y] — the one a dragged root row goes in front of. */
    private fun rootRowBelow(dragged: RootKey, y: Float): RootKey? = rootOrder
        .filter { it != dragged }
        .mapNotNull { key -> rootItemBounds[key]?.let { key to it } }
        .sortedBy { (_, b) -> b.top }
        .firstOrNull { (_, b) -> y < b.top + b.height / 2f }
        ?.first

    /** Moves [key] to its new place among the root rows and writes the order into the working data. */
    private fun commitRootReorder(key: RootKey) {
        val from = rootOrder.indexOf(key)
        if (from >= 0) {
            rootOrder.removeAt(from)
            val to = insertBeforeRoot?.let { rootOrder.indexOf(it) }?.takeIf { it >= 0 } ?: rootOrder.size
            rootOrder.add(to, key)
        }
        // Folders and root notes share one order: both take their index among the root rows, so
        // a folder and a note never claim the same place.
        val position = rootOrder.withIndex().associate { (index, k) -> k to index }
        commitFolders(folders.map { folder ->
            val index = position[RootKey.OfFolder(folder.id)]
            if (index != null && folder.parentId == null) folder.copy(sortOrder = index) else folder
        })
        onNoteSortOrdersChange(
            position.filterKeys { it is RootKey.OfNote }.map { (k, index) -> k.id to index.toLong() }.toMap()
        )
    }

    private fun commitFolders(updated: List<Folder>) {
        folders = updated
        onFoldersChange(updated)
    }

    // ── Sub-folder row ───────────────────────────────────────────────────────

    fun startChildDrag(childId: Long) {
        if (draggingRoot != null || draggingNoteId != null) return
        retarget = { retargetChild(childId) }
        draggingChildId = childId
        ghostChildY = childBounds[childId]?.top ?: 0f
        childNestTargetId = null
        childInsertParentId = folders.firstOrNull { it.id == childId }?.parentId
        childInsertBeforeId = null
    }

    fun dragChild(childId: Long, deltaY: Float): Boolean {
        if (draggingChildId != childId) return false
        ghostChildY += deltaY
        retargetChild(childId)
        return true
    }

    private fun retargetChild(childId: Long) {
        if (draggingChildId != childId) return
        val y = ghostChildY + (childBounds[childId]?.height ?: 0f) / 2f + dragScroll

        // Over the middle of a panel header or of another sub-folder row: nest into that folder.
        // Its own sub-folders are not candidates — a folder cannot go inside itself.
        val nestInto = rootHeaderBounds.entries.firstOrNull { (id, b) -> id != childId && b.middleHalfHas(y) }?.key
            ?: childBounds.entries.firstOrNull { (id, b) ->
                id != childId && !FolderTree.isSelfOrDescendant(id, childId, folders) && b.middleHalfHas(y)
            }?.key
        childNestTargetId = nestInto
        if (nestInto != null) return

        val panelId = panelBounds.entries.firstOrNull { (_, b) -> y in b.top..b.bottom }?.key
        if (panelId == null) {
            // Outside every panel: out to the top level, in front of the first panel below.
            childInsertParentId = null
            childInsertBeforeId = FolderTree.panels(folders)
                .firstOrNull { panel -> panelBounds[panel.root.id]?.let { b -> y < b.top + b.height / 2f } == true }
                ?.root?.id
        } else {
            // Inside a panel: in front of the first row whose middle is below, as its sibling —
            // or, below them all, after the last row as its sibling.
            val inPanel = FolderTree.descendantIds(panelId, folders)
            val rows = childBounds.entries
                .filter { (id, _) -> id in inPanel && id != childId }
                .sortedBy { (_, b) -> b.top }
                .mapNotNull { (id, b) -> folders.firstOrNull { it.id == id }?.let { it to b } }
            val below = rows.firstOrNull { (_, b) -> y < b.top + b.height / 2f }?.first
            val sibling = below ?: rows.lastOrNull()?.first
            // An empty panel has no row to be a sibling of: straight into the panel's folder.
            childInsertParentId = if (sibling != null) sibling.parentId else panelId
            childInsertBeforeId = below?.id
        }
    }

    fun dropChild(childId: Long) {
        if (draggingChildId != childId) return
        val nestInto = childNestTargetId
        commitFolders(
            if (nestInto != null) FolderTree.move(childId, nestInto, null, folders)
            else FolderTree.move(childId, childInsertParentId, childInsertBeforeId, folders)
        )
        endChildDrag()
    }

    fun cancelChildDrag(childId: Long) {
        if (draggingChildId == childId) endChildDrag()
    }

    private fun endChildDrag() {
        draggingChildId = null
        childNestTargetId = null
        childInsertParentId = null
        childInsertBeforeId = null
        retarget = null
    }

    // ── Note inside a panel ──────────────────────────────────────────────────

    fun startNoteDrag(noteId: Long) {
        if (draggingRoot != null || draggingChildId != null) return
        retarget = { retargetNote(noteId) }
        draggingNoteId = noteId
        ghostNoteY = noteBounds[noteId]?.top ?: 0f
        noteHoveredPanelId = null
    }

    fun dragNote(noteId: Long, deltaY: Float): Boolean {
        if (draggingNoteId != noteId) return false
        ghostNoteY += deltaY
        retargetNote(noteId)
        return true
    }

    private fun retargetNote(noteId: Long) {
        if (draggingNoteId != noteId) return
        val y = ghostNoteY + (noteBounds[noteId]?.height ?: 48f) / 2f + dragScroll

        val folderId = notes.firstOrNull { it.id == noteId }?.let(::effectiveFolderId)
        val ownPanelId = rootFolderIdOf(folderId)
        // A note lying directly in a root folder is already in its own panel, so that panel is no
        // target for it. A note in a sub-folder can be dropped on its panel: up into the root folder.
        val directlyInPanel = folderId == ownPanelId

        val target = panelBounds.entries
            .firstOrNull { (id, b) -> !(directlyInPanel && id == ownPanelId) && y >= b.top && y <= b.bottom }?.key
            ?: childBounds.entries.firstOrNull { (_, b) -> b.middleHalfHas(y) }?.key
        noteHoveredPanelId = target

        val overOwnPanel = panelBounds[ownPanelId]?.let { y >= it.top && y <= it.bottom } ?: false
        noteHoveredDefault = target == null && !overOwnPanel
    }

    fun dropNote(noteId: Long) {
        if (draggingNoteId != noteId) return
        val target = noteHoveredPanelId
        if (target != null) {
            onNoteAssign(noteId, target)
        } else if (noteHoveredDefault) {
            onNoteAssign(noteId, null)
            val key = RootKey.OfNote(noteId)
            if (key !in rootOrder) rootOrder.add(key)
        }
        endNoteDrag()
    }

    fun cancelNoteDrag(noteId: Long) {
        if (draggingNoteId == noteId) endNoteDrag()
    }

    private fun endNoteDrag() {
        draggingNoteId = null
        noteHoveredPanelId = null
        noteHoveredDefault = false
        retarget = null
    }

    /** The root folder [folderId] sits under — itself, if it is one. */
    private fun rootFolderIdOf(folderId: Long?): Long? {
        val byId = folders.associateBy { it.id }
        var current = byId[folderId] ?: return null
        var hops = 0
        while (hops++ <= folders.size) {
            current = byId[current.parentId] ?: return current.id
        }
        return current.id
    }

    // ── Root note ────────────────────────────────────────────────────────────

    fun startRootNoteDrag(key: RootKey.OfNote) {
        if (draggingChildId != null || draggingNoteId != null) return
        retarget = { retargetRootNote(key) }
        draggingRoot = key
        ghostRootY = rootItemBounds[key]?.top ?: 0f
        noteHoveredPanelId = null
    }

    fun dragRootNote(key: RootKey.OfNote, deltaY: Float): Boolean {
        if (draggingRoot != key) return false
        ghostRootY += deltaY
        retargetRootNote(key)
        return true
    }

    private fun retargetRootNote(key: RootKey.OfNote) {
        if (draggingRoot != key) return
        val y = ghostRootY + (rootItemBounds[key]?.height ?: 48f) / 2f + dragScroll

        // Over the middle of a panel or of a sub-folder row: into that folder.
        val target = panelBounds.entries.firstOrNull { (_, b) -> b.middleHalfHas(y) }?.key
            ?: childBounds.entries.firstOrNull { (_, b) -> b.middleHalfHas(y) }?.key
        noteHoveredPanelId = target
        if (target != null) {
            insertBeforeRoot = null
            noteHoveredDefault = false
            return
        }
        // Below the list — over the bar — it stays a root note, where it was. Otherwise: reorder.
        noteHoveredDefault = listBoxHeight > 0f && y - dragScroll > listTopY + listBoxHeight
        if (!noteHoveredDefault) insertBeforeRoot = rootRowBelow(key, y)
    }

    fun dropRootNote(key: RootKey.OfNote) {
        if (draggingRoot != key) return
        val target = noteHoveredPanelId
        when {
            target != null -> {
                onNoteAssign(key.id, target)
                rootOrder.remove(key)
            }
            // Already a root note, and let go over the bar: nothing changes.
            noteHoveredDefault -> Unit
            else -> commitRootReorder(key)
        }
        endRootDrag()
    }

    /** The middle half of a row: where hovering means "into this" rather than "next to this". */
    private fun Rect.middleHalfHas(y: Float): Boolean = y in (top + height * 0.25f)..(bottom - height * 0.25f)
}
