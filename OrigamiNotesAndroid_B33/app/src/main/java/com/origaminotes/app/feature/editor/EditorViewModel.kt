package com.origaminotes.app.feature.editor

import kotlinx.coroutines.withContext
import com.origaminotes.core.logic.NoteHtml
import com.origaminotes.core.logic.Markdown
import com.origaminotes.app.ui.common.launchReported
import com.origaminotes.app.files.DeviceFiles
import com.origaminotes.app.files.CreateFile
import com.origaminotes.app.R
import android.net.Uri
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.origaminotes.app.feature.editor.blocks.LinkPreviewFetcher
import com.origaminotes.app.navigation.Routes
import com.origaminotes.app.ui.common.launchLogged
import com.origaminotes.core.data.AppSettings
import com.origaminotes.core.data.NotesRepository
import com.origaminotes.core.data.SettingsRepository
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.NoteType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * One note open in the editor: what is on screen, and how it gets to and from the database.
 *
 * The screen owns only what is purely visual — the live rich-text states, which dialog is up. It
 * hands a snapshot of the body to [save]; everything about *when* that becomes an insert, an
 * update or nothing at all is decided here.
 */
class EditorViewModel(
    savedStateHandle: SavedStateHandle,
    private val notes: NotesRepository,
    private val settingsRepository: SettingsRepository,
    /**
     * Saves run here, not in viewModelScope: Back saves and leaves in the same breath, and a save
     * tied to the screen would be cancelled by the very exit that asked for it.
     */
    private val appScope: CoroutineScope
) : ViewModel() {

    /** The note this screen was opened for; `null` for a new one. */
    private val noteId: Long? = savedStateHandle.get<Long>(Routes.ARG_NOTE_ID)?.takeIf { it != Routes.NO_ID }

    /** Where a new note is filed: the folder the Dashboard was showing. */
    private val newNoteFolderId: Long? =
        savedStateHandle.get<Long>(Routes.ARG_FOLDER_ID)?.takeIf { it != Routes.NO_ID }

    /** Only a new note takes its kind from the route; an existing one carries its own. */
    var noteType by mutableStateOf(NoteType.fromName(savedStateHandle[Routes.ARG_TYPE]))
        private set

    var title by mutableStateOf("")
    var isPinned by mutableStateOf(false)

    /** The body. Text blocks hold the HTML they were loaded with; the live text is the screen's. */
    val blocks = mutableStateListOf<NoteBlock>()

    /**
     * A Draw or Whiteboard note's body as stored: its own JSON, not note blocks. The canvas screen
     * decodes it once per [generation] and hands the whole thing back to [saveCanvas].
     */
    var canvasJson by mutableStateOf<String?>(null)
        private set

    /**
     * Whether [noteType] is the note's real kind yet. An existing note's kind is only known once it
     * is read; until then the screen draws nothing rather than guessing the wrong editor.
     */
    var typeKnown by mutableStateOf(noteId == null)
        private set

    /** False while the note is being read. Nothing is drawn from [blocks], or saved, until then. */
    var isLoaded by mutableStateOf(false)
        private set

    /**
     * Counts the reads of the note. The screen builds its text editors anew for each one: an
     * editor keeps the text it was created with, so one left over from before a re-read would go
     * on showing the old text — and saving would write that old text back.
     */
    var generation by mutableIntStateOf(0)
        private set

    /** Whether there is a stored note to delete. A new note is discarded by leaving it empty. */
    val canDelete: Boolean get() = noteId != null

    /** The note being edited, left out of the link picker — a note linking to itself is never useful. */
    val linkExcludedNoteId: Long? get() = noteId

    val settings: StateFlow<AppSettings> = settingsRepository.settings

    /** Every note, for the link picker. Only observed while the picker is open. */
    val allNotes: StateFlow<List<Note>> = notes.observeNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** The note as last read or written — what [save] compares against to see if anything changed. */
    private var stored: Note? = null

    /** Guards the window between asking for an insert and being told the new id. */
    private var isCreating = false
    private var pendingSave: Job? = null

    init {
        if (noteId == null) {
            // A new task list or canvas starts empty; the first text block belongs to text notes only.
            if (!noteType.holdsTasks && !noteType.holdsCanvas) blocks.add(NoteBlock.Text())
            isLoaded = true
        }
    }

    /**
     * Reads the note from the database. Called every time the screen comes up — also when
     * returning from a linked note or after a rotation — so the editor never shows a copy that
     * something else has since changed.
     */
    suspend fun open() {
        // A save from the screen's previous life (rotation, Back from a linked note) lands first.
        pendingSave?.join()
        val id = noteId ?: stored?.id
        if (id == null) {
            isLoaded = true
            return
        }
        val note = notes.getNote(id)
        if (note != null) {
            // Stamp the same instant locally and in the DB: save() writes `stored` back whole,
            // so a stale copy here would undo the persisted stamp.
            val openedAt = System.currentTimeMillis()
            stored = note.copy(lastOpenedAt = openedAt)
            title = note.title
            isPinned = note.isPinned
            noteType = NoteType.of(note)
            blocks.clear()
            if (noteType.holdsCanvas) canvasJson = note.blocks
            else blocks.addAll(NoteBlocks.decode(note.blocks, note.content))
            generation++
            write("stamp lastOpenedAt of note $id") { notes.markNoteOpened(id, openedAt) }
        } else {
            // The note is gone (deleted behind a link, or while this screen waited on the back
            // stack). Start blank: what is typed from here becomes a new note.
            stored = null
            title = ""
            isPinned = false
            blocks.clear()
            canvasJson = null
            if (!noteType.holdsTasks && !noteType.holdsCanvas) blocks.add(NoteBlock.Text())
            generation++
        }
        typeKnown = true
        isLoaded = true
    }

    /**
     * The screen left: whatever it shows next time must be read again first. A new note nothing
     * was ever saved of has nothing to read, and stays as it is.
     */
    fun close() {
        if (noteId != null || stored != null || isCreating) isLoaded = false
    }

    /** Task edits are committed straight into [blocks]; there is no live state to pull later. */
    fun setTasks(tasks: List<NoteBlock.Task>) {
        blocks.clear()
        // Renumbered from the list the view handed back, so order always matches what is on screen.
        blocks.addAll(tasks.mapIndexed { i, task -> task.copy(order = i) })
    }

    /**
     * The body after an insert went in or came out: [next] is built by the screen from its live
     * text (see NoteInserts), so it replaces the blocks whole.
     */
    fun replaceBlocks(next: List<NoteBlock>) {
        blocks.clear()
        blocks.addAll(next)
    }

    /** An insert edited in place (a quote's text, a table cell). */
    fun updateBlock(block: NoteBlock) {
        val at = blocks.indexOfFirst { it.id == block.id }
        if (at >= 0) blocks[at] = block
    }

    /** Link cards whose preview is still being fetched: they show that they are loading. */
    val fetchingLinks = mutableStateListOf<String>()

    /**
     * Fetches [card]'s preview once — its title and picture — into [dir]. Runs on past the
     * screen: if the note was closed meanwhile, the card is patched into the stored note.
     */
    fun fetchLinkPreview(card: NoteBlock.LinkCard, dir: java.io.File) {
        fetchingLinks.add(card.id)
        appScope.launchLogged("fetch link preview", Dispatchers.Main.immediate) {
            try {
                val done = LinkPreviewFetcher.fetch(card, dir) ?: return@launchLogged
                updateBlock(done)
                (stored?.id ?: noteId)?.let { id -> notes.patchBlock(id, done) }
            } finally {
                fetchingLinks.remove(card.id)
            }
        }
    }

    /**
     * Persists the note as the screen has it now: [currentBlocks] with the editors' live HTML, and
     * [plainText] as the mirror for search and previews.
     *
     * Safe to call any number of times — Back, the toolbar arrow and ON_STOP all do. An empty note
     * is never created, an unchanged one is never rewritten (opening a note and backing out must
     * not bump "Last Changed"), and only the first save of a new note inserts.
     */
    fun save(currentBlocks: List<NoteBlock>, plainText: String) =
        persist(NoteBlocks.encode(currentBlocks), plainText, hasContent = plainText.isNotBlank())

    /**
     * Persists a Draw or Whiteboard note: [json] is its whole canvas, [plainText] the words on it
     * (none for a drawing). [hasContent] says whether anything was drawn — a drawing has no text to
     * tell an empty note by.
     */
    fun saveCanvas(json: String, plainText: String, hasContent: Boolean) {
        canvasJson = json
        persist(json, plainText, hasContent)
    }

    private fun persist(json: String, plainText: String, hasContent: Boolean) {
        if (!isLoaded) return
        if (title.isBlank() && !hasContent) return
        val existing = stored

        if (existing == null) {
            if (isCreating) return
            isCreating = true
            val note = Note(
                title = title, content = plainText, blocks = json,
                type = noteType.name, folderId = newNoteFolderId, isPinned = isPinned
            )
            pendingSave = write("insert note") {
                try {
                    stored = notes.insertNote(note)
                } finally {
                    isCreating = false
                }
            }
        } else {
            val updated = existing.copy(title = title, content = plainText, blocks = json, isPinned = isPinned)
            if (updated == existing) return
            stored = updated
            pendingSave = write("update note ${existing.id}") {
                try {
                    notes.saveNote(updated)
                } catch (e: Exception) {
                    // Not saved after all: the next save must see the change again and retry.
                    if (stored === updated) stored = existing
                    throw e
                }
            }
        }
    }

    /** The note as stored, once a save under way has landed; `null` when nothing is stored yet. */
    suspend fun storedNote(): Note? = withContext(Dispatchers.Main.immediate) {
        pendingSave?.join()
        stored
    }

    /** Writes the note to [uri] as [format]. Runs on past the screen, like a save. */
    fun exportTo(app: Context, uri: Uri, format: ExportFormat) = appScope.launchReported(app, "export the note") {
        val note = storedNote() ?: error("The note is not stored")
        var missing = 0
        CreateFile.write(app, uri) { out ->
            when (format) {
                ExportFormat.OAF -> {
                    val files = DeviceFiles(app, settingsRepository.current())
                    missing = (notes.exportNote(note.id, out, files, app.getString(R.string.app_version)) ?: error("The note is gone")).missingMedia
                }
                ExportFormat.MARKDOWN -> {
                    val body = Markdown.of(NoteHtml.withoutNoteLinks(NoteBlocks.decode(note.blocks, note.content)))
                    val title = if (note.title.isBlank()) "" else Markdown.of(listOf(NoteBlock.Text(html = "<h1>${Markdown.escapeHtml(note.title)}</h1>"))) + "\n"
                    out.write((title + body).toByteArray())
                }
                ExportFormat.PNG -> out.write(DeviceFiles.png(app, note) ?: error("The canvas is empty"))
                // Printed instead: the system saves that file.
                ExportFormat.PDF -> Unit
            }
        }
        if (missing == 0) "Note exported" else "Note exported without $missing missing file(s)"
    }

    fun delete() {
        val note = stored ?: return
        write("delete note ${note.id}") { notes.deleteNote(note) }
    }

    /** "Don't ask again" on the link confirmation. Reversible from Settings. */
    fun stopConfirmingLinks() = write("save the link setting") { settingsRepository.setConfirmLinkOpen(false) }

    // On the main thread, like the screen: `stored` and `isCreating` are plain fields.
    private fun write(what: String, block: suspend () -> Unit): Job =
        appScope.launchLogged(what, Dispatchers.Main.immediate) { block() }
}
