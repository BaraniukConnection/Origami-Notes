package com.origaminotes.app.feature.branches

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.common.Elevation
import com.origaminotes.app.ui.common.Fill
import com.origaminotes.app.ui.common.dashedOutline
import com.origaminotes.app.ui.common.icon
import com.origaminotes.app.ui.common.pane
import com.origaminotes.app.ui.common.rectInRoot
import com.origaminotes.app.ui.theme.BottomBarInset
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OrigamiMotion
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.logic.TreeArrange
import com.origaminotes.core.logic.TreeArrange.Key
import com.origaminotes.core.logic.TreeArrange.Spot
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteType
import kotlin.math.roundToInt

/** How far a level of the tree is indented: the guide's 28dp plus its 8dp gap. */
private val LevelIndent = 36.dp

/** How far the Top level strip rises over the pane title (its line and the gap under it). */
private val TitleClearance = 36.dp

/** A row on screen, as the drag measures it. */
private class RowGeometry(
    /** In the tree's content space (root position + scroll), so scrolling does not move it. */
    val rect: Rect,
    val isFolder: Boolean,
    /** An open folder: its lower edge leads into it, not past it. */
    val open: Boolean
)

/**
 * A row being dragged across the tree: what is held, where the finger is, where it would land.
 *
 * The rows' positions are frozen while a drag runs. The landing slot opens real space and pushes
 * rows down; if the targets moved with them, the slot would chase the finger.
 */
@Stable
private class TreeDragState {
    var held by mutableStateOf<Key?>(null)
    var label by mutableStateOf("")
    var icon by mutableStateOf<ImageVector>(Icons.Default.Folder)
    var finger by mutableStateOf(Offset.Zero)
    var spot by mutableStateOf<Spot?>(null)

    val rows = mutableMapOf<Key, RowGeometry>()
    var topZone = Rect.Zero

    val active: Boolean get() = held != null

    fun start(key: Key, label: String, icon: ImageVector, at: Offset) {
        held = key
        this.label = label
        this.icon = icon
        finger = at
        spot = null
    }

    /** Which spot the finger is over, if the rules allow it ([TreeArrange]). */
    fun retarget(scroll: Int, folders: List<Folder>, notes: List<Note>) {
        val key = held ?: return
        val y = finger.y + scroll
        val candidate: Spot? = when {
            topZone.contains(finger) ->
                TreeArrange.siblings(null, folders, notes).firstOrNull()?.let { Spot.Before(it) } ?: Spot.Into(null)
            else -> {
                val hit = rows.entries.firstOrNull { y >= it.value.rect.top && y < it.value.rect.bottom }
                when {
                    hit == null -> if (rows.values.none { it.rect.bottom > y }) Spot.Into(null) else null
                    else -> {
                        val g = hit.value
                        val f = (y - g.rect.top) / g.rect.height
                        when {
                            g.isFolder && f < 0.25f -> Spot.Before(hit.key)
                            g.isFolder && f > 0.75f && !g.open -> Spot.After(hit.key)
                            g.isFolder -> Spot.Into((hit.key as Key.F).id)
                            f < 0.5f -> Spot.Before(hit.key)
                            else -> Spot.After(hit.key)
                        }
                    }
                }
            }
        }
        spot = candidate?.takeIf { TreeArrange.canDrop(key, it, folders, notes) }
    }

    fun end() {
        held = null
        spot = null
    }
}

/**
 * The Branches tree: every folder with its sub-folders and notes, and the notes that are in no
 * folder. Tap a folder to open it on the Dashboard, tap its chevron to unfold it here.
 *
 * Long-press a row for its radial menu; keep holding and move, and the row comes off the tree. A
 * dashed slot shows where it will land — above a row, below it, or inside a folder (the middle of
 * the folder's row) — and the rows part to make room. Let go and it is saved. Near the top or
 * bottom edge the tree scrolls.
 */
