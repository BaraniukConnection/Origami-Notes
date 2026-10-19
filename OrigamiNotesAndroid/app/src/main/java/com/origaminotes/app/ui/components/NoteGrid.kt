package com.origaminotes.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Crop169
import androidx.compose.material.icons.filled.CropPortrait
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import com.origaminotes.app.data.CompletedPlacement
import com.origaminotes.app.data.NoteBlock
import com.origaminotes.app.data.PinSize
import com.origaminotes.app.data.TaskLayout
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.ui.material3.RichText
import com.origaminotes.app.data.Folder
import com.origaminotes.app.data.HtmlEntities
import com.origaminotes.app.data.Note
import com.origaminotes.app.data.NoteBlocks
import com.origaminotes.app.data.NoteType
import java.time.LocalTime
import com.origaminotes.app.ui.theme.BottomBarInset
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
// NoteGrid
// ─────────────────────────────────────────────────────────────────────────────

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
    arrangement: PinArrangement? = null
) {
    val arranging = arrangement != null
    val pinnedAll = remember(notes) { notes.filter { it.isPinned } }
    val pinned = arrangement?.order?.mapNotNull { id -> pinnedAll.firstOrNull { it.id == id } } ?: pinnedAll
    val others = remember(notes) { notes.filter { !it.isPinned } }
    fun sizeOf(note: Note) = arrangement?.sizes?.get(note.id) ?: PinSize.of(note)

    val gridState = rememberLazyStaggeredGridState()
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
                            Icon(Icons.Default.PushPin, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(14.dp))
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
                        .graphicsLayer { scaleX = 1.03f; scaleY = 1.03f }
                        .shadow(12.dp, RoundedCornerShape(12.dp))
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
            .drawWithContent {
                drawContent()
                drawRoundRect(
                    color = accent,
                    style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)),
                    cornerRadius = CornerRadius(12.dp.toPx())
                )
            }
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Size Picker — beside the note card, never off the screen
// ─────────────────────────────────────────────────────────────────────────────

private fun PinSize.icon(): ImageVector = when (this) {
    PinSize.SQUARE -> Icons.Default.CropSquare
    PinSize.WIDE -> Icons.Default.Crop169
    PinSize.TALL -> Icons.Default.CropPortrait
    PinSize.FULL -> Icons.Default.Fullscreen
}

