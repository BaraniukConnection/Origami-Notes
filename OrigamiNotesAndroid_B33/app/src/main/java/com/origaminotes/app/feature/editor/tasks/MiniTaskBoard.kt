package com.origaminotes.app.feature.editor.tasks

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.TaskTileSize
import kotlin.math.roundToInt

/**
 * A Task board in miniature, for a pinned Task note at Full size on the Dashboard: the same tiles
 * in the same order, sizes and outlines as inside the note, packed the way the board packs them
 * (a wide tile starts below both lanes, a narrow one goes to the shorter lane). Read-only; what
 * does not fit is cut off at the card's edge.
 */
@Composable
fun MiniTaskBoard(
    tasks: List<NoteBlock.Task>,
    placement: CompletedPlacement = CompletedPlacement.DEFAULT,
    modifier: Modifier = Modifier
) {
    Layout(
        modifier = modifier.fillMaxSize().clipToBounds(),
        content = { tasks.forEach { TaskBoardTile(task = it, compact = true) } }
    ) { measurables, constraints ->
        val gap = 4.dp.roundToPx()
        val width = constraints.maxWidth
        val lane = (width - gap) / 2
        // A Small tile keeps the board's own proportions (about half as tall as a lane is wide).
        val row = (lane * 0.5f).roundToInt()
        var left = 0
        var right = 0
        val placed = measurables.mapIndexed { i, measurable ->
            val size = TaskTileSize.shown(tasks[i], placement)
            val h = row * size.rows + gap * (size.rows - 1)
            val (x, y) = when {
                size.wide -> { val top = maxOf(left, right); left = top + h + gap; right = left; 0 to top }
                left <= right -> { val top = left; left += h + gap; 0 to top }
                else -> { val top = right; right += h + gap; (lane + gap) to top }
            }
            val w = if (size.wide) width else lane
            Triple(measurable.measure(Constraints.fixed(w, h)), x, y)
        }
        // Every tile is placed, even below the card's edge (clipToBounds cuts it off). Placing only
        // some of what was measured breaks the lookahead pass the note-opening transition runs:
        // "Placement happened before lookahead", a crash on tapping the card.
        layout(width, constraints.maxHeight) {
            placed.forEach { (p, x, y) -> p.place(x, y) }
        }
    }
}
