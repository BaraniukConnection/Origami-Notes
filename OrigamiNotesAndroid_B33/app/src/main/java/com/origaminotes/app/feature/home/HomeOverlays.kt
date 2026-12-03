package com.origaminotes.app.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.origaminotes.app.feature.dashboard.NoteResizePicker
import com.origaminotes.app.ui.common.AssignFolderDialog
import com.origaminotes.app.ui.common.DeleteFolderDialog
import com.origaminotes.app.ui.common.DeleteNoteDialog
import com.origaminotes.app.ui.common.NoteRadialMenu
import com.origaminotes.app.ui.common.RenameDeleteRadialMenu
import com.origaminotes.app.ui.common.RenameFolderDialog
import com.origaminotes.app.ui.common.RenameNoteDialog
import com.origaminotes.app.ui.common.SpotlightOverlay
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.PinSize

/** What a long press landed on: it decides which ring opens. [bounds] is what the spotlight keeps lit. */
internal sealed interface ContextTarget {
    val anchor: Offset
    val bounds: Rect

    data class DashNote(val note: Note, override val anchor: Offset, override val bounds: Rect) : ContextTarget
    data class TreeFolder(val folder: Folder, override val anchor: Offset, override val bounds: Rect) : ContextTarget
    data class TreeNote(val note: Note, override val anchor: Offset, override val bounds: Rect) : ContextTarget
}

/** Whatever is open on top of the main screen: a long-press ring, or the dialog its button led to. */
@Stable
internal class HomeOverlayState {
    var contextTarget by mutableStateOf<ContextTarget?>(null)
        private set

    /** The ring's Resize was tapped: the size picker stands in for the ring. */
    var showResizePicker by mutableStateOf(false)

    var noteToDelete by mutableStateOf<Note?>(null)
    var noteToRename by mutableStateOf<Note?>(null)
    var noteToMove by mutableStateOf<Note?>(null)
    var folderToDelete by mutableStateOf<Folder?>(null)
    var folderToRename by mutableStateOf<Folder?>(null)

    fun openContextMenu(target: ContextTarget) {
        contextTarget = target
        showResizePicker = false
    }

    fun closeContextMenu() {
        contextTarget = null
        showResizePicker = false
    }
}

/**
 * The scrim of a long-press menu or a size picker: the content blurred and dimmed, the pressed
 * card cut out. Drawn UNDER the island, as the design system draws it — the island stays sharp
 * above the scrim, though it takes no taps while the menu is open.
 */
@Composable
internal fun HomeOverlayScrim(state: HomeOverlayState, arrange: ArrangeSession) {
    state.contextTarget?.let { target ->
        SpotlightOverlay(cardBounds = target.bounds, onDismiss = state::closeContextMenu)
    }
    arrange.sizeTarget?.let { (_, bounds) ->
        SpotlightOverlay(cardBounds = bounds, onDismiss = { arrange.sizeTarget = null })
    }
}

/** Whether a long-press menu or a size picker is open — the island takes no taps meanwhile. */
internal fun HomeOverlayState.menuOpen(arrange: ArrangeSession): Boolean =
    contextTarget != null || arrange.sizeTarget != null

/** The long-press rings, the size pickers and the dialogs, over everything — the island too. */
@Composable
internal fun HomeOverlays(
    state: HomeOverlayState,
    arrange: ArrangeSession,
    viewModel: HomeViewModel,
    folders: List<Folder>
) {
    state.contextTarget?.let { target ->
        val dismiss = state::closeContextMenu

        when (target) {
            is ContextTarget.DashNote ->
                if (!state.showResizePicker) {
                    NoteRadialMenu(
                        anchor = target.anchor,
                        isPinned = target.note.isPinned,
                        onDelete = { state.noteToDelete = target.note; dismiss() },
                        onFolder = { state.noteToMove = target.note; dismiss() },
                        onPin = { viewModel.togglePin(target.note.id); dismiss() },
                        onMove = {
                            // The pinned notes on screen, in the order they are shown.
                            arrange.start(viewModel.notes.value.filter { it.isPinned }.map { it.id })
                            dismiss()
                        },
                        onResize = { state.showResizePicker = true }
                    )
                } else {
                    NoteResizePicker(
                        current = PinSize.of(target.note),
                        cardBounds = target.bounds,
                        onSelectSize = { size ->
                            viewModel.setPinSize(target.note.id, size)
                            dismiss()
                        }
                    )
                }
            is ContextTarget.TreeFolder -> RenameDeleteRadialMenu(
                anchor = target.anchor,
                onRename = { state.folderToRename = target.folder; dismiss() },
                onDelete = { state.folderToDelete = target.folder; dismiss() }
            )
            is ContextTarget.TreeNote -> RenameDeleteRadialMenu(
                anchor = target.anchor,
                onRename = { state.noteToRename = target.note; dismiss() },
                onDelete = { state.noteToDelete = target.note; dismiss() }
            )
        }
    }

    // The size picker inside an arrangement: it changes the working size only.
    arrange.sizeTarget?.let { (note, bounds) ->
        val close = { arrange.sizeTarget = null }
        NoteResizePicker(
            current = arrange.sizes[note.id] ?: PinSize.of(note),
            cardBounds = bounds,
            onSelectSize = { size -> arrange.sizes[note.id] = size; close() }
        )
    }

    state.noteToDelete?.let { note ->
        DeleteNoteDialog(
            note = note,
            onConfirm = { viewModel.deleteNote(note); state.noteToDelete = null },
            onDismiss = { state.noteToDelete = null }
        )
    }
    state.folderToDelete?.let { folder ->
        DeleteFolderDialog(
            folder = folder,
            onConfirm = { viewModel.deleteFolder(folder); state.folderToDelete = null },
            onDismiss = { state.folderToDelete = null }
        )
    }
    state.folderToRename?.let { folder ->
        RenameFolderDialog(
            folder = folder,
            onConfirm = { name -> viewModel.renameFolder(folder, name); state.folderToRename = null },
            onDismiss = { state.folderToRename = null }
        )
    }
    state.noteToRename?.let { note ->
        RenameNoteDialog(
            note = note,
            onConfirm = { title -> viewModel.renameNote(note, title); state.noteToRename = null },
            onDismiss = { state.noteToRename = null }
        )
    }
    state.noteToMove?.let { note ->
        AssignFolderDialog(
            note = note,
            folders = folders,
            onAssign = { folder ->
                viewModel.moveNote(note.id, folder?.id)
                state.noteToMove = null
            },
            onDismiss = { state.noteToMove = null }
        )
    }
}
