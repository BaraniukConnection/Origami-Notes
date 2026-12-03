package com.origaminotes.app.feature.dashboard

import com.origaminotes.app.ui.common.Elevation
import com.origaminotes.app.ui.common.pane

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import com.origaminotes.app.ui.common.dashedOutline
import com.origaminotes.app.ui.theme.BottomBarInset
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteType
import com.origaminotes.core.model.PinSize
import kotlin.math.roundToInt

/**
 * An Arrange session over the pinned notes: their working order and sizes, saved only on Accept.
 * While one is passed in, the pinned zone has the screen — the other notes slide away below.
 */
class PinArrangement(
    val order: List<Long>,
    val sizes: Map<Long, PinSize>,
    val onOrderChange: (List<Long>) -> Unit,
    /** Pressed and let go without moving: offer this tile's sizes. */
    val onPickSize: (Note, Rect) -> Unit
)

/** Gap between cards, both ways. Pinned heights count it, so tiles of different sizes line up. */
private val CardGap = 8.dp
private val GridPadding = 8.dp

/** A Wide task tile always has room for its title and one item, however narrow the phone. */
private val WideTaskMinHeight = 90.dp

/** Roughly the PINNED header with its spacing — only used to centre the zone while arranging. */
private val PinnedHeaderHeight = 32.dp

/** A pinned tile's height: its [PinSize] rows of [row], plus the gaps between those rows. */
private fun pinHeight(note: Note, size: PinSize, row: Dp): Dp {
    val type = NoteType.of(note)
    val rows = size.rowsFor(type)
    val height = row * rows + CardGap * (rows - 1f)
    return if (size == PinSize.WIDE && type.holdsTasks) maxOf(height, WideTaskMinHeight) else height
}

/** How tall the pinned tiles stack, packed the way the staggered grid packs them. */
private fun zoneHeight(tiles: List<Pair<PinSize, Dp>>): Dp {
    var left = 0.dp
    var right = 0.dp
    tiles.forEach { (size, height) ->
        when {
            size.wide -> { left = maxOf(left, right) + height + CardGap; right = left }
            left <= right -> left += height + CardGap
            else -> right += height + CardGap
        }
    }
    return (maxOf(left, right) - CardGap).coerceAtLeast(0.dp)
}

