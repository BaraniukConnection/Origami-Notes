package com.origaminotes.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import com.origaminotes.app.data.CompletedPlacement
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import com.origaminotes.app.data.Checklist
import kotlinx.coroutines.launch
import com.origaminotes.app.data.NoteBlock
import com.origaminotes.app.data.TaskLayout
import com.origaminotes.app.data.TaskImportance
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.layout.PaddingValues
import com.origaminotes.app.data.NoteBlocks
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent

/** Height of one hour on the grid. Everything else is derived from it. */
private val HourHeight = 64.dp
private val GutterWidth = 52.dp

/** Snapping tasks to quarter hours keeps the grid readable and the maths exact. */
private const val SNAP_MINUTES = 15

/**
 * A task-list note body, in whichever arrangement its kind asks for.
 *
 * Tapping empty space adds a task; tapping a task edits it. No drag gestures: dragging a block
 * inside a vertically scrolling note is the kind of undiscoverable interaction the project rules
 * out, and the dialog's fields do the same job.
 */
@Composable
fun TaskDayView(
    tasks: List<NoteBlock.Task>,
    onTasksChange: (List<NoteBlock.Task>) -> Unit,
    layout: TaskLayout,
    /** Where finished items are shown. The legacy time grid ignores it — time fixes its rows. */
    completedPlacement: CompletedPlacement = CompletedPlacement.DEFAULT,
    modifier: Modifier = Modifier
) {
    var editing by remember { mutableStateOf<NoteBlock.Task?>(null) }
    var isNew by remember { mutableStateOf(false) }

    fun toggleDone(task: NoteBlock.Task) {
        onTasksChange(tasks.map { if (it.id == task.id) it.copy(done = !it.done) else it })
    }

    fun addAt(startMinute: Int = 9 * 60) {
        editing = NoteBlock.Task(order = tasks.size, startMinute = startMinute)
        isNew = true
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (layout) {
            TaskLayout.TIME_GRID -> TaskTimeGrid(
                tasks = tasks,
                onToggleDone = ::toggleDone,
                onAddAt = { hour -> addAt(hour * 60) },
                onEdit = { editing = it; isNew = false }
            )
            TaskLayout.PANELS -> TaskPanelGrid(
                tasks = tasks,
                completedPlacement = completedPlacement,
                onToggleDone = ::toggleDone,
                onAdd = { addAt() },
                onEdit = { editing = it; isNew = false }
            )
            TaskLayout.CHECKLIST -> SimpleChecklist(
                items = tasks,
                completedPlacement = completedPlacement,
                onItemsChange = onTasksChange
            )
        }
    }


    editing?.let { task ->
        TaskEditDialog(
            task = task,
            isNew = isNew,
            showTime = layout == TaskLayout.TIME_GRID,
            showImportance = layout == TaskLayout.PANELS,
                            onConfirm = { edited ->
                // Land on the first free slot instead of stacking on whatever is already there.
                val updated = edited.copy(
                    startMinute = NoteBlocks.firstFreeStart(
                        tasks = tasks,
                        desiredStart = edited.startMinute,
                        duration = edited.durationMinutes,
                        ignoreId = edited.id
                    )
                )
                onTasksChange(
                    if (isNew) tasks + updated
                    else tasks.map { if (it.id == updated.id) updated else it }
                )
                editing = null
            },
            onDelete = {
                onTasksChange(tasks.filterNot { it.id == task.id })
                editing = null
            },
            onDismiss = { editing = null }
        )
    }
}