@Composable
fun NoteResizePicker(
    current: PinSize,
    cardBounds: Rect,
    onSelectSize: (PinSize) -> Unit,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(150)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // Below the card when there is room, above it when not — a tall tile near the bottom
        // would otherwise push the picker off the screen.
        val yPx = with(density) {
            val panel = 72.dp.toPx()
            val gap = 14.dp.toPx()
            val margin = 16.dp.toPx()
            val below = cardBounds.bottom + gap
            if (below + panel <= maxHeight.toPx() - margin) below
            else (cardBounds.top - gap - panel).coerceIn(margin, maxHeight.toPx() - margin - panel)
        }.roundToInt()

        Row(
            modifier = Modifier
                .offset { IntOffset(0, yPx) }
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .scale(scale),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            PinSize.entries.forEach { size ->
                SizeOptionPanel(
                    icon = size.icon(),
                    label = size.label,
                    isSelected = size == current,
                    onClick = { onSelectSize(size) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun SizeOptionPanel(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor  = if (isSelected) OxygenAccent else MaterialTheme.colorScheme.surface
    val fgColor  = if (isSelected) OrigamiAccents.onAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
    val border   = if (isSelected) BorderStroke(0.dp, Color.Transparent)
                   else BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f))

    Card(
        modifier  = modifier
            .height(72.dp)
            .clickable { onClick() },
        shape     = RoundedCornerShape(16.dp),
        colors    = CardDefaults.cardColors(containerColor = bgColor),
        border    = border,
        elevation = CardDefaults.cardElevation(if (isSelected) 6.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = fgColor, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, fontSize = 11.sp, color = fgColor, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Spotlight overlay
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun SpotlightOverlay(cardBounds: Rect, onDismiss: () -> Unit) {
    val density  = LocalDensity.current
    val cornerPx = with(density) { 12.dp.toPx() }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 0.72f else 0f,
        animationSpec = tween(200)
    )

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
    ) {
        drawRect(Color.Black.copy(alpha = alpha))
        if (cardBounds != Rect.Zero) {
            drawRoundRect(
                color        = Color.Transparent,
                topLeft      = cardBounds.topLeft,
                size         = cardBounds.size,
                cornerRadius = CornerRadius(cornerPx),
                blendMode    = BlendMode.Clear
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Radial Menu
// ─────────────────────────────────────────────────────────────────────────────

/** Distance of the radial buttons from their centre, and their size. */
internal val RadialRadius = 90.dp
internal val RadialButtonSize = 60.dp

/**
 * Keeps a radial menu's whole ring on the screen: the centre moves in from any edge the ring would
 * cross. The pressed card stays highlighted where it is; only the ring shifts.
 */
internal fun clampRadialCenter(anchor: Offset, widthPx: Float, heightPx: Float, reachPx: Float) = Offset(
    x = anchor.x.coerceIn(reachPx, (widthPx - reachPx).coerceAtLeast(reachPx)),
    y = anchor.y.coerceIn(reachPx, (heightPx - reachPx).coerceAtLeast(reachPx))
)

/**
 * The long-press ring. Every note: Delete up-left, Pin up-right, Folder down-left. Pinned notes
 * also get Move straight down and Resize down-right — size and order are things only pinned
 * notes have.
 */
@Composable
fun NoteRadialMenu(
    anchor: Offset,
    isPinned: Boolean,
    onDelete: () -> Unit,
    onFolder: () -> Unit,
    onPin: () -> Unit,
    onMove: () -> Unit,
    onResize: () -> Unit,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { RadialRadius.toPx() }
    val halfBtn = with(density) { (RadialButtonSize / 2).toPx() }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(160)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val center = with(density) {
            clampRadialCenter(anchor, maxWidth.toPx(), maxHeight.toPx(), radiusPx + halfBtn + 8.dp.toPx())
        }

        fun radialOffset(angleDeg: Double): IntOffset {
            val rad = Math.toRadians(angleDeg)
            return IntOffset(
                x = (center.x + radiusPx * cos(rad) - halfBtn).roundToInt(),
                y = (center.y + radiusPx * sin(rad) - halfBtn).roundToInt()
            )
        }

        RadialButton(Icons.Default.Delete, "Delete", Color(0xFFDC2626), Color.White, scale, radialOffset(225.0), onDelete)
        RadialButton(
            icon     = if (isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
            label    = if (isPinned) "Unpin" else "Pin",
            bgColor  = Color(0xFFF59E0B), tint = Color.White,
            scale    = scale, offsetPx = radialOffset(315.0), onClick = onPin
        )
        RadialButton(Icons.Default.Folder, "Folder", OrigamiAccents.radialContainer, OrigamiAccents.onRadialContainer, scale, radialOffset(135.0), onFolder)
        if (isPinned) {
            RadialButton(Icons.Default.OpenWith, "Move", OrigamiAccents.radialContainer, OrigamiAccents.onRadialContainer, scale, radialOffset(90.0), onMove)
            RadialButton(Icons.Default.AspectRatio, "Resize", OrigamiAccents.radialContainer, OrigamiAccents.onRadialContainer, scale, radialOffset(45.0), onResize)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Radial button
// ─────────────────────────────────────────────────────────────────────────────

/** [label] is no longer drawn — it stays as the icon's contentDescription for accessibility. */
@Composable
fun RadialButton(
    icon: ImageVector, label: String,
    bgColor: Color, tint: Color,
    scale: Float, offsetPx: IntOffset,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .offset { offsetPx }
            .scale(scale)
            .size(RadialButtonSize)
            .background(bgColor, CircleShape)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(26.dp))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Assign Folder dialog — type to filter, tap a suggestion to move the note
// ─────────────────────────────────────────────────────────────────────────────

/** Builds "Parent / Child / Leaf" for a folder. Bounded so a malformed parent chain can't hang. */
private fun folderPath(folder: Folder, all: List<Folder>): String {
    val segments = ArrayDeque(listOf(folder.name))
    var parentId = folder.parentId
    var hops = 0
    while (parentId != null && hops++ <= all.size) {
        val parent = all.firstOrNull { it.id == parentId } ?: break
        segments.addFirst(parent.name)
        parentId = parent.parentId
    }
    return segments.joinToString(" / ")
}

@Composable
fun AssignFolderDialog(
    note: Note,
    folders: List<Folder>,
    onAssign: (Folder?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    val paths = remember(folders) { folders.associate { it.id to folderPath(it, folders) } }
    // Matching the whole path, not just the leaf name, lets "Food" surface "Food / Meat".
    val matches = remember(folders, paths, query) {
        val q = query.trim().lowercase()
        folders
            .filter { q.isEmpty() || paths[it.id].orEmpty().lowercase().contains(q) }
            .sortedBy { paths[it.id] }
    }
    val homeMatches = query.isBlank() || "home".contains(query.trim().lowercase())

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Move to Folder", color = OrigamiAccents.ink, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text("Folder name…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    leadingIcon = { Icon(Icons.Default.Folder, null, tint = OrigamiAccents.ink) },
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
                Spacer(Modifier.height(8.dp))

                if (!homeMatches && matches.isEmpty()) {
                    Text(
                        "No folder matches \"${query.trim()}\"",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (homeMatches) {
                            SuggestionRow(
                                icon = Icons.Default.Folder,
                                label = "Home",
                                subtitle = "No folder",
                                isCurrent = note.folderId == null,
                                onClick = { onAssign(null) }
                            )
                        }
                        matches.forEach { folder ->
                            val path = paths[folder.id].orEmpty()
                            SuggestionRow(
                                icon = Icons.Default.Folder,
                                label = folder.name,
                                subtitle = path.takeIf { it != folder.name },
                                isCurrent = note.folderId == folder.id,
                                onClick = { onAssign(folder) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

/** Shared row for the folder and note pickers. */
@Composable
private fun SuggestionRow(
    icon: ImageVector,
    label: String,
    subtitle: String?,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon, null,
            tint = OrigamiAccents.ink.copy(alpha = if (isCurrent) 1f else 0.6f),
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (isCurrent) {
            Icon(Icons.Default.Check, "Current folder", tint = OrigamiAccents.ink, modifier = Modifier.size(18.dp))
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Select Note dialog — same shape as AssignFolderDialog, searching notes
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Type-to-filter picker for linking to another note. Deliberately mirrors [AssignFolderDialog]
 * so the two feel like one interaction.
 *
 * [excludeNoteId] drops the note being edited — a note linking to itself is never useful.
 */
@Composable
fun SelectNoteDialog(
    notes: List<Note>,
    excludeNoteId: Long?,
    onSelect: (Note) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    val matches = remember(notes, query, excludeNoteId) {
        val q = query.trim().lowercase()
        notes
            .filter { it.id != excludeNoteId }
            .filter {
                q.isEmpty() ||
                    it.title.lowercase().contains(q) ||
                    it.content.lowercase().contains(q)
            }
            .sortedByDescending { it.modifiedAt }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Link to Note", color = OrigamiAccents.ink, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text("Note title…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    leadingIcon = { Icon(Icons.Default.Description, null, tint = OrigamiAccents.ink) },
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
                Spacer(Modifier.height(8.dp))

                if (matches.isEmpty()) {
                    Text(
                        if (query.isBlank()) "No other notes yet"
                        else "No note matches \"${query.trim()}\"",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        matches.forEach { note ->
                            SuggestionRow(
                                icon = Icons.Default.Description,
                                label = note.title.ifBlank { "(Untitled)" },
                                subtitle = note.content
                                    .replace('\n', ' ')
                                    .trim()
                                    .takeIf { it.isNotBlank() }
                                    ?.take(60),
                                isCurrent = false,
                                onClick = { onSelect(note) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Select Folder dialog — same shape again, for widget targeting
// ─────────────────────────────────────────────────────────────────────────────

/** Type-to-filter folder picker. Unlike [AssignFolderDialog] it has no note and no "Home" row. */
@Composable
fun SelectFolderDialog(
    folders: List<Folder>,
    title: String,
    onSelect: (Folder) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    val paths = remember(folders) { folders.associate { it.id to folderPath(it, folders) } }
    val matches = remember(folders, paths, query) {
        val q = query.trim().lowercase()
        folders
            .filter { q.isEmpty() || paths[it.id].orEmpty().lowercase().contains(q) }
            .sortedBy { paths[it.id] }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title, color = OrigamiAccents.ink, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text("Folder name…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    leadingIcon = { Icon(Icons.Default.Folder, null, tint = OrigamiAccents.ink) },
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
                Spacer(Modifier.height(8.dp))

                if (matches.isEmpty()) {
                    Text(
                        if (folders.isEmpty()) "No folders yet"
                        else "No folder matches \"${query.trim()}\"",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        matches.forEach { folder ->
                            val path = paths[folder.id].orEmpty()
                            SuggestionRow(
                                icon = Icons.Default.Folder,
                                label = folder.name,
                                subtitle = path.takeIf { it != folder.name },
                                isCurrent = false,
                                onClick = { onSelect(folder) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Delete Note confirmation dialog
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun DeleteNoteDialog(note: Note, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val displayTitle = note.title.ifBlank { "Untitled" }.let {
        if (it.length > 40) it.take(40) + "…" else it
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor   = MaterialTheme.colorScheme.surface,
        title = {
            Text("Delete Note", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Text("Are you sure you want to delete \"$displayTitle\"?", color = MaterialTheme.colorScheme.onSurface)
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors  = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White)
            ) { Text("Delete") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Section header
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun SectionHeader(label: String?, icon: (@Composable () -> Unit)? = null) {
    if (label == null) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        icon?.invoke()
        if (icon != null) Spacer(modifier = Modifier.width(6.dp))
        Text(
            label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.8.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Note Card
// ─────────────────────────────────────────────────────────────────────────────

/**
 * A note on the Dashboard.
 *
 * Ordinary cards grow with their content and preview [previewItems] list or task items. A pinned
 * card has a fixed [height] from its [size], and its preview fills exactly the room left under the
 * title — as many whole items, or lines of text, as fit; never one cut in half.
 *
 * [interactive] off while arranging: a tap must not open the note mid-arrangement.
 */
@Composable
fun NoteCard(
    note: Note,
    onClick: () -> Unit,
    onLongPress: (touchInRoot: Offset, cardBoundsInRoot: Rect) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    height: Dp? = null,
    size: PinSize? = null,
    interactive: Boolean = true,
    previewItems: Int = 2,
    taskPlacement: CompletedPlacement = CompletedPlacement.DEFAULT,
    listPlacement: CompletedPlacement = CompletedPlacement.DEFAULT
) {
    val bgColor = MaterialTheme.colorScheme.surface
    var cardBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (height != null) Modifier.height(height) else Modifier)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                cardBoundsInRoot = Rect(offset = pos, size = Size(coords.size.width.toFloat(), coords.size.height.toFloat()))
            }
            .then(
                if (!interactive) Modifier else Modifier.pointerInput(note.id) {
                    detectTapGestures(
                        onTap = { onClick() },
                        onLongPress = { localOffset ->
                            onLongPress(cardBoundsInRoot.topLeft + localOffset, cardBoundsInRoot)
                        }
                    )
                }
            ),
        shape     = RoundedCornerShape(12.dp),
        colors    = CardDefaults.cardColors(containerColor = bgColor),
        border    = if (note.isPinned) BorderStroke(1.dp, Color(0xFFF59E0B)) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(if (height != null) 10.dp else 12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (note.title.isNotEmpty()) {
                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        // One line in a Wide tile: its one row is for the content.
                        maxLines = if (size == PinSize.WIDE) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (note.isPinned) {
                    Icon(Icons.Default.PushPin, "Pinned", tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
                }
            }
            if (note.title.isNotEmpty()) Spacer(modifier = Modifier.height(6.dp))
            if (height != null) {
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    NotePreview(note, limit = null, room = maxHeight, taskPlacement, listPlacement)
                }
            } else {
                NotePreview(note, limit = previewItems, room = null, taskPlacement, listPlacement)
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

/** Preview row heights, and the gaps between rows: what "how many fit" is counted in. */
private val TaskPreviewRow = 40.dp
private val TaskPreviewGap = 6.dp
private val ListPreviewRow = 26.dp
private val ListPreviewGap = 2.dp

/** Whole rows of [row] (with [gap] between) that fit in [room]; at least one. */
private fun rowsThatFit(room: Dp, row: Dp, gap: Dp): Int =
    ((room + gap) / (row + gap)).toInt().coerceAtLeast(1)

/**
 * A card's body. Either [limit] items/lines, or — for a pinned tile — as many as fit in [room].
 * Lists and task boards show their items the way the note itself orders them; text is rendered,
 * not stripped, so bold, colours and links survive into the preview.
 */
@Composable
private fun NotePreview(
    note: Note,
    limit: Int?,
    room: Dp?,
    taskPlacement: CompletedPlacement,
    listPlacement: CompletedPlacement
) {
    val type = NoteType.of(note)
    if (type.holdsTasks) {
        val layout = type.taskLayout ?: TaskLayout.CHECKLIST
        val placement = if (layout == TaskLayout.CHECKLIST) listPlacement else taskPlacement
        // Recomputed per composition rather than kept in state: the card only needs to be right
        // when it is drawn, and a ticking clock across the whole grid would not earn its cost.
        val nowMinute = LocalTime.now().let { it.hour * 60 + it.minute }
        val ordered = remember(note.blocks, layout, placement, nowMinute) {
            NoteBlocks.previewTasks(NoteBlocks.tasksOf(note.blocks), layout, placement, nowMinute)
        }
        if (ordered.isEmpty()) {
            Text(
                "No tasks yet",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
            return
        }
        val isList = layout == TaskLayout.CHECKLIST
        val count = limit ?: room?.let {
            if (isList) rowsThatFit(it, ListPreviewRow, ListPreviewGap) else rowsThatFit(it, TaskPreviewRow, TaskPreviewGap)
        } ?: 1
        Column(verticalArrangement = Arrangement.spacedBy(if (isList) ListPreviewGap else TaskPreviewGap)) {
            ordered.take(count).forEach { task ->
                if (isList) {
                    ListPreviewRow(task)
                } else {
                    // Read-only: no callbacks, so the panel neither ticks off nor navigates from here.
                    TaskPanel(
                        task = task,
                        modifier = Modifier.height(TaskPreviewRow),
                        showTime = type.showsTaskTime
                    )
                }
            }
        }
    } else if (note.content.isNotEmpty()) {
        val bodyStyle = MaterialTheme.typography.bodyMedium
        val lineHeight = with(LocalDensity.current) { bodyStyle.lineHeight.toDp() }
        val maxLines = limit?.let { 15 } ?: room?.let { (it / lineHeight).toInt().coerceAtLeast(1) } ?: 15
        val bodyColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
        val linkColors = rememberLinkColors()
        val previewState = remember(note.blocks, note.content, linkColors) {
            RichTextState().apply {
                setHtml(HtmlEntities.decodeCharacters(NoteBlocks.previewHtml(note.blocks, note.content)))
                config.linkColorFor = linkColors
                config.linkTextDecoration = TextDecoration.None
            }
        }
        RichText(
            state = previewState,
            style = bodyStyle.copy(color = bodyColor),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** One checklist line in a card: the box, the text, a step in for a sub-item. */
@Composable
private fun ListPreviewRow(task: NoteBlock.Task) {
    Row(
        modifier = Modifier
            .height(ListPreviewRow)
            .padding(start = if (task.indent > 0) 14.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (task.done) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
            contentDescription = null,
            tint = if (task.done) OrigamiAccents.ink else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = task.text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (task.done) 0.55f else 0.85f),
            textDecoration = if (task.done) TextDecoration.LineThrough else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