@Composable
fun NoteGrid(
    notes: List<Note>,
    onNoteClick: (Long) -> Unit,
    onContextMenu: (note: Note, anchor: Offset, bounds: Rect) -> Unit = { _, _, _ -> },
    /** Items an ordinary list or task card previews. Pinned tiles show what their size fits. */
    previewItems: Int = 2,
    taskPlacement: CompletedPlacement = CompletedPlacement.DEFAULT,
    listPlacement: CompletedPlacement = CompletedPlacement.DEFAULT,
    arrangement: PinArrangement? = null,
    /** Bumped to send the grid back to its top (the Notes tab pressed again). */
    scrollToTop: Int = 0
) {
    val arranging = arrangement != null
    val pinnedAll = remember(notes) { notes.filter { it.isPinned } }
    val pinned = arrangement?.order?.mapNotNull { id -> pinnedAll.firstOrNull { it.id == id } } ?: pinnedAll
    val others = remember(notes) { notes.filter { !it.isPinned } }
    fun sizeOf(note: Note) = arrangement?.sizes?.get(note.id) ?: PinSize.of(note)

    val gridState = rememberLazyStaggeredGridState()
    LaunchedEffect(scrollToTop) { if (scrollToTop > 0) gridState.animateScrollToItem(0) }
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    // The drag gesture is set up once per tile; it must read the newest session, not the first.
    val currentArrangement by rememberUpdatedState(arrangement)

    // ── Arrange drag ─────────────────────────────────────────────────────────
    // The order changes live: the dragged tile's slot moves through the grid and the grid animates
    // the others out of its way, while a copy of the tile follows the finger above everything.
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    var grab by remember { mutableStateOf(Offset.Zero) }
    var ghostSize by remember { mutableStateOf(Size.Zero) }
    var gridOrigin by remember { mutableStateOf(Offset.Zero) }
    var gridHeight by remember { mutableStateOf(0) }
    val tileBounds = remember { mutableMapOf<Long, Rect>() }
    // The tile just swapped with. Different sizes mean the finger can still be over it after the
    // swap; without this it would swap straight back and the two would flicker.
    val lastSwap = remember { longArrayOf(-1L) }

    fun retarget() {
        val id = draggingId ?: return
        val session = currentArrangement ?: return
        val local = finger - gridOrigin
        val hit = gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
            val key = info.key
            key is Long && key != id && key in session.order &&
                Rect(info.offset.toOffset(), info.size.toSize()).contains(local)
        }?.key as Long?
        if (hit == null) { lastSwap[0] = -1L; return }
        if (hit == lastSwap[0]) return
        val order = session.order.toMutableList()
        val from = order.indexOf(id)
        val to = order.indexOf(hit)
        if (from < 0 || to < 0) return
        order.add(to, order.removeAt(from))
        lastSwap[0] = hit
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        session.onOrderChange(order)
    }

    // Near the top, or just above the island bar, a held tile scrolls the grid.
    val dragging = draggingId != null
    LaunchedEffect(dragging) {
        val edge = with(density) { 64.dp.toPx() }
        val step = with(density) { 10.dp.toPx() }
        val bar = with(density) { BottomBarInset.toPx() }
        while (dragging) {
            val y = finger.y - gridOrigin.y
            val bottom = gridHeight - bar
            val speed = when {
                y < edge -> -((edge - y) / edge).coerceAtMost(1f) * step
                y > bottom - edge -> ((y - (bottom - edge)) / edge).coerceAtMost(1f) * step
                else -> 0f
            }
            if (speed != 0f && gridState.scrollBy(speed) != 0f) retarget()
            withFrameNanos { }
        }
    }

    // While arranging, everything that is not pinned slides down out of the way, then leaves.
    val othersAway by animateFloatAsState(if (arranging) 1f else 0f, tween(320), label = "others away")
    val showOthers = others.isNotEmpty() && !(arranging && othersAway >= 1f)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val column = (maxWidth - GridPadding * 2 - CardGap) / 2
        val row = (column - CardGap) / 2
        val awayPx = with(density) { maxHeight.toPx() }
        val zone = zoneHeight(pinned.map { sizeOf(it) to pinHeight(it, sizeOf(it), row) })
        // Arranging, the pinned zone glides to the middle of what the island bar leaves visible.
        val lift by animateDpAsState(
            if (arranging) ((maxHeight - BottomBarInset - zone - PinnedHeaderHeight) / 2).coerceAtLeast(0.dp) else 0.dp,
            tween(320),
            label = "pinned zone lift"
        )

        if (notes.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Description, contentDescription = null,
                        modifier = Modifier.size(80.dp).padding(bottom = 16.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                    )
                    Text(
                        "No notes yet", fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                    )
                }
            }
        }

        LazyVerticalStaggeredGrid(
            state = gridState,
            columns = StaggeredGridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned {
                    gridOrigin = it.positionInRoot()
                    gridHeight = it.size.height
                },
            contentPadding = PaddingValues(horizontal = GridPadding, vertical = GridPadding),
            horizontalArrangement = Arrangement.spacedBy(CardGap),
            verticalItemSpacing = CardGap
        ) {
            // ─── PINNED SECTION ───────────────────────────────────────────
            if (pinned.isNotEmpty()) {
                // Only while it has height: an empty item would still cost a row gap.
                if (arranging || lift > 0.dp) {
                    item(key = "pinned-lift", span = StaggeredGridItemSpan.FullLine) {
                        Spacer(Modifier.height(lift))
                    }
                }
                item(key = "pinned-header", span = StaggeredGridItemSpan.FullLine) {
                    SectionHeader(
                        label = "PINNED",
                        icon = {
                            Icon(Icons.Default.PushPin, null, tint = OrigamiAccents.colors.attentionInk, modifier = Modifier.size(15.dp))
                        }
                    )
                }
                items(
                    items = pinned,
                    key = { it.id },
                    span = { note -> if (sizeOf(note).wide) StaggeredGridItemSpan.FullLine else StaggeredGridItemSpan.SingleLane }
                ) { note ->
                    val size = sizeOf(note)
                    val height = pinHeight(note, size, row)
                    val currentNote by rememberUpdatedState(note)
                    // The gesture lives on this box, which stays put for the whole drag: the card
                    // inside turns into a slot, and a gesture on the card would end with it.
                    Box(
                        modifier = Modifier
                            .animateItem()
                            .onGloballyPositioned { tileBounds[note.id] = it.boundsInRoot() }
                            .then(
                                if (!arranging) Modifier else Modifier.pointerInput(note.id) {
                                    var moved = 0f
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { local ->
                                            val bounds = tileBounds[note.id] ?: Rect.Zero
                                            draggingId = note.id
                                            grab = local
                                            finger = bounds.topLeft + local
                                            ghostSize = bounds.size
                                            moved = 0f
                                            lastSwap[0] = -1L
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            finger += amount
                                            moved += amount.getDistance()
                                            retarget()
                                        },
                                        onDragEnd = {
                                            // Held and let go in place: that press was for the size.
                                            val pickSize = moved < viewConfiguration.touchSlop
                                            draggingId = null
                                            if (pickSize) {
                                                currentArrangement?.onPickSize?.invoke(
                                                    currentNote, tileBounds[note.id] ?: Rect.Zero
                                                )
                                            }
                                        },
                                        onDragCancel = { draggingId = null }
                                    )
                                }
                            )
                    ) {
                        if (draggingId == note.id) {
                            PinSlot(Modifier.fillMaxWidth().height(height))
                        } else {
                            NoteCard(
                                note = note,
                                onClick = { onNoteClick(note.id) },
                                onLongPress = { anchor, bounds -> onContextMenu(note, anchor, bounds) },
                                height = height,
                                size = size,
                                interactive = !arranging,
                                taskPlacement = taskPlacement,
                                listPlacement = listPlacement
                            )
                        }
                    }
                }
            }

            // ─── OTHERS SECTION ───────────────────────────────────────────
            if (showOthers) {
                val away = Modifier.graphicsLayer {
                    translationY = othersAway * awayPx
                    alpha = 1f - othersAway
                }
                if (pinned.isNotEmpty()) {
                    item(key = "others-header", span = StaggeredGridItemSpan.FullLine) {
                        Column(away) {
                            Spacer(Modifier.height(8.dp))
                            SectionHeader(label = "OTHERS")
                        }
                    }
                }
                items(items = others, key = { it.id }) { note ->
                    NoteCard(
                        note = note,
                        onClick = { onNoteClick(note.id) },
                        onLongPress = { anchor, bounds -> onContextMenu(note, anchor, bounds) },
                        interactive = !arranging,
                        previewItems = previewItems,
                        taskPlacement = taskPlacement,
                        listPlacement = listPlacement,
                        modifier = away
                    )
                }
            }

            // Keeps the last row reachable above the floating island bar.
            item(span = StaggeredGridItemSpan.FullLine) { Spacer(Modifier.height(BottomBarInset)) }
        }

        // The tile in the finger: drawn above the grid so it is never clipped by its own slot.
        if (dragging) {
            pinnedAll.firstOrNull { it.id == draggingId }?.let { note ->
                val size = sizeOf(note)
                val offset = finger - grab - gridOrigin
                NoteCard(
                    note = note,
                    onClick = {},
                    height = pinHeight(note, size, row),
                    size = size,
                    interactive = false,
                    taskPlacement = taskPlacement,
                    listPlacement = listPlacement,
                    modifier = Modifier
                        .offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }
                        .width(with(density) { ghostSize.width.toDp() })
                        .graphicsLayer { scaleX = 1.02f; scaleY = 1.02f }
                        // A dragged card lifts to `elev-2` at 102%.
                        .pane(OrigamiAccents.colors.surface, RoundedCornerShape(12.dp), Elevation.Two)
                )
            }
        }
    }
}

/** Where the tile in the finger will land: its own outline, dashed, in its own size. */
@Composable
private fun PinSlot(modifier: Modifier) {
    val accent = OrigamiAccents.ink
    Box(
        modifier = modifier
            .background(accent.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .dashedOutline(accent, 1.5.dp, 12.dp, dash = 10f, gap = 6f)
    )
}

@Composable
private fun SectionHeader(label: String, icon: (@Composable () -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        icon?.invoke()
        if (icon != null) Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = OxygenType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
