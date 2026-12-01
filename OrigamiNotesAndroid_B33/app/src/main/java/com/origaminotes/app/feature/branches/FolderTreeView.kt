package com.origaminotes.app.feature.branches

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.vector.ImageVector
import com.origaminotes.app.ui.common.Elevation
import com.origaminotes.app.ui.common.Fill
import com.origaminotes.app.ui.common.pane
import com.origaminotes.app.ui.theme.OrigamiMotion
import com.origaminotes.core.logic.TreeMove
import kotlin.math.roundToInt
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.ui.common.icon
import com.origaminotes.app.ui.common.rectInRoot
import com.origaminotes.app.ui.theme.BottomBarInset
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteType

private sealed class RootTreeItem {
    data class FolderRoot(val folder: Folder) : RootTreeItem()
    data class NoteRoot(val note: Note) : RootTreeItem()
    val sortKey: Long get() = when (this) {
        is FolderRoot -> folder.sortOrder.toLong()
        is NoteRoot -> note.sortOrder
    }
}

/** What a tree drag can land on: a folder, or the top level. */
private sealed interface TreeDrop {
    data object Top : TreeDrop
    data class Into(val folderId: Long) : TreeDrop
}

/**
 * A row dragged to a new folder outside Assign Mode: what is held, where the finger is, and what
 * it would land on. The rules of what may land where are [TreeMove]'s; this only tracks the drag.
 */
@Stable
private class TreeDragState {
    var folder by mutableStateOf<Folder?>(null)
    var note by mutableStateOf<Note?>(null)
    var finger by mutableStateOf(Offset.Zero)
    var target by mutableStateOf<TreeDrop?>(null)

    /** Folder rows on screen, in root coordinates; and the "Top level" strip while it shows. */
    val folderRows = mutableMapOf<Long, Rect>()
    var topZone = Rect.Zero

    val active: Boolean get() = folder != null || note != null
    val label: String get() = folder?.name ?: note?.title?.ifBlank { "(Untitled)" }.orEmpty()

    fun start(folder: Folder?, note: Note?, at: Offset) {
        this.folder = folder
        this.note = note
        finger = at
        target = null
    }

    fun retarget(folders: List<Folder>) {
        fun allowed(targetId: Long?): Boolean = folder?.let { TreeMove.canMoveFolder(it.id, targetId, folders) }
            ?: note?.let { TreeMove.canMoveNote(it.folderId, targetId, folders) } ?: false
        target = when {
            topZone.contains(finger) -> TreeDrop.Top.takeIf { allowed(null) }
            else -> folderRows.entries.firstOrNull { it.value.contains(finger) }?.key
                ?.takeIf { allowed(it) }?.let { TreeDrop.Into(it) }
        }
    }

    fun end() {
        folder = null
        note = null
        target = null
    }
}

/**
 * The Branches tree: every folder with its sub-folders and notes, and the notes that are in no
 * folder, in the order arranged in Assign Mode. Tap a folder to open it on the Dashboard, tap its
 * chevron to unfold it here.
 *
 * Long-press a row for its radial menu; keep holding and move, and the row comes off the tree:
 * drop it on a folder to move it inside, or on "Top level". The move is saved at once — no Assign
 * Mode, no Accept. Near the top or bottom edge the tree scrolls.
 */
