package com.origaminotes.app.feature.editor.blocks

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.common.OxygenDropdownMenu
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OrigamiMotion
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.logic.TableEdit
import com.origaminotes.core.model.NoteBlock

/** The room the edit controls take beside the table: handles top and left, "+" right and below. */
private val Gutter = 28.dp
private val CellMin = 44.dp

/**
 * A table. At rest: the grid and a small edit button at its top-left corner. In edit mode the
 * grid draws in a little and the controls slide out from under it — a handle over each column and
 * beside each row (drag to move it, tap for Delete), "+" on the right for a column, "+" below for
 * a row. Cells take typing in both modes.
 */
@Composable
internal fun TableBlock(block: NoteBlock.Table, actions: InsertActions) {
    val c = OrigamiAccents.colors
    var editing by remember { mutableStateOf(false) }
    val current by rememberUpdatedState(block)
    fun change(cells: List<List<String>>) = actions.onChange(current.copy(cells = cells))

    val rows = block.cells.size
    val columns = block.cells.firstOrNull()?.size ?: 1
    // Measured cell sizes: what a handle has to travel to pass a neighbour.
    val columnWidth = remember { mutableFloatStateOf(1f) }
    val rowHeights = remember { mutableStateListOf<Int>() }
    // Cells are rebuilt when rows or columns move: their fields hold their own text.
    var layout by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxWidth()) {
        // The edit button sits on the table's top-left corner, above the grid.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(28.dp)
                    .background(if (editing) c.accent else c.surfaceVariant, RoundedCornerShape(8.dp))
                    .border(1.dp, if (editing) c.accent else c.line, RoundedCornerShape(8.dp))
                    .clickable { editing = !editing },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (editing) Icons.Default.Check else Icons.Default.Edit,
                    contentDescription = if (editing) "Done editing the table" else "Edit the table",
                    tint = if (editing) c.onAccent else c.inkMuted, modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(editing, enter = fadeIn(), exit = fadeOut()) {
                Text("Remove table", style = OxygenType.label, color = c.dangerInk, modifier = Modifier.clickable { actions.onRemove(block) }.padding(8.dp))
            }
        }
        Spacer(Modifier.height(6.dp))

        // Column handles.
        AnimatedVisibility(editing, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Row(Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter).height(Gutter)) {
                repeat(columns) { col ->
                    Handle(
                        modifier = Modifier.weight(1f),
                        vertical = false,
                        deleteLabel = "Delete column",
                        canDelete = columns > 1,
                        onDelete = { change(TableEdit.deleteColumn(current.cells, col)); layout++ },
                        onDrop = { travelled ->
                            val target = (col + Math.round(travelled / columnWidth.floatValue)).coerceIn(0, columns - 1)
                            if (target != col) { change(TableEdit.moveColumn(current.cells, col, target)); layout++ }
                        }
                    )
                }
            }
        }

        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            // Row handles.
            AnimatedVisibility(editing, enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
                Column(Modifier.width(Gutter).fillMaxHeight()) {
                    repeat(rows) { row ->
                        val h = rowHeights.getOrNull(row) ?: 0
                        Handle(
                            modifier = Modifier.fillMaxWidth().height(with(androidx.compose.ui.platform.LocalDensity.current) { h.toDp() }),
                            vertical = true,
                            deleteLabel = "Delete row",
                            canDelete = rows > 1,
                            onDelete = { change(TableEdit.deleteRow(current.cells, row)); layout++ },
                            onDrop = { travelled ->
                                // Rows differ in height: count the ones the finger passed the middle of.
                                var target = row
                                var left = travelled
                                while (left > 0 && target < rows - 1 && left > (rowHeights.getOrNull(target + 1) ?: 0) / 2f) {
                                    left -= rowHeights.getOrNull(target + 1) ?: 0; target++
                                }
                                while (left < 0 && target > 0 && -left > (rowHeights.getOrNull(target - 1) ?: 0) / 2f) {
                                    left += rowHeights.getOrNull(target - 1) ?: 0; target--
                                }
                                if (target != row) { change(TableEdit.moveRow(current.cells, row, target)); layout++ }
                            }
                        )
                    }
                }
            }

            // The grid.
            key(layout) {
                Column(
                    Modifier
                        .weight(1f)
                        .border(1.dp, c.ink.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                ) {
                    block.cells.forEachIndexed { r, line ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                                .onSizeChanged { size ->
                                    while (rowHeights.size <= r) rowHeights.add(0)
                                    rowHeights[r] = size.height
                                }
                        ) {
                            line.forEachIndexed { col, cell ->
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .heightIn(min = CellMin)
                                        .border(0.5.dp, c.ink.copy(alpha = 0.6f))
                                        .onSizeChanged { columnWidth.floatValue = it.width.toFloat().coerceAtLeast(1f) }
                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                ) {
                                    PlainField(
                                        initial = cell,
                                        onChange = { text -> change(TableEdit.setCell(current.cells, r, col, text)) },
                                        style = OxygenType.body.copy(color = c.ink),
                                        modifier = Modifier.fillMaxWidth(),
                                        autoFocus = actions.autoFocus && r == 0 && col == 0
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // "+" for a column, the grid's height.
            AnimatedVisibility(editing, enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
                AddBar(Modifier.padding(start = 8.dp).width(Gutter - 8.dp).fillMaxHeight(), "Add a column") {
                    change(TableEdit.addColumn(current.cells)); layout++
                }
            }
        }

        // "+" for a row, the grid's width.
        AnimatedVisibility(editing, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            AddBar(Modifier.padding(start = Gutter, end = Gutter, top = 8.dp).fillMaxWidth().height(Gutter - 8.dp), "Add a row") {
                change(TableEdit.addRow(current.cells)); layout++
            }
        }
    }
}

/** A rounded bar with a "+" in it. */
@Composable
private fun AddBar(modifier: Modifier, label: String, onClick: () -> Unit) {
    val c = OrigamiAccents.colors
    Box(
        modifier
            .border(1.dp, c.ink.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(Icons.Default.Add, contentDescription = label, tint = c.ink, modifier = Modifier.size(16.dp)) }
}

/**
 * The grip over a column or beside a row. Dragged, it follows the finger and, let go, moves its
 * column/row by as many cells as it travelled ([onDrop]); tapped, it offers Delete.
 */
@Composable
private fun Handle(
    modifier: Modifier,
    vertical: Boolean,
    deleteLabel: String,
    canDelete: Boolean,
    onDelete: () -> Unit,
    onDrop: (travelled: Float) -> Unit
) {
    val c = OrigamiAccents.colors
    var menu by remember { mutableStateOf(false) }
    var travel by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val currentDrop by rememberUpdatedState(onDrop)
    Box(
        modifier
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { travel = 0f; dragging = true },
                    onDragEnd = { dragging = false; currentDrop(travel); travel = 0f },
                    onDragCancel = { dragging = false; travel = 0f },
                    onDrag = { change, amount ->
                        change.consume()
                        travel += if (vertical) amount.y else amount.x
                    }
                )
            }
            .clickable { menu = true },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.DragIndicator, contentDescription = if (vertical) "Move or delete the row" else "Move or delete the column",
            tint = if (dragging) c.accentInk else c.inkMuted,
            modifier = Modifier
                .graphicsLayer { if (vertical) translationY = travel else translationX = travel }
                .size(if (dragging) 22.dp else 18.dp)
                .rotate(if (vertical) 0f else 90f)
        )
        OxygenDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(deleteLabel, color = if (canDelete) c.dangerInk else c.inkMuted) },
                enabled = canDelete,
                onClick = { menu = false; onDelete() }
            )
        }
    }
}
