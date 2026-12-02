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
import com.origaminotes.app.feature.dashboard.SearchResults
import com.origaminotes.app.ui.common.NewFolderDialog
import com.origaminotes.app.ui.common.SpotlightOverlay
import com.origaminotes.app.ui.theme.IslandLift
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.NoteType
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.origaminotes.app.ui.theme.OrigamiMotion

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
    val arrange = remember { ArrangeSession() }
    val overlays = remember { HomeOverlayState() }
    // The island slides away while the content scrolls toward its end and returns on the first
    // scroll back (`spring-spatial`). Never during a session: Cancel / Accept must stay in reach.
    var islandHidden by remember { mutableStateOf(false) }
    val islandScroll = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y < -1f) islandHidden = true else if (consumed.y > 1f) islandHidden = false
                return Offset.Zero
            }
        }
    }
    val motion = OrigamiMotion
    val sessionOpen = arrange.isActive
    LaunchedEffect(tab, sessionOpen, showTypeBubbles) { islandHidden = false }
    val islandDrop by animateDpAsState(
        if (islandHidden && !sessionOpen && !showTypeBubbles) IslandLift + IslandHeight + 16.dp else 0.dp,
        OrigamiMotion.spatial(),
        label = "islandDrop"
    )
    val allFolders by viewModel.allFolders.collectAsState()
    // Bumped when the Notes tab is pressed while it is already open: the grid goes to its top.
    var scrollToTop by remember { mutableStateOf(0) }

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

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                val uiState by viewModel.uiState.collectAsState()
                val settings by viewModel.settings.collectAsState()
                HomeTopBar(
                    folders = allFolders,
                    selectedFolder = uiState.selectedFolder,
                    onFolderSelect = viewModel::selectFolder,
                    searchQuery = uiState.searchQuery,
                    isSearchActive = uiState.isSearchActive,
                    onSearchToggle = {
                        // Results are shown on the Dashboard, so opening the search goes there.
                        if (!uiState.isSearchActive) tab = HomeTab.DASHBOARD
                        viewModel.toggleSearch()
                    },
                    onSearchQueryChanged = viewModel::onSearchQueryChanged,
                    tab = tab,
                    sortMode = settings.sortMode,
                    onSortModeChange = viewModel::setSortMode,
                    onSettingsClick = onSettingsClick,
                    onFolderLongPress = { folder, anchor, bounds ->
                        overlays.openContextMenu(ContextTarget.TreeFolder(folder, anchor, bounds))
                    }
                )
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .nestedScroll(islandScroll)
            ) {
                // Notes and Branches sit side by side: switching slides from one to the other.
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        val towards = if (targetState.ordinal > initialState.ordinal) 1 else -1
                        if (motion.reduce) fadeIn(motion.effects()) togetherWith fadeOut(motion.effects())
                        else (slideInHorizontally(motion.spatial()) { it * towards } + fadeIn(motion.effects())) togetherWith
                            (slideOutHorizontally(motion.spatial()) { -it * towards } + fadeOut(motion.effects()))
                    },
                    label = "homeTab"
                ) { shown ->
                    when (shown) {
                        HomeTab.DASHBOARD -> DashboardTab(viewModel, arrange, overlays, onNoteClick, scrollToTop)
                        HomeTab.BRANCHES -> BranchesTab(
                            viewModel = viewModel,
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
                .offset(y = islandDrop)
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
                else -> IslandBottomBar(
                    tab = tab,
                    bubblesOpen = showTypeBubbles,
                    onTabSelected = { picked ->
                        // A second press on the open Notes tab: back to Home, at the top, search closed.
                        if (picked == HomeTab.DASHBOARD && tab == HomeTab.DASHBOARD && !arrange.isActive) {
                            viewModel.goHome()
                            scrollToTop++
                        }
                        tab = picked
                    },
                    onAddClick = {
                        // While the type bubbles are up the disc shows ×: a tap closes them.
                        when {
                            showTypeBubbles -> showTypeBubbles = false
                            tab == HomeTab.BRANCHES -> showNewFolderDialog = true
                            else -> addNote(NoteType.DEFAULT)
                        }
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

@Composable
private fun DashboardTab(
    viewModel: HomeViewModel,
    arrange: ArrangeSession,
    overlays: HomeOverlayState,
    onNoteClick: (Long) -> Unit,
    scrollToTop: Int
) {
    val notes by viewModel.notes.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val hits by viewModel.searchHits.collectAsState()

    // A search covers every note in the app, so it replaces the folder's grid while it has words.
    if (uiState.isSearchActive && uiState.searchQuery.isNotBlank() && !arrange.isActive) {
        SearchResults(
            hits = hits,
            onNoteClick = onNoteClick,
            onContextMenu = { note, anchor, bounds ->
                overlays.openContextMenu(ContextTarget.DashNote(note, anchor, bounds))
            },
            previewItems = settings.listPreviewItems,
            taskPlacement = settings.completedTaskPlacement,
            listPlacement = settings.completedListPlacement
        )
        return
    }

    NoteGrid(
        scrollToTop = scrollToTop,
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
    overlays: HomeOverlayState,
    onNoteClick: (Long) -> Unit,
    onOpenFolder: (Folder) -> Unit
) {
    val allFolders by viewModel.allFolders.collectAsState()
    val allNotes by viewModel.allNotes.collectAsState()

    BranchesPane(
        folders = allFolders,
        notes = allNotes,
        onFolderClick = onOpenFolder,
        onNoteClick = onNoteClick,
        onContextFolder = { folder, anchor, bounds ->
            overlays.openContextMenu(ContextTarget.TreeFolder(folder, anchor, bounds))
        },
        onContextNote = { note, anchor, bounds ->
            overlays.openContextMenu(ContextTarget.TreeNote(note, anchor, bounds))
        },
        onArrange = viewModel::arrangeTree,
        onDragStarted = overlays::closeContextMenu
    )
}

/** Swallows every touch before the children see it. */
private fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}
