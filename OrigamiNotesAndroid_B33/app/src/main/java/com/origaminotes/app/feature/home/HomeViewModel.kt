package com.origaminotes.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.origaminotes.app.ui.common.launchLogged
import com.origaminotes.core.data.AppSettings
import com.origaminotes.core.data.NotesRepository
import com.origaminotes.core.data.SettingsRepository
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteSortMode
import com.origaminotes.core.model.PinSize
import com.origaminotes.core.logic.NoteSearch
import com.origaminotes.core.logic.SearchHit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class HomeUiState(
    /** The folder the Dashboard shows; `null` is Home — the notes that belong to no folder. */
    val selectedFolder: Folder? = null,
    val isSearchActive: Boolean = false,
    val searchQuery: String = ""
)

/** The two tabs of the main screen: the Dashboard of note cards and the Branches tree of folders. */
class HomeViewModel(
    private val notesRepository: NotesRepository,
    private val settingsRepository: SettingsRepository,
    /** Writes run here, so one started just before leaving the app still lands. */
    private val appScope: CoroutineScope
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsRepository.settings

    val allFolders: StateFlow<List<Folder>> = notesRepository.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allNotes: StateFlow<List<Note>> = notesRepository.observeNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * The Dashboard's notes: those of the selected folder, in the chosen order. The database is
     * only asked again when the folder changes — switching the sort mode re-reads nothing.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val notes: StateFlow<List<Note>> = combine(
        _uiState.map { it.selectedFolder?.id }.distinctUntilChanged()
            .flatMapLatest { notesRepository.observeNotesIn(it) },
        settings.map { it.sortMode }.distinctUntilChanged()
    ) { folderNotes, sortMode ->
        folderNotes.sortedWith(sortMode.dashboardOrder())
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * What the search finds across EVERY note — any folder, any kind — with each one's folder
     * path, in the chosen order. Empty while the query is blank: the Dashboard then shows the
     * folder as usual. Worked out off the main thread.
     */
    val searchHits: StateFlow<List<SearchHit>> = combine(
        allNotes,
        allFolders,
        _uiState.map { if (it.isSearchActive) it.searchQuery else "" }.distinctUntilChanged(),
        settings.map { it.sortMode }.distinctUntilChanged()
    ) { notes, folders, query, sortMode ->
        val order = sortMode.dashboardOrder()
        NoteSearch.search(query, notes, folders).sortedWith { a, b -> order.compare(a.note, b.note) }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ── Folder selection and search ──────────────────────────────────────────

    fun selectFolder(folder: Folder?) = _uiState.update { it.copy(selectedFolder = folder) }

    /** The Notes tab pressed again: back to Home, with the search closed and cleared. */
    fun goHome() = _uiState.update { HomeUiState() }

    fun onSearchQueryChanged(query: String) = _uiState.update { it.copy(searchQuery = query) }

    /** Closing the search also clears it, so the list is whole again. */
    fun toggleSearch() = _uiState.update {
        if (it.isSearchActive) it.copy(isSearchActive = false, searchQuery = "") else it.copy(isSearchActive = true)
    }

    fun setSortMode(mode: NoteSortMode) = write("save the sort mode") { settingsRepository.setSortMode(mode) }

    // ── Notes ────────────────────────────────────────────────────────────────

    fun deleteNote(note: Note) = write("delete note ${note.id}") { notesRepository.deleteNote(note) }

    fun renameNote(note: Note, title: String) =
        write("rename note ${note.id}") { notesRepository.renameNote(note.id, title) }

    fun togglePin(noteId: Long) = write("toggle pin of note $noteId") { notesRepository.togglePin(noteId) }

    fun moveNote(noteId: Long, folderId: Long?) =
        write("move note $noteId to folder $folderId") { notesRepository.moveNote(noteId, folderId) }

    fun setPinSize(noteId: Long, size: PinSize) =
        write("resize note $noteId") { notesRepository.setPinSize(noteId, size) }

    fun savePinnedArrangement(order: List<Long>, sizes: Map<Long, PinSize>) =
        write("save the pinned arrangement") { notesRepository.savePinnedArrangement(order, sizes) }

    // ── Folders ──────────────────────────────────────────────────────────────

    fun createFolder(name: String) = write("create folder '$name'") { notesRepository.createFolder(name, parentId = null) }

    /** A tree drag: [folder] into [parentId] (`null` = the top level), saved straight away. */
    fun moveFolder(folder: Folder, parentId: Long?) =
        write("move folder ${folder.id} to $parentId") { notesRepository.moveFolder(folder.id, parentId) }

    fun deleteFolder(folder: Folder) = write("delete folder ${folder.id}") { notesRepository.deleteFolder(folder) }

    fun renameFolder(folder: Folder, name: String) =
        write("rename folder ${folder.id}") { notesRepository.renameFolder(folder.id, name) }

    fun saveAssignModeResult(
        folders: List<Folder>,
        noteSortOrders: Map<Long, Long>,
        noteAssignments: Map<Long, Long?>
    ) = write("save the Assign Mode result") {
        notesRepository.saveAssignModeResult(folders, noteSortOrders, noteAssignments)
    }

    private fun write(what: String, block: suspend () -> Unit) {
        appScope.launchLogged(what) { block() }
    }
}