/** Hours down the side, tasks placed at their time. */
@Composable
private fun TaskTimeGrid(
    tasks: List<NoteBlock.Task>,
    onToggleDone: (NoteBlock.Task) -> Unit,
    onAddAt: (hour: Int) -> Unit,
    onEdit: (NoteBlock.Task) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(modifier = Modifier.fillMaxWidth().height(HourHeight * 24)) {
            Column(modifier = Modifier.fillMaxSize()) {
                repeat(24) { hour ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HourHeight)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) { onAddAt(hour) }
                    ) {
                        Text(
                            text = "%02d:00".format(hour),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            modifier = Modifier.width(GutterWidth).padding(top = 2.dp, end = 8.dp),
                            textAlign = TextAlign.End
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                            )
                        }
                    }
                }
            }
            tasks.forEach { task ->
                TaskPanel(
                    task = task,
                    modifier = Modifier
                        .offset(x = GutterWidth, y = HourHeight * (task.startMinute / 60f))
                        .padding(end = 8.dp)
                        // A very short task still needs a tappable body.
                        .height((HourHeight * (task.durationMinutes / 60f)).coerceAtLeast(28.dp)),
                    onToggleDone = { onToggleDone(task) },
                    onClick = { onEdit(task) }
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * Tiles on a canvas. Importance sets the tile's size, so what matters is simply bigger: four
 * normal tasks fill two rows of two, a medium one runs two rows tall, a critical one takes the
 * full width and both rows.
 *
 * Tiles are packed automatically rather than dragged. The grid drops each tile into whichever
 * lane is currently shorter, so ordering by importance first — full-width, then tall, then
 * small — leaves the small ones to fill whatever gaps the big ones left.
 */
@Composable
private fun TaskPanelGrid(
    tasks: List<NoteBlock.Task>,
    completedPlacement: CompletedPlacement,
    onToggleDone: (NoteBlock.Task) -> Unit,
    onAdd: () -> Unit,
    onEdit: (NoteBlock.Task) -> Unit
) {
    // `split` orders the groups, so under TOP the first group is the finished one.
    val (before, after) = remember(tasks, completedPlacement) {
        NoteBlocks.split(
            tasks.sortedWith(
                compareByDescending<NoteBlock.Task> { it.importance.ordinal }.thenBy { it.order }
            ),
            completedPlacement
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Above the tiles: with auto-packing the end of the grid is not a fixed place, so a
        // button under it would wander.
        AddTaskRow(onAdd)
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(TileGap),
            verticalItemSpacing = TileGap,
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(
                items = before,
                key = { it.id },
                span = ::spanOf
            ) { task ->
                TaskTile(task, onToggleDone, onEdit)
            }
            if (before.isNotEmpty() && after.isNotEmpty()) {
                // A full-line item is what makes the two lanes line up again, so the divider
                // really does separate the groups rather than cut through one of them.
                item(key = "done-divider", span = StaggeredGridItemSpan.FullLine) {
                    CompletedDivider(tasks.count { it.done })
                }
            }
            items(
                items = after,
                key = { it.id },
                span = ::spanOf
            ) { task ->
                TaskTile(task, onToggleDone, onEdit)
            }
        }
    }
}

/** One row of the Panels canvas: a normal task's height. */
private val TileHeight = 82.dp

/** Space between tiles, both ways. */
private val TileGap = 8.dp

/**
 * A medium or critical task spans two rows — so it is two tiles PLUS the gap between them. Without
 * the gap, two normal tiles stacked in one lane came out 8dp taller than the medium tile beside
 * them, and the canvas stopped lining up.
 */
private val TallTileHeight = TileHeight * 2 + TileGap

/** A critical task claims the whole row; everything else takes one lane. */
private fun spanOf(task: NoteBlock.Task): StaggeredGridItemSpan =
    if (task.importance == TaskImportance.CRITICAL) StaggeredGridItemSpan.FullLine
    else StaggeredGridItemSpan.SingleLane

@Composable
private fun TaskTile(
    task: NoteBlock.Task,
    onToggleDone: (NoteBlock.Task) -> Unit,
    onEdit: (NoteBlock.Task) -> Unit
) {
    TaskPanel(
        task = task,
        showTime = false,
        modifier = Modifier.height(if (task.importance == TaskImportance.NORMAL) TileHeight else TallTileHeight),
        onToggleDone = { onToggleDone(task) },
        onClick = { onEdit(task) }
    )
}

/** The line finished items are kept behind, labelled so it reads as a group and not a gap. */
@Composable
private fun CompletedDivider(count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "$count completed",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
        )
    }
}

