package com.origaminotes.app.feature.editor.tasks

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent
import com.origaminotes.core.logic.Checklist
import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.NoteBlock
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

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
internal fun ChecklistEditor(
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
