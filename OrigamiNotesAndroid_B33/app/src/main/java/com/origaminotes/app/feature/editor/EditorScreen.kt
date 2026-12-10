package com.origaminotes.app.feature.editor

import android.Manifest
import com.mohamedrejeb.richeditor.model.LinkSpan
import com.origaminotes.core.logic.UrlDetector
import android.os.Build
import android.widget.Toast
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.origaminotes.app.ui.common.OxygenDropdownMenu
import com.origaminotes.core.logic.NoteBlocks
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import com.origaminotes.app.feature.editor.blocks.InsertActions
import com.origaminotes.app.feature.editor.blocks.InsertBlockView
import com.origaminotes.app.feature.editor.blocks.InsertKind
import com.origaminotes.app.feature.editor.blocks.LinkPreviewFetcher
import com.origaminotes.app.feature.editor.blocks.MediaFiles
import com.origaminotes.app.feature.editor.blocks.rememberInsertFlow
import com.origaminotes.core.logic.LinkPreviews
import com.origaminotes.core.logic.NoteInserts
import com.origaminotes.core.model.MediaKind
import androidx.compose.foundation.interaction.MutableInteractionSource

import androidx.compose.foundation.clickable

import androidx.compose.foundation.layout.Box

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mohamedrejeb.richeditor.model.RichTextState
import androidx.compose.foundation.background
import com.origaminotes.app.feature.board.BoardEditor
import com.origaminotes.app.ui.common.noteBounds
import com.origaminotes.app.feature.draw.DrawingEditor
import com.origaminotes.app.feature.editor.tasks.TaskCardLinks
import com.origaminotes.core.model.NoteBody
import com.origaminotes.app.feature.editor.tasks.TaskNoteBody
import com.origaminotes.app.ui.common.SelectNoteDialog
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.TaskLayout

