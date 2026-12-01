package com.origaminotes.app.feature.home

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.PinSize

/** The two tabs of the main screen. */
enum class HomeTab { DASHBOARD, BRANCHES }

// Two things on the main screen are edited as a session: nothing is written while it is open,
// Accept saves it all at once, Cancel (or Back) drops it. Each session is a working copy.

/** Assign Mode on the Branches tab: folders and notes dragged into a new arrangement. */
@Stable
internal class AssignSession {
    var isActive by mutableStateOf(false)
        private set

    /** The folders as rearranged so far. */
    var folders by mutableStateOf<List<Folder>>(emptyList())

    /** Notes moved to another folder: note id → folder id, `null` for Home. */
    val noteAssignments = mutableStateMapOf<Long, Long?>()

    /** Root notes reordered among the root folders: note id → position. */
    val noteSortOrders = mutableStateMapOf<Long, Long>()

    fun start(currentFolders: List<Folder>) {
        folders = currentFolders.toList()
        noteAssignments.clear()
        noteSortOrders.clear()
        isActive = true
    }

    fun end() {
        noteAssignments.clear()
        noteSortOrders.clear()
        isActive = false
    }

    /**
     * The positions to save. A note that was also moved into a folder is left out: its place among
     * the root rows no longer means anything, and the move gives it an order of its own.
     */
    fun sortOrdersToSave(): Map<Long, Long> = noteSortOrders.filterKeys { it !in noteAssignments }
}

/** Arranging the pinned notes on the Dashboard: their order and their sizes. */
@Stable
internal class ArrangeSession {
    /** The pinned note ids, front to back; `null` while not arranging. */
    var order by mutableStateOf<List<Long>?>(null)

    /** Sizes changed in this session; a note not in here keeps the size it has. */
    val sizes = mutableStateMapOf<Long, PinSize>()

    /** The tile whose size picker is up, with where it is on screen. */
    var sizeTarget by mutableStateOf<Pair<Note, Rect>?>(null)

    val isActive: Boolean get() = order != null

    fun start(pinnedIds: List<Long>) {
        order = pinnedIds
        sizes.clear()
    }

    fun end() {
        order = null
        sizes.clear()
        sizeTarget = null
    }
}
