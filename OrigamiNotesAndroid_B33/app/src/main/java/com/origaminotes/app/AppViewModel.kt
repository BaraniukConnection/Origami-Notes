package com.origaminotes.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mohamedrejeb.richeditor.model.RichTextState
import com.origaminotes.app.ui.common.launchLogged
import com.origaminotes.core.data.AppSettings
import com.origaminotes.core.data.NotesRepository
import com.origaminotes.core.data.SettingsRepository
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.logic.StoredHtmlRepair
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/** What the app needs before any screen: the theme, the what's-new gate, the widget pickers. */
class AppViewModel(
    private val notes: NotesRepository,
    private val settingsRepository: SettingsRepository,
    private val appScope: CoroutineScope
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings

    // For the widget pickers, which can open over any screen.
    val allNotes: StateFlow<List<Note>> = notes.observeNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allFolders: StateFlow<List<Folder>> = notes.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Left unflagged on failure, so it retries next launch.
        viewModelScope.launchLogged("repair stored notes") {
            // Blocks first: the mirror repair reads them.
            repairBlockHtml()
            repairPlainTextMirrors()
        }
    }

    fun markWhatsNewSeen(version: String) {
        appScope.launchLogged("mark what's new seen") { settingsRepository.markWhatsNewSeen(version) }
    }

    /** Rewrites block HTML stored entity-encoded (before B33) as UTF-8. Once; see StoredHtmlRepair. */
    private suspend fun repairBlockHtml() {
        if (settingsRepository.isBlockHtmlRepaired()) return
        val repaired = withContext(Dispatchers.Default) {
            notes.getNotes().mapNotNull { note ->
                StoredHtmlRepair.repairBlocks(note.blocks)?.let { note.id to it }
            }.toMap()
        }
        notes.rewriteBlocks(repaired)
        settingsRepository.markBlockHtmlRepaired()
    }

    /**
     * Rebuilds `Note.content` for notes saved while the plain mirror was produced by stripping
     * `toHtml()`. That output entity-encodes non-ASCII text, so those mirrors read as
     * `&Ncy;&ocy;&tcy;…` — breaking search, widgets and export while the in-app card, which
     * renders the HTML, looked fine.
     *
     * Runs once, guarded by a preference. `modifiedAt` is left alone: this is a repair, not an edit.
     */
    private suspend fun repairPlainTextMirrors() {
        if (settingsRepository.isPlainMirrorRepaired()) return
        val repaired = withContext(Dispatchers.Default) {
            buildMap {
                notes.getNotes().forEach { note ->
                    // Pre-block notes have nothing to project from.
                    val stored = note.blocks ?: return@forEach
                    // A canvas body is not blocks; its mirror is written by its own editor.
                    if (NoteType.of(note).holdsCanvas) return@forEach
                    val plain = if (NoteType.of(note).holdsTasks) {
                        // v2: task mirrors were written with the 9:00 every task is born
                        // with, which then read as a real time in search and snippets.
                        NoteBlocks.toPlainText(NoteBlocks.decode(stored, note.content))
                    } else {
                        val html = NoteBlocks.previewHtml(stored, note.content)
                        if (html.isBlank()) return@forEach
                        RichTextState().setHtml(html).toText().trim()
                    }
                    if (plain.isNotBlank() && plain != note.content) put(note.id, plain)
                }
            }
        }
        notes.rewriteContents(repaired)
        settingsRepository.markPlainMirrorRepaired()
    }
}