@Composable
internal fun FolderTreeView(
    folders: List<Folder>,
    notes: List<Note>,
    onFolderClick: (Folder) -> Unit,
    onNoteClick: (Long) -> Unit,
    onLongPress: (folder: Folder, anchor: Offset, bounds: Rect) -> Unit,
    onNoteLongPress: (note: Note, anchor: Offset, bounds: Rect) -> Unit,
    onArrange: (key: Key, spot: Spot) -> Unit,
    /** A long press turned into a drag: whatever the long press opened should close. */
    onDragStarted: () -> Unit
) {
    val rootKeys = remember(folders, notes) { TreeArrange.siblings(null, folders, notes) }
    val drag = remember { TreeDragState() }
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val currentFolders by rememberUpdatedState(folders)
    val currentNotes by rememberUpdatedState(notes)
    var viewport by remember { mutableStateOf(Rect.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }

    val ctx = TreeContext(
        drag = drag,
        scroll = scroll,
        folders = folders,
        notes = notes,
        onFolderClick = onFolderClick,
        onNoteClick = onNoteClick,
        onLongPress = onLongPress,
        onNoteLongPress = onNoteLongPress,
        onStarted = onDragStarted,
        retarget = { drag.retarget(scroll.value, currentFolders, currentNotes) },
        onDrop = {
            val key = drag.held
            val spot = drag.spot
            drag.end()
            if (key != null && spot != null) onArrange(key, spot)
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
            if (speed != 0f && scroll.scrollBy(speed) != 0f) ctx.retarget()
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
            if (rootKeys.isEmpty()) {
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
                rootKeys.forEach { key -> TreeRow(key, ctx) }
                LandingSlot(drag.spot == Spot.Into(null), drag, depth = 0)
                // Keeps the last folder/note reachable above the floating island bar.
                Spacer(Modifier.height(BottomBarInset))
            }
        }

        if (drag.active) {
            TopLevelZone(
                highlighted = drag.topZone.contains(drag.finger) && drag.spot != null,
                // Over the pane's title, not the first row: it may only cover that row's top
                // quarter, which means "before it" anyway — the rest is the row's own to drop into.
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = -TitleClearance)
                    .onGloballyPositioned { drag.topZone = it.rectInRoot() }
            )
            // The held row follows the finger: a small solid chip, lifted to `elev-2`.
            DragChip(
                icon = drag.icon,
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

/** What every row needs from the tree. */
private class TreeContext(
    val drag: TreeDragState,
    val scroll: ScrollState,
    val folders: List<Folder>,
    val notes: List<Note>,
    val onFolderClick: (Folder) -> Unit,
    val onNoteClick: (Long) -> Unit,
    val onLongPress: (folder: Folder, anchor: Offset, bounds: Rect) -> Unit,
    val onNoteLongPress: (note: Note, anchor: Offset, bounds: Rect) -> Unit,
    val onStarted: () -> Unit,
    val retarget: () -> Unit,
    val onDrop: () -> Unit
)

/**
 * One row with the landing slots that can open above and below it. Rows inside a folder already
 * sit in its indented column, so their slots need no indent of their own.
 */
@Composable
private fun TreeRow(key: Key, ctx: TreeContext) {
    val drag = ctx.drag
    LandingSlot(drag.spot == Spot.Before(key), drag, depth = 0)
    when (key) {
        is Key.F -> ctx.folders.firstOrNull { it.id == key.id }?.let { FolderTreeItem(it, ctx) }
        is Key.N -> ctx.notes.firstOrNull { it.id == key.id }?.let { NoteTreeItem(it, ctx) }
    }
    LandingSlot(drag.spot == Spot.After(key), drag, depth = 0)
}

/**
 * Long press → [onLongPress] (the radial menu). Keep holding and move past the touch slop → the
 * menu closes and the row is dragged; let go over a slot to put it there.
 */
@Composable
private fun Modifier.dragToArrange(
    ctx: TreeContext,
    key: Key,
    label: String,
    icon: ImageVector,
    bounds: () -> Rect,
    onLongPress: () -> Unit
): Modifier {
    val haptics = LocalHapticFeedback.current
    val currentLabel by rememberUpdatedState(label)
    val currentLongPress by rememberUpdatedState(onLongPress)
    val currentCtx by rememberUpdatedState(ctx)
    return pointerInput(key) {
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
                val c = currentCtx
                if (!dragging && travel.getDistance() > slop) {
                    dragging = true
                    c.onStarted()
                    c.drag.start(key, currentLabel, icon, start + travel)
                }
                if (dragging) {
                    val before = c.drag.spot
                    c.drag.finger = start + travel
                    c.retarget()
                    if (c.drag.spot != before && c.drag.spot != null) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            },
            onDragEnd = { if (dragging) currentCtx.onDrop() },
            onDragCancel = { if (dragging) currentCtx.drag.end() }
        )
    }
}

/** Registers a row's place for the drag — frozen while a drag is running. */
@Composable
private fun Modifier.measuredRow(ctx: TreeContext, key: Key, isFolder: Boolean, open: Boolean, onBounds: (Rect) -> Unit): Modifier {
    val drag = ctx.drag
    DisposableEffect(key) { onDispose { drag.rows.remove(key) } }
    return onGloballyPositioned {
        val rect = it.rectInRoot()
        onBounds(rect)
        if (!drag.active) drag.rows[key] = RowGeometry(rect.translate(0f, ctx.scroll.value.toFloat()), isFolder, open)
    }
}

/**
 * Where the held row would land, drawn there: a faint copy in a dashed slot, indented to its level.
 * It takes real space, so the rows around it part. On release it goes at once — the row is there.
 */
@Composable
private fun LandingSlot(visible: Boolean, drag: TreeDragState, depth: Int) {
    val accent = OrigamiAccents.ink
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(OrigamiMotion.spatial()) + fadeIn(OrigamiMotion.effects()),
        exit = if (drag.active) shrinkVertically(OrigamiMotion.spatial()) + fadeOut(OrigamiMotion.effectsFast())
        else ExitTransition.None
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = indentOf(depth) + 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                .background(OrigamiAccents.colors.accentSoft.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                .dashedOutline(accent, 1.5.dp, 12.dp, dash = 10f, gap = 6f)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(drag.icon, null, tint = accent.copy(alpha = 0.7f), modifier = Modifier.size(24.dp))
            Text(
                drag.label,
                color = OrigamiAccents.colors.ink.copy(alpha = 0.55f),
                style = OxygenType.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun indentOf(depth: Int): Dp = LevelIndent * depth

/** The strip a row is dropped on to go first in the top level. */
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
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

/** A folder row the held row would go into: `accent-soft` with an `accent-ink` outline. */
@Composable
private fun Modifier.dropHighlight(on: Boolean): Modifier {
    if (!on) return this
    val shape = RoundedCornerShape(12.dp)
    return background(OrigamiAccents.colors.accentSoft, shape).border(1.5.dp, OrigamiAccents.colors.accentInk, shape)
}

/** A folder row and, unfolded, everything in it — sub-folders first, then its notes. Recursive. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderTreeItem(folder: Folder, ctx: TreeContext) {
    val children = remember(ctx.folders, ctx.notes, folder.id) { TreeArrange.siblings(folder.id, ctx.folders, ctx.notes) }
    val hasContent = children.isNotEmpty()
    val drag = ctx.drag
    val key = Key.F(folder.id)

    var expanded by remember { mutableStateOf(false) }
    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = OrigamiMotion.spatial(),
        label = "chevron"
    )
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    val intoThis = drag.spot == Spot.Into(folder.id)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (drag.held == key) 0.35f else 1f)
                .measuredRow(ctx, key, isFolder = true, open = expanded && hasContent) { rowBounds = it }
                .dropHighlight(intoThis)
                // The long press is the drag's; here it only stops the tap. It sits outside the drag:
                // inner handlers see a move first, and a fired long click swallows every move after.
                .combinedClickable(onClick = { ctx.onFolderClick(folder) }, onLongClick = {})
                .dragToArrange(ctx, key, folder.name, Icons.Default.Folder, { rowBounds }) {
                    ctx.onLongPress(folder, rowBounds.center, rowBounds)
                }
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
                        contentDescription = if (expanded) "Fold" else "Unfold",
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

        // A closed folder still shows where the drop goes: just under it, one level in.
        if (!(expanded && hasContent)) LandingSlot(intoThis, drag, depth = 1)

        AnimatedVisibility(
            visible = expanded && hasContent,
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
                    children.forEach { child -> TreeRow(child, ctx) }
                    LandingSlot(intoThis, drag, depth = 0)
                }
            }
        }
    }
}

/** A note row: a leaf of the tree. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteTreeItem(note: Note, ctx: TreeContext) {
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    val key = Key.N(note.id)
    val title = note.title.ifBlank { "(Untitled)" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (ctx.drag.held == key) 0.35f else 1f)
            .measuredRow(ctx, key, isFolder = false, open = false) { rowBounds = it }
            .combinedClickable(onClick = { ctx.onNoteClick(note.id) }, onLongClick = {})
            .dragToArrange(ctx, key, title, NoteType.of(note).icon, { rowBounds }) {
                ctx.onNoteLongPress(note, rowBounds.center, rowBounds)
            }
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
            text = title,
            color = MaterialTheme.colorScheme.onBackground,
            style = OxygenType.treeLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