@Composable
internal fun FolderTreeView(
    folders: List<Folder>,
    notes: List<Note>,
    onFolderClick: (Folder) -> Unit,
    onNoteClick: (Long) -> Unit,
    onLongPress: (folder: Folder, anchor: Offset, bounds: Rect) -> Unit,
    onNoteLongPress: (note: Note, anchor: Offset, bounds: Rect) -> Unit,
    onMoveFolder: (folder: Folder, parentId: Long?) -> Unit,
    onMoveNote: (note: Note, folderId: Long?) -> Unit,
    /** A long press turned into a drag: whatever the long press opened should close. */
    onDragStarted: () -> Unit
) {
    val rootItems = remember(folders, notes) {
        // Folders and root notes share one order (see Assign Mode); folders first on a tie.
        (folders.filter { it.parentId == null }.map { RootTreeItem.FolderRoot(it) } +
            notes.filter { it.folderId == null }.map { RootTreeItem.NoteRoot(it) })
            .sortedBy { it.sortKey }
    }
    val drag = remember { TreeDragState() }
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val currentFolders by rememberUpdatedState(folders)
    var viewport by remember { mutableStateOf(Rect.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }

    val callbacks = TreeDragCallbacks(
        drag = drag,
        folders = { currentFolders },
        onStarted = onDragStarted,
        onDrop = {
            when (val target = drag.target) {
                null -> Unit
                else -> {
                    val parentId = (target as? TreeDrop.Into)?.folderId
                    drag.folder?.let { onMoveFolder(it, parentId) }
                    drag.note?.let { onMoveNote(it, parentId) }
                }
            }
            drag.end()
        }
    )

    // Near the top or bottom edge a held row scrolls the tree.
    LaunchedEffect(drag.active) {
        val edge = with(density) { 64.dp.toPx() }
        val step = with(density) { 10.dp.toPx() }
        val bar = with(density) { BottomBarInset.toPx() }
        while (drag.active) {
            val y = drag.finger.y
            val top = viewport.top
            val bottom = viewport.bottom - bar
            val speed = when {
                y < top + edge -> -((top + edge - y) / edge).coerceIn(0f, 1f) * step
                y > bottom - edge -> ((y - (bottom - edge)) / edge).coerceIn(0f, 1f) * step
                else -> 0f
            }
            if (speed != 0f && scroll.scrollBy(speed) != 0f) drag.retarget(currentFolders)
            withFrameNanos { }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned {
                viewport = it.rectInRoot()
                origin = it.positionInRoot()
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scroll)
        ) {
            if (rootItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No folders yet.\nTap + to create one.",
                        color = TreeTextMuted,
                        style = OxygenType.body,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                rootItems.forEach { item ->
                    when (item) {
                        is RootTreeItem.FolderRoot -> FolderTreeItem(
                            folder = item.folder,
                            allFolders = folders,
                            allNotes = notes,
                            onFolderClick = onFolderClick,
                            onNoteClick = onNoteClick,
                            onLongPress = onLongPress,
                            onNoteLongPress = onNoteLongPress,
                            callbacks = callbacks
                        )
                        is RootTreeItem.NoteRoot -> NoteTreeItem(
                            note = item.note,
                            onClick = { onNoteClick(item.note.id) },
                            onLongPress = onNoteLongPress,
                            callbacks = callbacks
                        )
                    }
                }
                // Keeps the last folder/note reachable above the floating island bar.
                Spacer(Modifier.height(BottomBarInset))
            }
        }

        if (drag.active) {
            TopLevelZone(
                highlighted = drag.target == TreeDrop.Top,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .onGloballyPositioned { drag.topZone = it.rectInRoot() }
            )
            // The held row follows the finger: a small solid chip, lifted to `elev-2`.
            DragChip(
                icon = if (drag.folder != null) Icons.Default.Folder else drag.note?.let { NoteType.of(it).icon } ?: Icons.Default.Folder,
                label = drag.label,
                modifier = Modifier.offset {
                    IntOffset(
                        (drag.finger.x - origin.x - 24.dp.toPx()).roundToInt(),
                        (drag.finger.y - origin.y - 56.dp.toPx()).roundToInt()
                    )
                }
            )
        } else {
            drag.topZone = Rect.Zero
        }
    }
}

/** What a row needs to start, follow and finish a drag. */
private class TreeDragCallbacks(
    val drag: TreeDragState,
    val folders: () -> List<Folder>,
    val onStarted: () -> Unit,
    val onDrop: () -> Unit
)

/**
 * Long press → [onLongPress] (the radial menu, as before). Keep holding and move past the touch
 * slop → the menu closes and the row is dragged; let go over a target to move it there.
 */
@Composable
private fun Modifier.dragToMove(
    callbacks: TreeDragCallbacks,
    folder: Folder?,
    note: Note?,
    bounds: () -> Rect,
    onLongPress: () -> Unit
): Modifier {
    val haptics = LocalHapticFeedback.current
    val currentFolder by rememberUpdatedState(folder)
    val currentNote by rememberUpdatedState(note)
    val currentLongPress by rememberUpdatedState(onLongPress)
    return pointerInput(callbacks) {
        val slop = viewConfiguration.touchSlop
        var start = Offset.Zero
        var travel = Offset.Zero
        var dragging = false
        detectDragGesturesAfterLongPress(
            onDragStart = { local ->
                start = bounds().topLeft + local
                travel = Offset.Zero
                dragging = false
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                currentLongPress()
            },
            onDrag = { change, amount ->
                change.consume()
                travel += amount
                val d = callbacks.drag
                if (!dragging && travel.getDistance() > slop) {
                    dragging = true
                    callbacks.onStarted()
                    d.start(currentFolder, currentNote, start + travel)
                }
                if (dragging) {
                    d.finger = start + travel
                    d.retarget(callbacks.folders())
                }
            },
            onDragEnd = { if (dragging) callbacks.onDrop() },
            onDragCancel = { if (dragging) callbacks.drag.end() }
        )
    }
}

/** The strip a row is dropped on to leave its folder for the top level. */
@Composable
private fun TopLevelZone(highlighted: Boolean, modifier: Modifier = Modifier) {
    val c = OrigamiAccents.colors
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .pane(if (highlighted) c.accentSoft else Fill.surface, shape)
            .border(1.5.dp, if (highlighted) c.accentInk else c.line, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.VerticalAlignTop, contentDescription = null, tint = c.accentInk, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text("Top level", color = c.ink, style = OxygenType.label)
    }
}

@Composable
private fun DragChip(icon: ImageVector, label: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .pane(Fill.surface, shape, Elevation.Two)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = OrigamiAccents.ink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = OrigamiAccents.colors.ink, style = OxygenType.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A folder row that a held row would land in: `accent-soft` with an `accent-ink` outline. */
@Composable
private fun Modifier.dropHighlight(on: Boolean): Modifier {
    if (!on) return this
    val shape = RoundedCornerShape(12.dp)
    return background(OrigamiAccents.colors.accentSoft, shape).border(1.5.dp, OrigamiAccents.colors.accentInk, shape)
}

/** A folder row and, unfolded, everything in it — sub-folders first, then its notes. Recursive. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderTreeItem(
    folder: Folder,
    allFolders: List<Folder>,
    allNotes: List<Note>,
    onFolderClick: (Folder) -> Unit,
    onNoteClick: (Long) -> Unit,
    onLongPress: (folder: Folder, anchor: Offset, bounds: Rect) -> Unit,
    onNoteLongPress: (note: Note, anchor: Offset, bounds: Rect) -> Unit,
    callbacks: TreeDragCallbacks
) {
    val children = remember(allFolders, folder.id) {
        allFolders.filter { it.parentId == folder.id }.sortedBy { it.sortOrder }
    }
    val folderNotes = remember(allNotes, folder.id) {
        allNotes.filter { it.folderId == folder.id }
    }
    val hasContent = children.isNotEmpty() || folderNotes.isNotEmpty()

    var expanded by remember { mutableStateOf(false) }
    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = OrigamiMotion.spatial(),
        label = "chevron"
    )
    var rowBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

    Column(modifier = Modifier.fillMaxWidth()) {
        val drag = callbacks.drag
        DisposableEffect(folder.id) { onDispose { drag.folderRows.remove(folder.id) } }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned {
                    rowBoundsInRoot = it.rectInRoot()
                    drag.folderRows[folder.id] = rowBoundsInRoot
                }
                .dropHighlight(drag.target == TreeDrop.Into(folder.id))
                .dragToMove(callbacks, folder, null, { rowBoundsInRoot }) {
                    onLongPress(folder, rowBoundsInRoot.center, rowBoundsInRoot)
                }
                // The long press is the drag's; here it only stops the tap.
                .combinedClickable(onClick = { onFolderClick(folder) }, onLongClick = {})
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .padding(horizontal = 4.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = { if (hasContent) expanded = !expanded }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (hasContent) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = TreeTextMuted,
                        modifier = Modifier.size(30.dp).rotate(chevronAngle)
                    )
                }
            }
            Icon(
                imageVector = if (expanded && hasContent) Icons.Default.FolderOpen else Icons.Default.Folder,
                contentDescription = null,
                tint = OrigamiAccents.ink,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = folder.name,
                color = MaterialTheme.colorScheme.onBackground,
                style = OxygenType.treeLabel,
                modifier = Modifier.weight(1f)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(OrigamiMotion.spatial()) + fadeIn(OrigamiMotion.effects()),
            exit = shrinkVertically(OrigamiMotion.spatial()) + fadeOut(OrigamiMotion.effectsFast())
        ) {
            val guide = TreeLineColor
            Box(
                modifier = Modifier
                    .padding(start = 28.dp)
                    .drawBehind {
                        drawLine(
                            color = guide,
                            start = Offset(0f, 0f),
                            end = Offset(0f, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    .padding(start = 8.dp)
            ) {
                Column {
                    children.forEach { child ->
                        FolderTreeItem(
                            folder = child,
                            allFolders = allFolders,
                            allNotes = allNotes,
                            onFolderClick = onFolderClick,
                            onNoteClick = onNoteClick,
                            onLongPress = onLongPress,
                            onNoteLongPress = onNoteLongPress,
                            callbacks = callbacks
                        )
                    }
                    folderNotes.forEach { note ->
                        NoteTreeItem(
                            note = note,
                            onClick = { onNoteClick(note.id) },
                            onLongPress = onNoteLongPress,
                            callbacks = callbacks
                        )
                    }
                }
            }
        }
    }
}

/** A note row: a leaf of the tree. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteTreeItem(
    note: Note,
    onClick: () -> Unit,
    onLongPress: (note: Note, anchor: Offset, bounds: Rect) -> Unit,
    callbacks: TreeDragCallbacks
) {
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { rowBounds = it.rectInRoot() }
            .dragToMove(callbacks, null, note, { rowBounds }) { onLongPress(note, rowBounds.center, rowBounds) }
            .combinedClickable(onClick = onClick, onLongClick = {})
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(66.dp)) // same width as folder chevron box, empty since notes have no children
        Icon(
            // Same icon the type bubble uses, so the kind is recognisable before opening.
            NoteType.of(note).icon,
            contentDescription = null,
            tint = OrigamiAccents.ink,
            modifier = Modifier.size(36.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = note.title.ifBlank { "(Untitled)" },
            color = MaterialTheme.colorScheme.onBackground,
            style = OxygenType.treeLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
