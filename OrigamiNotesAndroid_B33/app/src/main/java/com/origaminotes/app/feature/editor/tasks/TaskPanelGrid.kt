package com.origaminotes.app.feature.editor.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.common.TaskPanel
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.TaskImportance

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
internal fun TaskPanelGrid(
    tasks: List<NoteBlock.Task>,
    completedPlacement: CompletedPlacement,
    onToggleDone: (NoteBlock.Task) -> Unit,
    onAdd: () -> Unit,
    onEdit: (NoteBlock.Task) -> Unit
) {
    // `split` orders the groups, so under TOP the first group is the finished one.
    val (before, after) = remember(tasks, completedPlacement) {
        NoteBlocks.split(NoteBlocks.byImportance(tasks), completedPlacement)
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
