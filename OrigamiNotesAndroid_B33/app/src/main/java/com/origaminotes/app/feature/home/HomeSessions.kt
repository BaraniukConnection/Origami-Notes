package com.origaminotes.app.feature.home

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.PinSize

/** The two tabs of the main screen. */
enum class HomeTab { DASHBOARD, BRANCHES }

// Arranging the pinned notes is edited as a session: nothing is written while it is open,
// Accept saves it all at once, Cancel (or Back) drops it. Each session is a working copy.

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
