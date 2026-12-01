package com.origaminotes.app.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import com.origaminotes.app.feature.branches.BranchesPane
import com.origaminotes.app.feature.dashboard.NoteGrid
import com.origaminotes.app.feature.dashboard.NoteTypeBubbles
import com.origaminotes.app.feature.dashboard.PinArrangement
import com.origaminotes.app.ui.common.LocalGlassSource
import com.origaminotes.app.ui.common.NewFolderDialog
import com.origaminotes.app.ui.common.SpotlightOverlay
import com.origaminotes.app.ui.theme.IslandLift
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.NoteType
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

/**
 * The main screen: the Dashboard of note cards and the Branches tree of folders, under one top bar
 * and over one floating bar.
 *
 * The tab, an open session and every overlay are kept here, in composition — leaving for a note
 * and coming back starts from the Dashboard, with nothing half-open.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNoteClick: (Long) -> Unit,
    /** A new note of the given kind, to be filed in the given folder (`null` = Home). */
    onAddNote: (NoteType, folderId: Long?) -> Unit,
    onSettingsClick: () -> Unit
) {
    var tab by remember { mutableStateOf(HomeTab.DASHBOARD) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showTypeBubbles by remember { mutableStateOf(false) }
    val assign = remember { AssignSession() }
    val arrange = remember { ArrangeSession() }
    val overlays = remember { HomeOverlayState() }
    // What the glass on this screen — the island, the bubbles, the long-press ring — blurs.
    val glassSource = remember { HazeState() }
    val allFolders by viewModel.allFolders.collectAsState()

    // A new note goes into the folder the Dashboard is showing.
    fun addNote(type: NoteType) = onAddNote(type, viewModel.uiState.value.selectedFolder?.id)

    // Back leaves the arrangement the way Cancel does, rather than leaving the app; and it closes
    // the create bubbles before it closes anything else.
    BackHandler(enabled = arrange.isActive) { arrange.end() }
    BackHandler(enabled = showTypeBubbles) { showTypeBubbles = false }

    if (showNewFolderDialog) {
        NewFolderDialog(
            onConfirm = { name ->
                viewModel.createFolder(name)
                showNewFolderDialog = false
            },
            onDismiss = { showNewFolderDialog = false }
        )
    }

    CompositionLocalProvider(LocalGlassSource provides glassSource) {
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            // The whole page is the glass's backdrop: the cards scroll under the island.
            modifier = Modifier.haze(glassSource),
            topBar = {
                val uiState by viewModel.uiState.collectAsState()
                val settings by viewModel.settings.collectAsState()
                HomeTopBar(
                    folders = allFolders,
                    selectedFolder = uiState.selectedFolder,
                    onFolderSelect = viewModel::selectFolder,
                    searchQuery = uiState.searchQuery,
                    isSearchActive = uiState.isSearchActive,
                    onSearchToggle = viewModel::toggleSearch,
                    onSearchQueryChanged = viewModel::onSearchQueryChanged,
                    tab = tab,
                    sortMode = settings.sortMode,
                    onSortModeChange = viewModel::setSortMode,
                    onSettingsClick = onSettingsClick
                )
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { paddingValues ->
            Box(modifier = Modifier.padding(paddingValues).fillMaxSize().padding(horizontal = 16.dp)) {
                when (tab) {
                    HomeTab.DASHBOARD -> DashboardTab(viewModel, arrange, overlays, onNoteClick)
                    HomeTab.BRANCHES -> BranchesTab(
                        viewModel = viewModel,
                        assign = assign,
                        overlays = overlays,
                        onNoteClick = onNoteClick,
                        onOpenFolder = { folder ->
                            viewModel.selectFolder(folder)
                            tab = HomeTab.DASHBOARD
                        }
                    )
                }
            }
        }

        // The scrim behind the bubbles, declared before the island so the island and the bubbles
        // stay above it, sharp and tappable.
        if (showTypeBubbles) {
            SpotlightOverlay(cardBounds = Rect.Zero, onDismiss = { showTypeBubbles = false })
        }
        HomeOverlayScrim(overlays, arrange)

        // The island, floating `space-6` above the bottom edge.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = IslandLift, start = 16.dp, end = 16.dp)
                // Under an open long-press menu the island shows but does not answer.
                .then(if (overlays.menuOpen(arrange)) Modifier.blockTouches() else Modifier),
            contentAlignment = Alignment.Center
        ) {
            when {
                arrange.isActive -> AcceptCancelBar(
                    onAccept = {
                        viewModel.savePinnedArrangement(arrange.order.orEmpty(), arrange.sizes.toMap())
                        arrange.end()
                    },
                    onCancel = arrange::end
                )
                assign.isActive -> AcceptCancelBar(
                    onAccept = {
                        viewModel.saveAssignModeResult(
                            assign.folders,
                            assign.sortOrdersToSave(),
                            assign.noteAssignments.toMap()
                        )
                        assign.end()
                    },
                    onCancel = assign::end
                )
                else -> IslandBottomBar(
                    tab = tab,
                    onTabSelected = { tab = it },
                    onAddClick = {
                        if (tab == HomeTab.BRANCHES) showNewFolderDialog = true else addNote(NoteType.DEFAULT)
                    },
                    onAddLongPress = { if (tab == HomeTab.DASHBOARD) showTypeBubbles = true }
                )
            }
        }

        // Rendered at screen level, like the radial menus: a child placed outside its parent's
        // bounds is not reliably hit-tested, and inside the island bar these would sit above it.
        if (showTypeBubbles) {
            NoteTypeBubbles(
                onPick = { type ->
                    showTypeBubbles = false
                    addNote(type)
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    // Clears the island, with a 14dp gap.
                    .padding(bottom = IslandLift + IslandHeight + 14.dp)
            )
        }

        HomeOverlays(overlays, arrange, viewModel, allFolders)
    }
    }
}

@Composable
private fun DashboardTab(
    viewModel: HomeViewModel,
    arrange: ArrangeSession,
    overlays: HomeOverlayState,
    onNoteClick: (Long) -> Unit
) {
    val notes by viewModel.notes.collectAsState()
    val settings by viewModel.settings.collectAsState()

    NoteGrid(
        notes = notes,
        onNoteClick = onNoteClick,
        onContextMenu = { note, anchor, bounds ->
            overlays.openContextMenu(ContextTarget.DashNote(note, anchor, bounds))
        },
        previewItems = settings.listPreviewItems,
        taskPlacement = settings.completedTaskPlacement,
        listPlacement = settings.completedListPlacement,
        arrangement = arrange.order?.let { order ->
            PinArrangement(
                order = order,
                sizes = arrange.sizes,
                onOrderChange = { arrange.order = it },
                onPickSize = { note, bounds -> arrange.sizeTarget = note to bounds }
            )
        }
    )
}

@Composable
private fun BranchesTab(
    viewModel: HomeViewModel,
    assign: AssignSession,
    overlays: HomeOverlayState,
    onNoteClick: (Long) -> Unit,
    onOpenFolder: (Folder) -> Unit
) {
    val allFolders by viewModel.allFolders.collectAsState()
    val allNotes by viewModel.allNotes.collectAsState()

    BranchesPane(
        folders = if (assign.isActive) assign.folders else allFolders,
        notes = allNotes,
        isAssignMode = assign.isActive,
        onEnterAssignMode = { assign.start(allFolders) },
        onFolderClick = onOpenFolder,
        onNoteClick = onNoteClick,
        onContextFolder = { folder, anchor, bounds ->
            overlays.openContextMenu(ContextTarget.TreeFolder(folder, anchor, bounds))
        },
        onContextNote = { note, anchor, bounds ->
            overlays.openContextMenu(ContextTarget.TreeNote(note, anchor, bounds))
        },
        noteAssignments = assign.noteAssignments,
        onFoldersChange = { assign.folders = it },
        onNoteAssign = { noteId, folderId -> assign.noteAssignments[noteId] = folderId },
        onNoteSortOrdersChange = { assign.noteSortOrders.putAll(it) }
    )
}

/** Swallows every touch before the children see it. */
private fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}