/**
 * The note editor. A text or task note gets the writing screen; a Draw or Whiteboard note its own
 * canvas. Which one is only known once an existing note is read — until then, an empty page.
 */
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onNavigateBack: () -> Unit,
    /** Following a link to another note. */
    onOpenNote: (Long) -> Unit
) {
    LaunchedEffect(viewModel) { viewModel.open() }
    DisposableEffect(viewModel) { onDispose { viewModel.close() } }

    // The whole editor is the note's card grown to full screen (see noteBounds).
    Box(Modifier.fillMaxSize().noteBounds(viewModel.linkExcludedNoteId)) {
        when {
            !viewModel.typeKnown -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
            viewModel.noteType.body == NoteBody.DRAWING -> DrawingEditor(viewModel, onNavigateBack)
            viewModel.noteType.body == NoteBody.BOARD -> BoardEditor(viewModel, onNavigateBack, onOpenNote)
            else -> WritingEditor(viewModel, onNavigateBack, onOpenNote)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WritingEditor(
    viewModel: EditorViewModel,
    onNavigateBack: () -> Unit,
    onOpenNote: (Long) -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val noteType = viewModel.noteType
    // Per read of the note, like the editors it holds: see EditorViewModel.generation.
    val textStates = remember(viewModel.generation) { TextBlockStates() }
    // A task card's description, while it has the caret: the link dialogs act on it then.
    var taskDescription by remember { mutableStateOf<RichTextState?>(null) }
    val focusedState = textStates.focused ?: taskDescription

    var showNotePicker by remember { mutableStateOf(false) }
    var showWebLinkDialog by remember { mutableStateOf(false) }
    // A tapped link waiting on its dialog, and a link being edited.
    var pendingLink by remember { mutableStateOf<PendingLink?>(null) }
    var editingLink by remember { mutableStateOf<EditingLink?>(null) }
    // The note picker is choosing a new target for [editingLink], not inserting a link.
    var pickingForEdit by remember { mutableStateOf(false) }

    fun saveNote() {
        val current = textStates.snapshot(viewModel.blocks)
        viewModel.save(current, textStates.plainText(current))
    }

    // Back and the toolbar arrow are not the only ways out: Home, recents, screen off and a
    // process kill all leave without them. ON_STOP is the last callback guaranteed in every case.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) saveNote()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun saveAndLeave() {
        saveNote()
        onNavigateBack()
    }
    BackHandler { saveAndLeave() }

    val focusManager = LocalFocusManager.current
    val uriHandler = LocalUriHandler.current

    val clipboard = LocalClipboardManager.current
    val appContext = LocalContext.current

    /**
     * Android 13+ confirms a copy itself; before that the user would see nothing happen, so a
     * toast says so.
     */
    fun copyToClipboard(text: String) {
        clipboard.setText(AnnotatedString(text))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(appContext, "Note copied", Toast.LENGTH_SHORT).show()
        }
    }

    fun followLink(url: String) {
        saveNote()
        val noteTarget = NoteBlock.noteIdFrom(url)
        if (noteTarget != null) onOpenNote(noteTarget) else uriHandler.openUri(url)
    }

    /** Every tap on a link in the note's text or a task's description comes through here. */
    fun onTextLinkTap(state: RichTextState, url: String) {
        if (settings.confirmLinkOpen) pendingLink = PendingLink(url, state, state.tappedLink)
        else followLink(url)
    }

    fun startEditing(state: RichTextState, link: LinkSpan) {
        editingLink = EditingLink(state, link, link.text, link.url)
    }

    /**
     * The toolbar's web-link button: with the caret on a link it edits that link — the way in when
     * links open without asking — otherwise it adds one.
     */
    fun onWebLinkButton() {
        val state = focusedState ?: return
        val link = state.linkAtCaret
        if (link != null) startEditing(state, link) else showWebLinkDialog = true
    }

    // ── Inserts ─────────────────────────────────────────────────────────────
    val context = LocalContext.current
    // Where the caret was when Insert was opened: a file picker or a dialog takes the focus away.
    var insertAt by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    val linkPreviewDir = remember { LinkPreviewFetcher.folder(context.filesDir) }

    /** [block] goes in at the caret kept in [insertAt] (or at the end), splitting the text there. */
    fun place(block: NoteBlock) {
        val cut = insertAt
        insertAt = null
        val current = textStates.snapshot(viewModel.blocks)
        viewModel.replaceBlocks(NoteInserts.place(current, cut?.first, cut?.second.orEmpty(), cut?.third.orEmpty(), block))
        textStates.focusedId = null
    }

    fun removeInsert(block: NoteBlock) {
        if (block is NoteBlock.LinkCard) block.image?.let { java.io.File(linkPreviewDir, it).delete() }
        viewModel.replaceBlocks(NoteInserts.remove(textStates.snapshot(viewModel.blocks), block.id))
    }

    val insertFlow = rememberInsertFlow(
        onBlock = { block ->
            place(block)
            if (block is NoteBlock.LinkCard) viewModel.fetchLinkPreview(block, linkPreviewDir)
        },
        onCancel = { insertAt = null }
    )

    fun startInsert(kind: InsertKind) {
        insertAt = textStates.splitFocused()
        insertFlow(kind)
    }

    val insertActions = InsertActions(
        onChange = viewModel::updateBlock,
        onRemove = ::removeInsert,
        onOpenUrl = { url -> if (settings.confirmLinkOpen) pendingLink = PendingLink(url) else followLink(url) },
        linkPreviewDir = linkPreviewDir,
        isFetching = { it in viewModel.fetchingLinks }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = { saveAndLeave() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.isPinned = !viewModel.isPinned }) {
                        Icon(
                            if (viewModel.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "Pin",
                            tint = if (viewModel.isPinned) OrigamiAccents.ink else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    NoteMenu(
                        canDelete = viewModel.canDelete,
                        onCopy = {
                            val current = textStates.snapshot(viewModel.blocks)
                            copyToClipboard(NoteBlocks.copyText(viewModel.title, textStates.plainText(current)))
                        },
                        onDelete = {
                            viewModel.delete()
                            onNavigateBack()
                        }
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface // Match editor background
                )
            )
        },
        // A task list has no runs of text to format, so it gets no formatting bar.
        // One stable lambda with the branch *inside* it. Swapping two different composable
        // lambdas here instead left Scaffold's bottomBar subcomposition with unbalanced groups
        // and crashed in IntStack.peek2.
        bottomBar = {
            if (!noteType.holdsTasks) {
                FormattingToolbar(
                    focusedState = focusedState,
                    onLinkNote = { if (focusedState != null) showNotePicker = true },
                    onLinkWeb = ::onWebLinkButton,
                    onInsert = ::startInsert
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                // No bottom padding: the text runs straight into the toolbar, which removes
                // the pale band that used to sit between the note and the bar.
                .padding(start = 16.dp, end = 16.dp, top = 16.dp)
        ) {
            TextField(
                value = viewModel.title,
                onValueChange = { viewModel.title = it },
                placeholder = { Text("Title", style = MaterialTheme.typography.headlineSmall, color = Color.Gray) },
                textStyle = MaterialTheme.typography.headlineSmall,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            // if/else rather than an early `return@Column`: returning out of a @Composable
            // lambda leaves the composer's group stack unbalanced, which is what crashed the
            // content subcomposition with IntStack.peek2 index=-2.
            if (noteType.holdsTasks) {
                TaskNoteBody(
                    tasks = viewModel.blocks.filterIsInstance<NoteBlock.Task>().sortedBy { it.order },
                    onTasksChange = viewModel::setTasks,
                    layout = noteType.taskLayout ?: TaskLayout.CHECKLIST,
                    completedPlacement = settings.completedPlacementFor(noteType),
                    links = TaskCardLinks(
                        onEditorFocus = { taskDescription = it },
                        onLinkNote = { if (focusedState != null) showNotePicker = true },
                        onLinkWeb = ::onWebLinkButton,
                        onLinkTap = ::onTextLinkTap
                    ),
                    modifier = Modifier.weight(1f)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Not before the note is read: an editor built from a stale block would keep
                    // showing it, and saving would then write the stale text back.
                    if (viewModel.isLoaded) {
                        viewModel.blocks.forEach { block ->
                            key(viewModel.generation, block.id) {
                                when (block) {
                                    is NoteBlock.Text -> TextBlockEditor(
                                        block = block,
                                        isOnlyBlock = viewModel.blocks.size == 1,
                                        states = textStates,
                                        // Every link tap funnels through here: ask first unless
                                        // the user opted out.
                                        onLinkTap = ::onTextLinkTap
                                    )
                                    // Tasks only occur in a task-list note, handled above.
                                    is NoteBlock.Task -> Unit
                                    else -> InsertBlockView(block, insertActions)
                                }
                            }
                        }
                    }
                    // Tapping under the last line puts the caret at the end of the note, as Keep does.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { textStates.focusEnd(viewModel.blocks) }
                    )
                }
            }
        }
    }

    if (showNotePicker) {
        val allNotes by viewModel.allNotes.collectAsState()
        SelectNoteDialog(
            notes = allNotes,
            excludeNoteId = viewModel.linkExcludedNoteId,
            onSelect = { target ->
                val editing = editingLink
                if (pickingForEdit && editing != null) {
                    editingLink = editing.copy(url = NoteBlock.linkTo(target.id))
                } else {
                    focusedState?.insertLink(
                        url = NoteBlock.linkTo(target.id),
                        fallbackLabel = target.title.ifBlank { "Untitled" }
                    )
                }
                showNotePicker = false
                pickingForEdit = false
            },
            onDismiss = { showNotePicker = false; pickingForEdit = false }
        )
    }

    // Hidden, not dropped, while the note picker chooses its new target.
    editingLink?.takeIf { !showNotePicker }?.let { editing ->
        val noteId = NoteBlock.noteIdFrom(editing.url)
        val allNotes by viewModel.allNotes.collectAsState()
        EditLinkDialog(
            text = editing.text,
            onTextChange = { editingLink = editing.copy(text = it) },
            url = editing.url,
            onUrlChange = { editingLink = editing.copy(url = it) },
            noteTitle = noteId?.let { id -> allNotes.firstOrNull { it.id == id }?.title.orEmpty() },
            onChangeNote = { pickingForEdit = true; showNotePicker = true },
            onSave = { text, url ->
                editing.state.replaceLink(editing.link, text.trim(), url)
                editingLink = null
            },
            onDismiss = { editingLink = null }
        )
    }

    if (showWebLinkDialog) {
        WebLinkDialog(
            onConfirm = { url ->
                // Bare host reads better in the text than the full URL with scheme.
                focusedState?.insertLink(
                    url = url,
                    fallbackLabel = url.substringAfter("://").removePrefix("www.")
                )
                showWebLinkDialog = false
            },
            onDismiss = { showWebLinkDialog = false }
        )
    }

    pendingLink?.let { pending ->
        val state = pending.state
        val link = pending.link
        ConfirmOpenLinkDialog(
            url = pending.url,
            isNoteLink = NoteBlock.noteIdFrom(pending.url) != null,
            onConfirm = { dontAskAgain ->
                if (dontAskAgain) viewModel.stopConfirmingLinks()
                pendingLink = null
                followLink(pending.url)
            },
            onDismiss = { pendingLink = null },
            onEdit = if (state != null && link != null) {
                { pendingLink = null; startEditing(state, link) }
            } else null,
            onRemove = if (state != null && link != null) {
                {
                    pendingLink = null
                    // A bare address would be linked again at once by the auto-linker: it goes.
                    if (UrlDetector.isBareAddress(link.text)) state.removeTextRange(link.range)
                    else state.unlink(link)
                }
            } else null
        )
    }
}

/**
 * The formatting bar, wired to whichever text block has the caret: it shows the marks under the
 * caret and applies a tap to that block. With no block focused every button is a no-op.
 */
@Composable
internal fun FormattingToolbar(
    focusedState: RichTextState?,
    onLinkNote: () -> Unit,
    onLinkWeb: () -> Unit,
    onInsert: (InsertKind) -> Unit = {}
) {
    val spanStyle = focusedState?.currentSpanStyle
    val formatState = EditorFormatState(
        size = EditorTextSize.entries
            .firstOrNull { spanStyle?.fontSize?.value?.toInt() == it.sp }
            ?: EditorTextSize.NORMAL,
        bold = spanStyle?.fontWeight == FontWeight.Bold,
        italic = spanStyle?.fontStyle == FontStyle.Italic,
        underline = spanStyle?.textDecoration?.contains(TextDecoration.Underline) == true,
        strikethrough = spanStyle?.textDecoration?.contains(TextDecoration.LineThrough) == true,
        textColor = spanStyle?.color?.takeIf { it != Color.Unspecified },
        highlightColor = spanStyle?.background?.takeIf { it != Color.Unspecified }
    )

    /** Picking a colour applies it; picking "None" removes the one under the caret. */
    fun pickColor(picked: Color?, current: Color?, style: (Color) -> SpanStyle) {
        val state = focusedState ?: return
        if (picked != null) state.addSpanStyle(style(picked))
        else current?.let { state.removeSpanStyle(style(it)) }
    }

    EditorToolbar(
        state = formatState,
        onToggleBold = { focusedState?.toggleSpanStyle(SpanStyle(fontWeight = FontWeight.Bold)) },
        onToggleItalic = { focusedState?.toggleSpanStyle(SpanStyle(fontStyle = FontStyle.Italic)) },
        onToggleUnderline = {
            focusedState?.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.Underline))
        },
        onToggleStrikethrough = {
            focusedState?.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
        },
        onPickSize = { size -> focusedState?.toggleSpanStyle(SpanStyle(fontSize = size.sp.sp)) },
        onPickTextColor = { color -> pickColor(color, formatState.textColor) { SpanStyle(color = it) } },
        onPickHighlight = { color -> pickColor(color, formatState.highlightColor) { SpanStyle(background = it) } },
        onLinkNote = onLinkNote,
        onLinkWeb = onLinkWeb,
        onInsert = onInsert
    )
}

/**
 * The note's ⋮ menu in the top bar (B38): Copy, which takes the whole note — inserts too — as
 * plain text, and Delete. Both used to need their own way in; Delete was a bare icon.
 */
@Composable
private fun NoteMenu(canDelete: Boolean, onCopy: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = "Note menu")
        }
        OxygenDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Copy note") },
                leadingIcon = { Icon(Icons.Default.ContentCopy, null, tint = OrigamiAccents.ink) },
                onClick = { open = false; onCopy() }
            )
            if (canDelete) {
                DropdownMenuItem(
                    text = { Text("Delete", color = OrigamiAccents.colors.dangerInk) },
                    leadingIcon = { Icon(Icons.Default.Delete, null, tint = OrigamiAccents.colors.dangerInk) },
                    onClick = { open = false; onDelete() }
                )
            }
        }
    }
}

/** A tapped link waiting on its dialog. [state] and [link] are set for a link in editable text. */
private data class PendingLink(val url: String, val state: RichTextState? = null, val link: LinkSpan? = null)

/** A link being edited: where it is, and the dialog's current text and address. */
private data class EditingLink(val state: RichTextState, val link: LinkSpan, val text: String, val url: String)