/** Every checklist row is this tall, which is what makes the drag arithmetic a division. */
private val RowHeight = 48.dp

/** How far a sub-item sits in — and how far a sideways drag travels to nest or un-nest. */
private val IndentStep = 28.dp

/** Width of the drag handle's touch area; rows without a handle keep the same gap. */
private val HandleWidth = 32.dp

/** Within this distance of the list's top or bottom edge, a dragged row scrolls the list. */
private val AutoScrollEdge = 56.dp

/** Fastest auto-scroll, per frame, reached right at the edge. */
private val AutoScrollStep = 8.dp

/**
 * A plain checklist the way Keep does one: tick the box, type straight in the row, Enter for the
 * next. No dialog and no times — that is the whole point of this kind.
 *
 * Dragging by the handle lifts the row (a parent brings its sub-items along) and the other rows
 * slide apart to show where it will land. Sideways is nesting: right puts it under the row above,
 * left takes it back out, and the row shows its new indent before it is let go. The list itself is
 * only rewritten once, on release — until then nothing moves but offsets.
 *
 * The rules — who belongs to whom, what moves together, where a finished sub-item goes — live in
 * [Checklist]; this only draws them.
 */
@Composable
private fun SimpleChecklist(
    items: List<NoteBlock.Task>,
    completedPlacement: CompletedPlacement,
    onItemsChange: (List<NoteBlock.Task>) -> Unit
) {
    val sections = remember(items, completedPlacement) { Checklist.sections(items, completedPlacement) }
    val movable = remember(sections) { sections.movable.map { it.item } }
    var focusTarget by remember { mutableStateOf<String?>(null) }

    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var viewport by remember { mutableStateOf(Rect.Zero) }
    val settle = remember { Animatable(0f) }
    var settlingIds by remember { mutableStateOf(emptySet<String>()) }

    val density = LocalDensity.current
    val rowPx = with(density) { RowHeight.toPx() }
    val indentPx = with(density) { IndentStep.toPx() }
    val edgePx = with(density) { AutoScrollEdge.toPx() }
    val stepPx = with(density) { AutoScrollStep.toPx() }
    val haptics = LocalHapticFeedback.current
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    // Everything about the drag in flight is derived from three numbers, so it cannot drift.
    val from = draggingId?.let { id -> movable.indexOfFirst { it.id == id } } ?: -1
    val dragging = from >= 0
    val block = if (dragging) Checklist.blockSize(movable, from) else 0
    val slot = if (dragging) {
        ((from * rowPx + dragY) / rowPx).roundToInt().coerceIn(0, movable.size - block)
    } else -1
    val wanted = when {
        !dragging -> 0
        dragX > indentPx / 2 -> NoteBlock.MAX_INDENT
        dragX < -indentPx / 2 -> 0
        else -> movable[from].indent
    }
    val previewIndent = if (dragging) Checklist.dropIndent(items, movable[from].id, slot, wanted) else 0

    // A tick each time the landing place changes — felt rather than looked for.
    LaunchedEffect(slot, previewIndent) {
        if (dragging && (slot != from || previewIndent != movable[from].indent)) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    // Near an edge the list scrolls under the row; what it scrolls is added to the drag, so the
    // row stays under the finger.
    LaunchedEffect(dragging) {
        while (dragging) {
            val overTop = viewport.top + edgePx - pointerY
            val overBottom = pointerY - (viewport.bottom - edgePx)
            val speed = when {
                overTop > 0f -> -overTop.coerceAtMost(edgePx) / edgePx * stepPx
                overBottom > 0f -> overBottom.coerceAtMost(edgePx) / edgePx * stepPx
                else -> 0f
            }
            if (speed != 0f) dragY += scroll.scrollBy(speed)
            withFrameNanos { }
        }
    }

    fun drop() {
        val id = draggingId ?: return
        if (dragging) {
            val ids = movable.subList(from, from + block).map { it.id }.toSet()
            // Where the block is now, relative to where it is about to be laid out.
            val left = dragY - (slot - from) * rowPx
            onItemsChange(Checklist.move(items, completedPlacement, id, slot, wanted))
            settlingIds = ids
            scope.launch {
                settle.snapTo(left)
                settle.animateTo(0f, tween(160))
                settlingIds = emptySet()
            }
        }
        draggingId = null
        dragX = 0f
        dragY = 0f
    }

    val finishedCount = sections.finished.count { !it.ghost }
    val showDivider = sections.movable.isNotEmpty() && sections.finished.isNotEmpty()
    val order = if (sections.finishedFirst) listOf(false, true) else listOf(true, false)

    Column(
        modifier = Modifier
            .fillMaxSize()
            // Before verticalScroll: these are the bounds of the visible window, not the content.
            .onGloballyPositioned { viewport = it.boundsInRoot() }
            .verticalScroll(scroll)
    ) {
        AddTaskRow(
            onAdd = {
                val (list, id) = Checklist.append(items)
                onItemsChange(list)
                focusTarget = id
            },
            label = "+ Add item"
        )
        order.forEachIndexed { position, isMovable ->
            if (position == 1 && showDivider) CompletedDivider(finishedCount)
            val lines = if (isMovable) sections.movable else sections.finished
            lines.forEachIndexed { i, line ->
                val item = line.item
                key(if (line.ghost) "ghost-${item.id}" else item.id) {
                    if (line.ghost) {
                        GhostRow(item)
                    } else {
                        val inBlock = isMovable && dragging && i in from until from + block
                        val shiftTarget = if (isMovable && dragging && !inBlock) {
                            val withoutBlock = if (i < from) i else i - block
                            val landsAt = if (withoutBlock < slot) withoutBlock else withoutBlock + block
                            (landsAt - i) * rowPx
                        } else 0f
                        val shift by animateFloatAsState(shiftTarget, tween(160), label = "row shift")
                        ChecklistRow(
                            item = item,
                            indent = if (inBlock && i == from) previewIndent else item.indent,
                            offsetY = when {
                                inBlock -> dragY
                                item.id in settlingIds -> settle.value
                                dragging && isMovable -> shift
                                else -> 0f
                            },
                            lifted = inBlock,
                            draggable = isMovable,
                            canNest = isMovable && (item.indent > 0 ||
                                Checklist.dropIndent(items, item.id, i, NoteBlock.MAX_INDENT) > 0),
                            requestFocus = focusTarget == item.id,
                            onFocusHandled = { focusTarget = null },
                            onTextChange = { text ->
                                onItemsChange(items.map { if (it.id == item.id) it.copy(text = text) else it })
                            },
                            onToggleDone = { onItemsChange(Checklist.toggleDone(items, item.id)) },
                            onToggleIndent = {
                                val indent = if (item.indent > 0) 0 else NoteBlock.MAX_INDENT
                                onItemsChange(Checklist.setIndent(items, completedPlacement, item.id, indent))
                            },
                            onRemove = { onItemsChange(Checklist.remove(items, item.id)) },
                            onEnter = {
                                val (list, id) = Checklist.insertAfter(items, completedPlacement, item.id)
                                onItemsChange(list)
                                focusTarget = id
                            },
                            onDragStart = {
                                draggingId = item.id
                                dragX = 0f
                                dragY = 0f
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDrag = { dx, dy, rootY ->
                                dragX += dx
                                dragY += dy
                                pointerY = rootY
                            },
                            onDragEnd = { drop() }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Where a handle's own layout sits; read by the drag, never drawn, so not state. */
private class CoordinatesRef {
    var value: LayoutCoordinates? = null
}

@Composable
private fun ChecklistRow(
    item: NoteBlock.Task,
    indent: Int,
    offsetY: Float,
    lifted: Boolean,
    draggable: Boolean,
    canNest: Boolean,
    requestFocus: Boolean,
    onFocusHandled: () -> Unit,
    onTextChange: (String) -> Unit,
    onToggleDone: () -> Unit,
    onToggleIndent: () -> Unit,
    onRemove: () -> Unit,
    onEnter: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (dx: Float, dy: Float, pointerRootY: Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            focusRequester.requestFocus()
            onFocusHandled()
        }
    }
    val startPadding by animateDpAsState(IndentStep * indent, tween(160), label = "indent")
    // The gesture is set up once per row, so it must read the newest callbacks — the ones from the
    // first composition would act on the list as it was when the row first appeared.
    val currentDragStart by rememberUpdatedState(onDragStart)
    val currentDrag by rememberUpdatedState(onDrag)
    val currentDragEnd by rememberUpdatedState(onDragEnd)
    val handle = remember { CoordinatesRef() }
    val shape = RoundedCornerShape(8.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .zIndex(if (lifted) 1f else 0f)
            .offset { IntOffset(0, offsetY.roundToInt()) }
            .shadow(if (lifted) 6.dp else 0.dp, shape)
            .background(if (lifted) MaterialTheme.colorScheme.surface else Color.Transparent, shape)
            .padding(start = startPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (draggable) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(HandleWidth)
                    .fillMaxHeight()
                    .onGloballyPositioned { handle.value = it }
                    // Its own handle, and no long-press: a press-and-move here is always a drag,
                    // while the text field keeps every gesture of its own.
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { currentDragStart() },
                            onDragEnd = { currentDragEnd() },
                            onDragCancel = { currentDragEnd() },
                            onDrag = { change, amount ->
                                change.consume()
                                val rootY = handle.value?.localToRoot(change.position)?.y ?: 0f
                                currentDrag(amount.x, amount.y, rootY)
                            }
                        )
                    }
            ) {
                Icon(
                    Icons.Default.DragIndicator,
                    contentDescription = "Reorder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (lifted) 1f else 0.5f),
                    modifier = Modifier.size(22.dp)
                )
            }
        } else {
            Spacer(Modifier.width(HandleWidth))
        }
        Checkbox(
            checked = item.done,
            onCheckedChange = { onToggleDone() },
            colors = CheckboxDefaults.colors(
                checkedColor = OxygenAccent,
                checkmarkColor = OrigamiAccents.onAccent
            )
        )
        BasicTextField(
            value = item.text,
            onValueChange = onTextChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface,
                textDecoration = if (item.done) TextDecoration.LineThrough else null
            ),
            cursorBrush = SolidColor(OrigamiAccents.ink),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onEnter() }),
            modifier = Modifier.weight(1f).focusRequester(focusRequester)
        )
        if (draggable) {
            IconButton(onClick = onToggleIndent, enabled = canNest, modifier = Modifier.size(32.dp)) {
                Icon(
                    if (item.indent > 0) Icons.AutoMirrored.Filled.FormatIndentDecrease
                    else Icons.AutoMirrored.Filled.FormatIndentIncrease,
                    contentDescription = if (item.indent > 0) "Outdent" else "Indent",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (canNest) 1f else 0.38f),
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Remove item",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * A faded copy of an open parent, shown above its finished sub-items so they still read as
 * belonging to it. Display only: the parent itself lives — and is edited — in the open block.
 */
@Composable
private fun GhostRow(item: NoteBlock.Task) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .alpha(0.45f)
            .padding(start = HandleWidth),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = item.done,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(
                checkedColor = OxygenAccent,
                checkmarkColor = OrigamiAccents.onAccent
            )
        )
        Text(
            text = item.text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textDecoration = if (item.done) TextDecoration.LineThrough else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

/** Without an hour grid there is nothing to tap to create a task, so this stands in for it. */
@Composable
private fun AddTaskRow(onAdd: () -> Unit, label: String = "+ Add task") {
    Text(
        label,
        color = OrigamiAccents.ink,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onAdd).padding(vertical = 12.dp)
    )
}

/**
 * One task rendered as a panel. Shared by the day grid and the Dashboard preview so a task looks
 * the same wherever it appears.
 *
 * Both callbacks are optional: with neither, the panel is a read-only display (the checkbox stays
 * fully coloured rather than greyed, since it is showing state, not offering a disabled control).
 */
@Composable
fun TaskPanel(
    task: NoteBlock.Task,
    modifier: Modifier = Modifier,
    /** Off for task lists without a time table — the times exist but mean nothing there. */
    showTime: Boolean = true,
    onToggleDone: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = if (task.done) MaterialTheme.colorScheme.surfaceVariant else OrigamiAccents.tile
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = task.done,
                onCheckedChange = onToggleDone?.let { toggle -> { toggle() } },
                colors = CheckboxDefaults.colors(
                    checkedColor = OxygenAccent,
                    checkmarkColor = OrigamiAccents.onAccent
                ),
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.text.ifBlank { "(Untitled task)" },
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showTime) {
                    Text(
                        text = "${NoteBlocks.formatTime(task.startMinute)}–${NoteBlocks.formatTime(task.endMinute)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskEditDialog(
    task: NoteBlock.Task,
    isNew: Boolean,
    showTime: Boolean,
    showImportance: Boolean,
    onConfirm: (NoteBlock.Task) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(task.id) { mutableStateOf(task.text) }
    var start by remember(task.id) { mutableStateOf(task.startMinute) }
    var duration by remember(task.id) { mutableStateOf(task.durationMinutes) }
    var importance by remember(task.id) { mutableStateOf(task.importance) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                if (isNew) "New task" else "Edit task",
                color = OrigamiAccents.ink,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = {
                        Text("What needs doing?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor   = OrigamiAccents.ink,
                        unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        focusedTextColor     = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor   = MaterialTheme.colorScheme.onSurface,
                        cursorColor          = OrigamiAccents.ink
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (showImportance) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Importance",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TaskImportance.entries.forEach { option ->
                            val selected = option == importance
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) OxygenAccent else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.clickable { importance = option }
                            ) {
                                Text(
                                    option.label,
                                    color = if (selected) OrigamiAccents.onAccent
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                // Without a time table the steppers would be editing numbers nothing displays.
                if (showTime) {
                    Spacer(Modifier.height(16.dp))

                    StepperRow(
                        label = "Starts",
                        value = NoteBlocks.formatTime(start),
                        onDecrease = { start = (start - SNAP_MINUTES).coerceAtLeast(0) },
                        onIncrease = {
                            start = (start + SNAP_MINUTES).coerceAtMost(NoteBlock.DAY_MINUTES - SNAP_MINUTES)
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    StepperRow(
                        label = "Lasts",
                        value = durationLabel(duration),
                        onDecrease = { duration = (duration - SNAP_MINUTES).coerceAtLeast(SNAP_MINUTES) },
                        onIncrease = {
                            duration = (duration + SNAP_MINUTES).coerceAtMost(NoteBlock.DAY_MINUTES - start)
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        task.copy(
                            text = text.trim(),
                            importance = importance,
                            startMinute = start,
                            // Never let a task run past midnight.
                            durationMinutes = duration.coerceAtMost(NoteBlock.DAY_MINUTES - start)
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = OxygenAccent,
                    contentColor = OrigamiAccents.onAccent
                )
            ) { Text(if (isNew) "Add" else "Save") }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isNew) {
                    TextButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete, null,
                            tint = Color_Danger,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = Color_Danger)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    )
}

private val Color_Danger = androidx.compose.ui.graphics.Color(0xFFDC2626)

private fun durationLabel(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "${m}m"
        m == 0 -> "${h}h"
        else -> "${h}h ${m}m"
    }
}

@Composable
private fun StepperRow(
    label: String,
    value: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepperButton("−", onDecrease)
            Text(
                value,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.width(76.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            StepperButton("+", onIncrease)
        }
    }
}

@Composable
private fun StepperButton(symbol: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .background(OxygenAccent.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = OrigamiAccents.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}
