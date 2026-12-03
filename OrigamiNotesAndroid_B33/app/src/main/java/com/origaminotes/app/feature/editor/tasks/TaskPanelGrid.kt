package com.origaminotes.app.feature.editor.tasks

import com.origaminotes.app.feature.dashboard.SizeBubbles
import com.origaminotes.app.feature.dashboard.icon
import com.origaminotes.app.ui.common.SpotlightOverlay
import com.origaminotes.app.ui.common.showOverlay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import com.origaminotes.app.ui.common.Elevation
import com.origaminotes.app.ui.common.OxygenDropdownMenu
import com.origaminotes.app.ui.common.pane
import com.origaminotes.app.ui.common.rectInRoot
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.TaskTileSize
import kotlin.math.roundToInt

/**
 * The Task board: tiles on a two-lane canvas, in the user's order. Each tile has its own size
 * ([TaskTileSize]); importance only outlines it.
 *
 * Long-press a tile and let go for its sizes; long-press and move to drag it — the others make
 * room as it passes, and the new order is kept straight away. Tap a tile to open its card.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TaskPanelGrid(
    tasks: List<NoteBlock.Task>,
    completedPlacement: CompletedPlacement,
    onToggleDone: (NoteBlock.Task) -> Unit,
    onAdd: () -> Unit,
    onEdit: (NoteBlock.Task, Rect) -> Unit,
    onTasksChange: (List<NoteBlock.Task>) -> Unit
) {
    // `split` orders the groups, so under TOP the first group is the finished one.
    val (before, after) = remember(tasks, completedPlacement) {
        NoteBlocks.split(tasks.sortedBy { it.order }, completedPlacement)
    }
    val gridState = rememberLazyStaggeredGridState()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentTasks by rememberUpdatedState(tasks)

    // ── Drag ────────────────────────────────────────────────────────────────
    var draggingId by remember { mutableStateOf<String?>(null) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    var grab by remember { mutableStateOf(Offset.Zero) }
    var ghostSize by remember { mutableStateOf(Size.Zero) }
    var gridOrigin by remember { mutableStateOf(Offset.Zero) }
    var boardOrigin by remember { mutableStateOf(Offset.Zero) }
    // The tile just swapped with: different sizes can leave the finger over it after the swap.
    val lastSwap = remember { arrayOf<String?>(null) }
    var sizeMenuFor by remember { mutableStateOf<String?>(null) }

    fun retarget() {
        val id = draggingId ?: return
        val local = finger - gridOrigin
        val hit = gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
            val key = info.key
            key is String && key != id && key != DIVIDER_KEY &&
                Rect(info.offset.toOffset(), info.size.toSize()).contains(local)
        }?.key as String?
        if (hit == null) { lastSwap[0] = null; return }
        if (hit == lastSwap[0]) return
        lastSwap[0] = hit
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onTasksChange(NoteBlocks.moveTask(currentTasks, id, hit))
    }

    @Composable
    fun Tile(task: NoteBlock.Task) {
        var bounds by remember { mutableStateOf(Rect.Zero) }
        // Done and moved out of the way, a tile is drawn Small (its own size is kept).
        val size = TaskTileSize.shown(task, completedPlacement)
        Box(
            Modifier
                .height(heightOf(size))
                .onGloballyPositioned { bounds = it.rectInRoot() }
                .alpha(if (draggingId == task.id) 0.3f else 1f)
        ) {
            TaskBoardTile(
                task = task,
                onToggleDone = { onToggleDone(task) },
                modifier = Modifier
                    .fillMaxSize()
                    // The long press belongs to the drag below; here it only stops the tap. It must
                    // sit outside the drag: inner handlers see a move first, and a long click that
                    // has fired swallows every move after it — the drag never started.
                    .combinedClickable(onClick = { onEdit(task, bounds) }, onLongClick = {})
                    .pointerInput(task.id) {
                        val slop = viewConfiguration.touchSlop
                        var travel = Offset.Zero
                        var moved = false
                        // Where the finger went down, on screen. The tile itself moves as the others
                        // make way, so its bounds cannot be the reference for the rest of the drag.
                        var origin = Offset.Zero
                        detectDragGesturesAfterLongPress(
                            onDragStart = { local ->
                                travel = Offset.Zero
                                origin = bounds.topLeft + local
                                moved = false
                                grab = local
                                finger = bounds.topLeft + local
                                ghostSize = bounds.size
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                travel += amount
                                if (!moved && travel.getDistance() > slop) {
                                    moved = true
                                    draggingId = task.id
                                }
                                if (moved) {
                                    finger = origin + travel
                                    retarget()
                                }
                            },
                            onDragEnd = {
                                if (moved) { draggingId = null; lastSwap[0] = null } else sizeMenuFor = task.id
                            },
                            onDragCancel = { draggingId = null; lastSwap[0] = null }
                        )
                    }
            )
            // Held and let go without moving: the size bubbles, as a pinned note offers its sizes.
            if (sizeMenuFor == task.id) {
                val dismiss = { sizeMenuFor = null }
                showOverlay(dismiss) {
                    SpotlightOverlay(cardBounds = bounds, onDismiss = dismiss)
                    SizeBubbles(
                        options = TaskTileSize.entries,
                        current = TaskTileSize.of(task),
                        label = { it.label },
                        icon = { it.icon() },
                        cardBounds = bounds,
                        onSelectSize = { option ->
                            sizeMenuFor = null
                            onTasksChange(currentTasks.map { if (it.id == task.id) it.copy(size = option) else it })
                        }
                    )
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().onGloballyPositioned { boardOrigin = it.positionInRoot() }) {
        Column(modifier = Modifier.fillMaxSize()) {
            AddTaskRow(onAdd)
            LazyVerticalStaggeredGrid(
                state = gridState,
                columns = StaggeredGridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { gridOrigin = it.positionInRoot() },
                horizontalArrangement = Arrangement.spacedBy(TileGap),
                verticalItemSpacing = TileGap,
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(items = before, key = { it.id }, span = { spanOf(it, completedPlacement) }) { task ->
                    Box(Modifier.animateItem()) { Tile(task) }
                }
                if (before.isNotEmpty() && after.isNotEmpty()) {
                    // A full-line item is what makes the two lanes line up again, so the divider
                    // really does separate the groups rather than cut through one of them.
                    item(key = DIVIDER_KEY, span = StaggeredGridItemSpan.FullLine) {
                        CompletedDivider(tasks.count { it.done })
                    }
                }
                items(items = after, key = { it.id }, span = { spanOf(it, completedPlacement) }) { task ->
                    Box(Modifier.animateItem()) { Tile(task) }
                }
            }
        }

        // The held tile follows the finger, lifted to `elev-2` at 102%.
        draggingId?.let { id ->
            tasks.firstOrNull { it.id == id }?.let { task ->
                Box(
                    Modifier
                        .offset {
                            val at = finger - grab - boardOrigin
                            IntOffset(at.x.roundToInt(), at.y.roundToInt())
                        }
                        .width(with(density) { ghostSize.width.toDp() })
                        .height(with(density) { ghostSize.height.toDp() })
                        .graphicsLayer { scaleX = 1.02f; scaleY = 1.02f }
                        .pane(OrigamiAccents.colors.accentTile, TaskTileShape, Elevation.Two)
                ) {
                    TaskBoardTile(task = task, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

private const val DIVIDER_KEY = "done-divider"

/** One row of the board: a Small tile's height. */
private val TileHeight = 82.dp

/** Space between tiles, both ways. */
private val TileGap = 8.dp

/** n rows are n tiles PLUS the gaps between them, so two Smalls stacked line up with one Tall. */
private fun heightOf(size: TaskTileSize): Dp = TileHeight * size.rows + TileGap * (size.rows - 1)

private fun spanOf(task: NoteBlock.Task, placement: CompletedPlacement): StaggeredGridItemSpan =
    if (TaskTileSize.shown(task, placement).wide) StaggeredGridItemSpan.FullLine else StaggeredGridItemSpan.SingleLane
