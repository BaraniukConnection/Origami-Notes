package com.origaminotes.app.feature.board

import com.origaminotes.app.feature.editor.rememberNoteExport
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.animation.core.animate
import androidx.compose.material.icons.Icons
import com.origaminotes.app.ui.theme.OrigamiMotion
import com.origaminotes.core.logic.BoardView
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ShortText
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.ChangeHistory
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.WebAsset
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import com.origaminotes.app.feature.editor.blocks.InsertActions
import com.origaminotes.app.feature.editor.blocks.InsertBlockView
import com.origaminotes.app.feature.editor.blocks.InsertKind
import com.origaminotes.app.feature.editor.blocks.LinkPreviewFetcher
import com.origaminotes.app.feature.editor.blocks.rememberInsertFlow
import com.origaminotes.core.model.NoteBlock
import kotlinx.coroutines.launch
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.origaminotes.app.feature.canvas.CanvasTopBar
import com.origaminotes.app.feature.canvas.HistoryPill
import com.origaminotes.app.feature.canvas.InkColors
import com.origaminotes.app.feature.canvas.InkPanel
import com.origaminotes.app.feature.canvas.MenuPanel
import com.origaminotes.app.feature.canvas.MenuRow
import com.origaminotes.app.feature.canvas.RoundButton
import com.origaminotes.app.feature.canvas.ToolButton
import com.origaminotes.app.feature.canvas.ToolPill
import com.origaminotes.app.feature.draw.DrawingRenderer
import com.origaminotes.app.feature.editor.EditorViewModel
import com.origaminotes.app.ui.common.Fill
import com.origaminotes.app.ui.common.SelectNoteDialog
import com.origaminotes.app.ui.common.pane
import com.origaminotes.app.ui.theme.LocalIsDarkTheme
import com.origaminotes.app.ui.theme.MarkColors
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.logic.BoardCodec
import com.origaminotes.core.logic.BoardEdit
import com.origaminotes.core.model.Board
import com.origaminotes.core.model.BoardItem
import com.origaminotes.core.model.BoardItemKind
import com.origaminotes.core.model.BoardStroke
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Which pop-up is open over the board. */
private enum class BoardPanel { NONE, PEN, HIGHLIGHTER, ERASER, INSERT, ITEM_COLOR }

/** A checklist row's height, in canvas units; taps on the boxes are found by it. */
private const val CHECK_ROW = 28f
private const val CHECK_TOP = 10f

/** What a finger came down on. */
private sealed interface Hit {
    data class Resize(val id: String) : Hit
    data class Item(val id: String) : Hit
    data class Edge(val id: String) : Hit
    data object Empty : Hit
}

/**
 * A Whiteboard note: shapes, containers, text, note links and inserted blocks on an endless canvas,
 * with pen, highlighter and eraser on top. One finger pans (or draws, with an ink tool), two zoom.
 */
@Composable
fun BoardEditor(viewModel: EditorViewModel, onNavigateBack: () -> Unit, onOpenNote: (Long) -> Unit) {
    val density = LocalDensity.current.density
    val session = remember(viewModel.generation) {
        BoardSession(BoardCodec.decode(viewModel.canvasJson) ?: Board()).also { s ->
            // Open with the top-left of what is there in view, clear of the tool pills.
            BoardEdit.bounds(s.board)?.let { b -> s.pan = Offset((88f - b[0]) * density, (88f - b[1]) * density) }
        }
    }
    BoardScreen(viewModel, session, onNavigateBack, onOpenNote)
}

@Composable
private fun BoardScreen(
    viewModel: EditorViewModel,
    session: BoardSession,
    onNavigateBack: () -> Unit,
    onOpenNote: (Long) -> Unit
) {
    val c = OrigamiAccents.colors
    val dark = LocalIsDarkTheme.current
    val density = LocalDensity.current.density
    val notes by viewModel.allNotes.collectAsState()

    var tool by remember { mutableStateOf(BoardTool.SELECT) }
    var panel by remember { mutableStateOf(BoardPanel.NONE) }
    var penColor by remember { mutableIntStateOf(if (dark) InkColors[1] else InkColors[0]) }
    var penWidth by remember { mutableFloatStateOf(4f) }
    var markColor by remember { mutableIntStateOf(MarkColors[3].toArgb()) }
    var markWidth by remember { mutableFloatStateOf(22f) }
    var eraserWidth by remember { mutableFloatStateOf(24f) }
    var linkPicker by remember { mutableStateOf(false) }
    /** Set while choosing the item an arrow goes to. */
    var connectFrom by remember { mutableStateOf<String?>(null) }
    /** The stroke under the finger, canvas units. */
    val live = remember { mutableStateListOf<Float>() }
    var boardSize by remember { mutableStateOf(Size.Zero) }

    fun save() {
        session.end()
        val b = session.board
        viewModel.saveCanvas(BoardCodec.encode(b), BoardEdit.plainText(b), hasContent = !b.isEmpty)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentSave by rememberUpdatedState(::save)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) currentSave() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val openExport = rememberNoteExport(viewModel, save = ::save)
    fun leave() { save(); onNavigateBack() }
    BackHandler {
        when {
            panel != BoardPanel.NONE -> panel = BoardPanel.NONE
            connectFrom != null -> connectFrom = null
            session.editingItem != null || session.selectedItem != null || session.selectedEdge != null -> session.clearSelection()
            else -> leave()
        }
    }

    fun pick(t: BoardTool, settings: BoardPanel) {
        if (tool == t) panel = if (panel == settings) BoardPanel.NONE else settings
        else { tool = t; panel = BoardPanel.NONE }
        session.clearSelection()
        connectFrom = null
    }

    /** Puts [kind] in the middle of the view, a step aside from anything already there. */
    fun addItem(kind: BoardItemKind, text: String = "", noteId: Long? = null) {
        val (w, h) = when (kind) {
            BoardItemKind.CONTAINER -> 320f to 240f
            BoardItemKind.TEXT -> 160f to 44f
            BoardItemKind.LINK -> 220f to 64f
            BoardItemKind.CARD -> 200f to 120f
            BoardItemKind.CHECKLIST -> 200f to 104f
            BoardItemKind.CODE -> 240f to 110f
            BoardItemKind.QUOTE -> 220f to 90f
            else -> 120f to 120f
        }
        val centre = session.toCanvas(Offset(boardSize.width / 2, boardSize.height / 2), density)
        var x = centre.x - w / 2
        var y = centre.y - h / 2
        while (session.board.items.any { kotlin.math.abs(it.x - x) < 8 && kotlin.math.abs(it.y - y) < 8 }) { x += 24; y += 24 }
        val item = BoardItem(kind = kind, x = x, y = y, w = w, h = h, text = text, noteId = noteId)
        session.clearSelection()
        session.commit(BoardEdit.add(session.board, item))
        session.selectedItem = item.id
        if (kind == BoardItemKind.TEXT || kind == BoardItemKind.CARD || kind == BoardItemKind.CHECKLIST ||
            kind == BoardItemKind.CODE || kind == BoardItemKind.QUOTE
        ) session.editingItem = item.id
        tool = BoardTool.SELECT
        panel = BoardPanel.NONE
    }

    // ── Inserts: the same blocks a note has ─────────────────────────────────
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val linkPreviewDir = remember { LinkPreviewFetcher.folder(context.filesDir) }
    /** Link cards whose preview is on its way. */
    val fetching = remember { mutableStateListOf<String>() }

    /** [block] on the board, in the middle of the view; text-like ones open for typing at once. */
    fun addBlock(block: NoteBlock) {
        val w = blockWidth(block)
        val centre = session.toCanvas(Offset(boardSize.width / 2, boardSize.height / 2), density)
        var x = centre.x - w / 2
        var y = centre.y - 60f
        while (session.board.items.any { kotlin.math.abs(it.x - x) < 8 && kotlin.math.abs(it.y - y) < 8 }) { x += 24; y += 24 }
        val item = BoardItem(kind = BoardItemKind.BLOCK, x = x, y = y, w = w, h = 120f, block = block)
        session.clearSelection()
        session.commit(BoardEdit.add(session.board, item))
        session.selectedItem = item.id
        if (block is NoteBlock.Quote || block is NoteBlock.Code) session.editingItem = item.id
        tool = BoardTool.SELECT
        panel = BoardPanel.NONE
        if (block is NoteBlock.LinkCard) {
            fetching.add(item.id)
            scope.launch {
                val done = LinkPreviewFetcher.fetch(block, linkPreviewDir)
                fetching.remove(item.id)
                val current = session.board.items.firstOrNull { it.id == item.id } ?: return@launch
                // Not an edit of the person's: no undo step of its own.
                if (done != null) session.preview(BoardEdit.update(session.board, current.copy(block = done)))
            }
        }
    }
    val insertFlow = rememberInsertFlow(onBlock = ::addBlock, onCancel = {})

    // ── Recenter (B38) ──────────────────────────────────────────────────────
    val motion = OrigamiMotion
    /**
     * Back to the board after panning off into empty canvas: everything on it comes into view,
     * centred between the tool strips, gliding there on `spring-spatial`.
     */
    fun recenter() {
        val inset = RecenterInset * density
        val (toX, toY, toZoom) = BoardView.fit(
            BoardEdit.bounds(session.board), boardSize.width, boardSize.height, density, inset
        ).toList()
        val fromPan = session.pan
        val fromZoom = session.zoom
        scope.launch {
            animate(0f, 1f, animationSpec = motion.spatial()) { t, _ ->
                session.pan = Offset(fromPan.x + (toX - fromPan.x) * t, fromPan.y + (toY - fromPan.y) * t)
                session.zoom = fromZoom + (toZoom - fromZoom) * t
            }
        }
    }

    /** What an insert on the board needs: its edits, Remove, links, previews. */
    fun actionsFor(id: String) = InsertActions(
        onChange = { changed ->
            val current = session.board.items.firstOrNull { it.id == id }
            if (current != null) {
                session.begin()
                session.preview(BoardEdit.update(session.board, current.copy(block = changed)))
            }
        },
        onRemove = { removed ->
            if (removed is NoteBlock.LinkCard) removed.image?.let { java.io.File(linkPreviewDir, it).delete() }
            session.commit(BoardEdit.delete(session.board, id))
        },
        onOpenUrl = { runCatching { uriHandler.openUri(it) } },
        linkPreviewDir = linkPreviewDir,
        isFetching = { id in fetching },
        autoFocus = session.editingItem == id
    )

    fun openLink(item: BoardItem) {
        val id = item.noteId ?: return
        if (notes.none { it.id == id }) return
        save()
        onOpenNote(id)
    }

    // What the gesture loop reads; it lives as long as the board and must see the latest of these.
    val toolNow by rememberUpdatedState(tool)
    val penNow by rememberUpdatedState(Triple(penColor, penWidth, markColor))
    val markWidthNow by rememberUpdatedState(markWidth)
    val eraserNow by rememberUpdatedState(eraserWidth)
    val connectNow by rememberUpdatedState(connectFrom)

    // Done editing: the field that had the caret lets it go, and the keyboard goes with it —
    // an insert's fields stay on the board after its editing ends.
    val focusManager = LocalFocusManager.current
    LaunchedEffect(session.editingItem) {
        if (session.editingItem == null) focusManager.clearFocus()
    }

    // An item being typed into is lifted above the keyboard.
    LaunchedEffect(session.editingItem) {
        val item = session.board.items.firstOrNull { it.id == session.editingItem } ?: return@LaunchedEffect
        val top = session.toScreen(item.x, item.y, density).y
        val wanted = boardSize.height * 0.22f
        if (top > boardSize.height * 0.4f) session.pan = session.pan.copy(y = session.pan.y - (top - wanted))
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // ── The board ───────────────────────────────────────────────────────
        Box(
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .layout { measurable, constraints ->
                    val p = measurable.measure(constraints)
                    boardSize = Size(p.width.toFloat(), p.height.toFloat())
                    layout(p.width, p.height) { p.place(0, 0) }
                }
                .pointerInput(session) {
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val start = session.toCanvas(down.position, density)
                        val t = toolNow
                        // A tap inside the text being typed is the text field's.
                        val editing = session.board.items.firstOrNull { it.id == session.editingItem }
                        if (t == BoardTool.SELECT && editing != null && editing.contains(start.x, start.y)) return@awaitEachGesture

                        val hit = if (t == BoardTool.SELECT) hitTest(session, start, density) else Hit.Empty
                        var moved = false
                        var multi = false
                        var total = Offset.Zero
                        var lastCanvas = start
                        val resizeFrom = (hit as? Hit.Resize)?.let { h -> session.board.items.firstOrNull { it.id == h.id } }
                        if (t != BoardTool.SELECT) {
                            live.clear(); live.add(start.x); live.add(start.y)
                            if (t == BoardTool.ERASER) session.begin()
                        }
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break
                            if (pressed.size >= 2) {
                                if (!multi) {
                                    multi = true
                                    live.clear()
                                    session.end()
                                }
                                session.transform(event.calculateCentroid(), event.calculatePan(), event.calculateZoom())
                                event.changes.forEach { it.consume() }
                                continue
                            }
                            if (multi) continue
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val d = change.positionChange()
                            total += d
                            val now = session.toCanvas(change.position, density)
                            if (!moved && total.getDistance() > slop) {
                                moved = true
                                when (hit) {
                                    is Hit.Item -> {
                                        if (session.selectedItem != hit.id) session.clearSelection()
                                        session.selectedItem = hit.id
                                        session.begin()
                                    }
                                    is Hit.Resize -> session.begin()
                                    else -> Unit
                                }
                            }
                            if (moved || t != BoardTool.SELECT) {
                                when (t) {
                                    BoardTool.SELECT -> when (hit) {
                                        is Hit.Item -> session.preview(BoardEdit.move(session.board, hit.id, now.x - lastCanvas.x, now.y - lastCanvas.y))
                                        is Hit.Resize -> if (resizeFrom != null) session.preview(
                                            // An insert: only its width — its height is its content's.
                                            if (resizeFrom.kind == BoardItemKind.BLOCK) BoardEdit.resizeWidth(session.board, hit.id, resizeFrom.w + now.x - start.x)
                                            else BoardEdit.resize(session.board, hit.id, resizeFrom.w + now.x - start.x, resizeFrom.h + now.y - start.y)
                                        )
                                        else -> session.pan += d
                                    }
                                    BoardTool.ERASER -> {
                                        session.preview(BoardEdit.erase(session.board, listOf(lastCanvas.x, lastCanvas.y, now.x, now.y), eraserNow / 2))
                                        live.add(now.x); live.add(now.y)
                                    }
                                    else -> if (hypot(now.x - lastCanvas.x, now.y - lastCanvas.y) > 0.8f / session.zoom) {
                                        live.add(now.x); live.add(now.y)
                                    } else continue
                                }
                                lastCanvas = now
                            }
                            change.consume()
                        }
                        when {
                            multi -> Unit
                            t == BoardTool.PEN || t == BoardTool.HIGHLIGHTER -> {
                                val highlighter = t == BoardTool.HIGHLIGHTER
                                val (pc, pw, mc) = penNow
                                session.commit(
                                    session.board.copy(
                                        strokes = session.board.strokes + BoardStroke(
                                            highlighter = highlighter,
                                            color = if (highlighter) mc else pc,
                                            width = if (highlighter) markWidthNow else pw,
                                            points = live.toList()
                                        )
                                    )
                                )
                            }
                            t == BoardTool.ERASER -> {
                                session.preview(BoardEdit.erase(session.board, live.toList(), eraserNow / 2))
                                session.end()
                            }
                            moved && hit is Hit.Item -> {
                                session.preview(BoardEdit.settle(session.board, hit.id))
                                session.end()
                            }
                            moved && hit is Hit.Resize -> session.end()
                            !moved -> {
                                val from = connectNow
                                when (hit) {
                                    is Hit.Item -> {
                                        val item = session.board.items.first { it.id == hit.id }
                                        when {
                                            from != null -> {
                                                session.commit(BoardEdit.connect(session.board, from, item.id))
                                                connectFrom = null
                                            }
                                            item.kind == BoardItemKind.CHECKLIST && start.x < item.x + 36 && start.y >= item.y + CHECK_TOP -> {
                                                val row = ((start.y - item.y - CHECK_TOP) / CHECK_ROW).toInt()
                                                session.commit(BoardEdit.update(session.board, item.copy(text = toggleLine(item.text, row))))
                                            }
                                            session.selectedItem == item.id && item.kind == BoardItemKind.LINK -> openLink(item)
                                            session.selectedItem == item.id -> session.editingItem = item.id
                                            else -> {
                                                session.clearSelection()
                                                session.selectedItem = item.id
                                            }
                                        }
                                    }
                                    is Hit.Edge -> {
                                        session.clearSelection()
                                        session.selectedEdge = hit.id
                                    }
                                    else -> {
                                        session.clearSelection()
                                        connectFrom = null
                                    }
                                }
                            }
                        }
                        live.clear()
                    }
                }
        ) {
            // Grid and arrows, under the items.
            Canvas(Modifier.fillMaxSize()) {
                drawGrid(session, c.line)
                drawEdges(session, c.inkMuted, c.accentInk)
            }
            BoardEdit.drawOrder(session.board).forEach { item ->
                key(item.id) {
                    val at = session.toScreen(item.x, item.y, density)
                    Box(
                        Modifier
                            .offset { IntOffset(at.x.roundToInt(), at.y.roundToInt()) }
                            .wrapContentSize(Alignment.TopStart, unbounded = true)
                            .size(item.w.dp, item.h.dp)
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = session.zoom
                                scaleY = session.zoom
                            }
                    ) {
                        if (item.kind == BoardItemKind.BLOCK) BlockItem(
                            item = item,
                            editing = session.editingItem == item.id,
                            actions = actionsFor(item.id),
                            onHeight = { h ->
                                // The content's own height, kept in step without an undo step.
                                if (kotlin.math.abs(h - item.h) > 0.5f) session.preview(BoardEdit.fitHeight(session.board, item.id, h))
                            }
                        ) else ItemBody(
                            item = item,
                            editing = session.editingItem == item.id,
                            linkTitle = item.noteId?.let { id -> notes.firstOrNull { it.id == id }?.title?.ifBlank { "(Untitled)" } },
                            onText = { text ->
                                session.begin()
                                session.preview(BoardEdit.update(session.board, item.copy(text = text)))
                            }
                        )
                    }
                }
            }
            // Ink, the selection and the eraser, over the items.
            Canvas(Modifier.fillMaxSize()) {
                drawInk(session, live, tool, penColor, penWidth, markColor, markWidth)
                drawSelection(session, c.accent, c.surface)
                if (tool == BoardTool.ERASER && live.size >= 2) {
                    val p = session.toScreen(live[live.size - 2], live[live.size - 1], density)
                    drawCircle(c.inkMuted, eraserWidth / 2 * session.zoom * density, p, style = Stroke(1.5f * density))
                }
            }
        }

        // ── Chrome ──────────────────────────────────────────────────────────
        Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            CanvasTopBar(
                title = viewModel.title,
                onTitleChange = { viewModel.title = it },
                pinned = viewModel.isPinned,
                onTogglePin = { viewModel.isPinned = !viewModel.isPinned },
                canDelete = viewModel.canDelete,
                onDelete = { viewModel.delete(); onNavigateBack() },
                onExport = openExport,
                onBack = ::leave
            )

            // Left: what can be put on the board. Out of the way while typing — with the keyboard up
            // the screen is too short for it, and nothing in it is for typing.
            if (session.editingItem == null) Column(
                Modifier.align(Alignment.TopStart).padding(start = 20.dp, top = 84.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ToolPill(vertical = true) {
                    ToolButton(Icons.Outlined.CropSquare, "Square", false, { addItem(BoardItemKind.RECT) })
                    ToolButton(Icons.Outlined.Circle, "Circle", false, { addItem(BoardItemKind.CIRCLE) })
                    ToolButton(Icons.Outlined.ChangeHistory, "Triangle", false, { addItem(BoardItemKind.TRIANGLE) })
                    ToolButton(Icons.Outlined.CropSquare, "Diamond", false, { addItem(BoardItemKind.DIAMOND) }, rotation = 45f)
                    ToolButton(Icons.Outlined.WebAsset, "Container", false, { addItem(BoardItemKind.CONTAINER, "Container") })
                    ToolButton(Icons.Default.TextFields, "Text", false, { addItem(BoardItemKind.TEXT, "Text") })
                }
                RoundButton(Icons.Default.Link, "Link to a note") { linkPicker = true; panel = BoardPanel.NONE }
                RoundButton(Icons.Outlined.GridView, "Insert") {
                    panel = if (panel == BoardPanel.INSERT) BoardPanel.NONE else BoardPanel.INSERT
                }
            }

            // Right: what a finger does.
            ToolPill(vertical = true, modifier = Modifier.align(Alignment.TopEnd).padding(end = 20.dp, top = 84.dp)) {
                ToolButton(Icons.Default.NearMe, "Select", tool == BoardTool.SELECT, { pick(BoardTool.SELECT, BoardPanel.NONE) })
                ToolButton(Icons.Default.Edit, "Pen", tool == BoardTool.PEN, { pick(BoardTool.PEN, BoardPanel.PEN) }, swatch = Color(penColor))
                ToolButton(Icons.Default.Highlight, "Highlighter", tool == BoardTool.HIGHLIGHTER, {
                    pick(BoardTool.HIGHLIGHTER, BoardPanel.HIGHLIGHTER)
                }, swatch = Color(markColor))
                ToolButton(Icons.Outlined.AutoFixNormal, "Eraser", tool == BoardTool.ERASER, { pick(BoardTool.ERASER, BoardPanel.ERASER) })
            }

            HistoryPill(
                canUndo = session.canUndo, canRedo = session.canRedo,
                onUndo = { session.undo() }, onRedo = { session.redo() },
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 20.dp)
            )

            Box(Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 20.dp)) {
                RoundButton(Icons.Default.CenterFocusStrong, "Back to the board", onClick = ::recenter)
            }

            // What can be done with the selection, just above it.
            val selected = session.board.items.firstOrNull { it.id == session.selectedItem }
            val selectedEdge = session.board.edges.firstOrNull { it.id == session.selectedEdge }
            if (selected != null && session.editingItem == null && connectFrom == null) {
                val a = session.toScreen(selected.x, selected.y, density)
                val b = session.toScreen(selected.right, selected.bottom, density)
                ContextPill(anchor = Rect(a, b)) {
                    if (selected.kind == BoardItemKind.LINK) {
                        ToolButton(Icons.AutoMirrored.Filled.ArrowForward, "Open", false, { openLink(selected) })
                    }
                    ToolButton(Icons.Default.Palette, "Colour", panel == BoardPanel.ITEM_COLOR, {
                        panel = if (panel == BoardPanel.ITEM_COLOR) BoardPanel.NONE else BoardPanel.ITEM_COLOR
                    }, swatch = selected.color?.let { Color(it) })
                    ToolButton(Icons.Outlined.Timeline, "Connect", false, { connectFrom = selected.id })
                    ToolButton(Icons.Default.Delete, "Delete", false, {
                        session.commit(BoardEdit.delete(session.board, selected.id))
                        panel = BoardPanel.NONE
                    })
                }
            }
            if (selectedEdge != null) {
                val from = session.board.items.firstOrNull { it.id == selectedEdge.from }
                val to = session.board.items.firstOrNull { it.id == selectedEdge.to }
                if (from != null && to != null) {
                    val m = session.toScreen((from.centerX + to.centerX) / 2, (from.centerY + to.centerY) / 2, density)
                    ContextPill(anchor = Rect(m, m)) {
                        ToolButton(Icons.Default.Delete, "Delete arrow", false, {
                            val e = session.board.edges
                            session.commit(session.board.copy(edges = e.filter { it.id != selectedEdge.id }))
                        })
                    }
                }
            }
            if (connectFrom != null) {
                Row(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 72.dp)
                        .pane(Fill.surface, CircleShape)
                        .padding(start = 18.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tap the item to point at", style = OxygenType.label, color = c.ink)
                    Spacer(Modifier.width(4.dp))
                    ToolButton(Icons.Default.Close, "Cancel", false, { connectFrom = null })
                }
            }

            // ── Pop-ups ─────────────────────────────────────────────────────
            if (panel != BoardPanel.NONE) {
                Box(
                    Modifier.fillMaxSize().clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null
                    ) { panel = BoardPanel.NONE }
                )
            }
            val rightPanel = Modifier.align(Alignment.TopEnd).padding(end = 84.dp, top = 84.dp)
            when (panel) {
                BoardPanel.PEN -> InkPanel("Pen", penColor, { penColor = it }, penWidth, 1f..24f, { penWidth = it }, modifier = rightPanel)
                BoardPanel.HIGHLIGHTER -> InkPanel("Highlighter", markColor, { markColor = it }, markWidth, 8f..60f, { markWidth = it }, modifier = rightPanel)
                BoardPanel.ERASER -> InkPanel("Eraser", null, null, eraserWidth, 8f..120f, { eraserWidth = it }, modifier = rightPanel)
                BoardPanel.INSERT -> MenuPanel(Modifier.align(Alignment.TopStart).padding(start = 84.dp, top = 300.dp)) {
                    // The same inserts as a note's.
                    InsertKind.entries.forEach { kind ->
                        MenuRow(kind.icon, kind.label) { panel = BoardPanel.NONE; insertFlow(kind) }
                    }
                }
                BoardPanel.ITEM_COLOR -> if (selected != null) InkPanel(
                    "Colour", selected.color, { color ->
                        session.commit(BoardEdit.update(session.board, selected.copy(color = color)))
                    }, null, onWidth = null,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 84.dp)
                )
                else -> Unit
            }
        }
    }

    if (linkPicker) {
        SelectNoteDialog(
            notes = notes,
            excludeNoteId = viewModel.linkExcludedNoteId,
            onSelect = { note ->
                linkPicker = false
                addItem(BoardItemKind.LINK, note.title, note.id)
            },
            onDismiss = { linkPicker = false }
        )
    }
}

// ── Hit testing ─────────────────────────────────────────────────────────────

private fun hitTest(session: BoardSession, p: Offset, density: Float): Hit {
    val board = session.board
    val reach = 24f / session.zoom
    board.items.firstOrNull { it.id == session.selectedItem }?.let { s ->
        if (hypot(p.x - s.right, p.y - s.bottom) <= reach) return Hit.Resize(s.id)
    }
    BoardEdit.itemAt(board, p.x, p.y)?.let { return Hit.Item(it.id) }
    val byId = board.items.associateBy { it.id }
    board.edges.forEach { e ->
        val a = byId[e.from] ?: return@forEach
        val b = byId[e.to] ?: return@forEach
        if (distanceToSegment(p, edgeEnd(b, a), edgeEnd(a, b)) <= 14f / session.zoom) return Hit.Edge(e.id)
    }
    return Hit.Empty
}

/** Checks or unchecks a checklist's [row]. */
private fun toggleLine(text: String, row: Int): String {
    val lines = text.lines().toMutableList()
    if (row !in lines.indices) return text
    val l = lines[row]
    lines[row] = if (l.startsWith("[x] ")) "[ ] " + l.removePrefix("[x] ") else "[x] " + l.removePrefix("[ ] ")
    return lines.joinToString("\n")
}

// ── Drawing the board ───────────────────────────────────────────────────────

private fun DrawScope.drawGrid(session: BoardSession, color: Color) {
    val step = (if (session.zoom < 0.5f) 96f else 24f) * session.zoom * density
    val ox = ((session.pan.x % step) + step) % step
    val oy = ((session.pan.y % step) + step) % step
    val points = ArrayList<Offset>()
    var y = oy
    while (y < size.height) {
        var x = ox
        while (x < size.width) { points.add(Offset(x, y)); x += step }
        y += step
    }
    drawPoints(points, PointMode.Points, color, strokeWidth = 2f * density, cap = StrokeCap.Round)
}

/** Everything else on the board is drawn in canvas units, under this transform. */
private inline fun DrawScope.inCanvas(session: BoardSession, block: DrawScope.() -> Unit) {
    val k = session.zoom * density
    withTransform({
        translate(session.pan.x, session.pan.y)
        scale(k, k, Offset.Zero)
    }, block)
}

private fun DrawScope.drawEdges(session: BoardSession, color: Color, selectedColor: Color) = inCanvas(session) {
    val byId = session.board.items.associateBy { it.id }
    session.board.edges.forEach { e ->
        val a = byId[e.from] ?: return@forEach
        val b = byId[e.to] ?: return@forEach
        val start = edgeEnd(b, a)
        val end = edgeEnd(a, b)
        val tint = if (e.id == session.selectedEdge) selectedColor else color
        drawLine(tint, start, end, strokeWidth = 2f, cap = StrokeCap.Round)
        // The head.
        val len = (end - start).getDistance()
        if (len > 1f) {
            val u = (end - start) / len
            val n = Offset(-u.y, u.x)
            val head = Path().apply {
                moveTo(end.x, end.y)
                lineTo(end.x - u.x * 12 + n.x * 6, end.y - u.y * 12 + n.y * 6)
                lineTo(end.x - u.x * 12 - n.x * 6, end.y - u.y * 12 - n.y * 6)
                close()
            }
            drawPath(head, tint)
        }
    }
}

private fun DrawScope.drawInk(
    session: BoardSession,
    live: List<Float>,
    tool: BoardTool,
    penColor: Int,
    penWidth: Float,
    markColor: Int,
    markWidth: Float
) = inCanvas(session) {
    fun stroke(points: List<Float>, highlighter: Boolean, color: Int, width: Float) {
        val path = DrawingRenderer.strokePath(points).asComposePath()
        drawPath(
            path, Color(color), alpha = if (highlighter) 0.4f else 1f,
            style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
    // Highlighter sits under the pen.
    session.board.strokes.filter { it.highlighter }.forEach { stroke(it.points, true, it.color, it.width) }
    if (tool == BoardTool.HIGHLIGHTER && live.size >= 2) stroke(live, true, markColor, markWidth)
    session.board.strokes.filter { !it.highlighter }.forEach { stroke(it.points, false, it.color, it.width) }
    if (tool == BoardTool.PEN && live.size >= 2) stroke(live, false, penColor, penWidth)
}

/** The outline round the selected item and the circle that resizes it. */
private fun DrawScope.drawSelection(session: BoardSession, accent: Color, ring: Color) {
    val item = session.board.items.firstOrNull { it.id == session.selectedItem } ?: return
    val k = session.zoom * density
    val tl = Offset(session.pan.x + item.x * k, session.pan.y + item.y * k)
    val br = Offset(session.pan.x + item.right * k, session.pan.y + item.bottom * k)
    val pad = 4f * density
    drawRoundRect(
        accent, tl - Offset(pad, pad), Size(br.x - tl.x + 2 * pad, br.y - tl.y + 2 * pad),
        CornerRadius(10f * density), style = Stroke(2f * density)
    )
    if (session.editingItem == null) {
        drawCircle(ring, 12f * density, br)
        drawCircle(accent, 9f * density, br)
    }
}

// ── Inserts ─────────────────────────────────────────────────────────────────

/** The width a scale-only insert is laid out at; its item's width scales it from there. */
private const val BLOCK_BASE = 320f

/** How wide an insert starts on the board. */
private fun blockWidth(block: NoteBlock): Float = when (block) {
    is NoteBlock.Quote -> 260f
    is NoteBlock.Code -> 300f
    is NoteBlock.LinkCard -> 300f
    else -> BLOCK_BASE
}

/**
 * An insert on the board, drawn as the note draws it. A table, photo or video is laid out at
 * [BLOCK_BASE] and scaled to the item's width — it only grows or shrinks; any other insert is laid
 * out at the item's width. Either way the item's height follows the content ([onHeight]).
 *
 * Until it is opened for editing (a second tap), a cover over it takes the touches, so a tap
 * selects and a drag moves the item instead of reaching a field or a play button inside.
 */
@Composable
private fun BlockItem(item: BoardItem, editing: Boolean, actions: InsertActions, onHeight: (Float) -> Unit) {
    val block = item.block ?: return
    val scaleOnly = BoardEdit.scalesOnly(item)
    val layoutWidth = if (scaleOnly) BLOCK_BASE else item.w
    val scale = item.w / layoutWidth
    val density = LocalDensity.current.density
    val currentOnHeight by rememberUpdatedState(onHeight)
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .width(layoutWidth.dp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = scale
                    scaleY = scale
                }
                .onSizeChanged { currentOnHeight(it.height / density * scale) }
        ) { InsertBlockView(block, actions) }
        if (!editing) Box(Modifier.matchParentSize().pointerInput(Unit) { })
    }
}

// ── Items ───────────────────────────────────────────────────────────────────

@Composable
private fun ItemBody(item: BoardItem, editing: Boolean, linkTitle: String?, onText: (String) -> Unit) {
    val c = OrigamiAccents.colors
    val tint = item.color?.let { Color(it) }
    when (item.kind) {
        BoardItemKind.RECT, BoardItemKind.CIRCLE, BoardItemKind.TRIANGLE, BoardItemKind.DIAMOND -> {
            val line = tint ?: c.accentInk
            val fill = tint?.copy(alpha = 0.22f) ?: c.accentSoft
            Canvas(Modifier.fillMaxSize()) {
                val s = 2f * density
                val path = shapePath(item.kind, size)
                drawPath(path, fill)
                drawPath(path, line, style = Stroke(s, join = StrokeJoin.Round))
            }
            val inset = when (item.kind) {
                BoardItemKind.TRIANGLE -> Modifier.padding(start = 16.dp, end = 16.dp, top = (item.h * 0.35f).dp)
                BoardItemKind.DIAMOND, BoardItemKind.CIRCLE -> Modifier.padding((minOf(item.w, item.h) * 0.16f).dp)
                else -> Modifier.padding(10.dp)
            }
            Box(Modifier.fillMaxSize().then(inset), contentAlignment = Alignment.Center) {
                ItemText(item, editing, onText, OxygenType.label, TextAlign.Center)
            }
        }
        BoardItemKind.CONTAINER -> {
            val line = tint ?: c.line
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier
                    .fillMaxSize()
                    .background(c.surface.copy(alpha = 0.55f), shape)
                    .border(1.5.dp, line, shape)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .background((tint ?: c.surfaceVariant).copy(alpha = if (tint != null) 0.25f else 1f), RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) { ItemText(item, editing, onText, OxygenType.title, TextAlign.Start, singleLine = true) }
            }
        }
        BoardItemKind.TEXT -> Box(Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.CenterStart) {
            ItemText(item, editing, onText, OxygenType.bodyLarge.copy(color = tint ?: c.ink), TextAlign.Start)
        }
        BoardItemKind.LINK -> Card(tint) {
            Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Description, contentDescription = null, tint = c.accentInk, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    linkTitle ?: "(Missing note)", style = OxygenType.title, color = if (linkTitle != null) c.ink else c.inkMuted,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(18.dp))
            }
        }
        BoardItemKind.CARD -> Card(tint) {
            Box(Modifier.fillMaxSize().padding(12.dp)) { ItemText(item, editing, onText, OxygenType.body, TextAlign.Start) }
        }
        BoardItemKind.CHECKLIST -> Card(tint) {
            if (editing) {
                // Typed as plain lines; each line keeps the tick it had.
                val shown = item.text.lines().joinToString("\n") { it.removePrefix("[x] ").removePrefix("[ ] ") }
                Box(Modifier.fillMaxSize().padding(start = 36.dp, top = CHECK_TOP.dp, end = 10.dp)) {
                    EditField(shown, OxygenType.body, TextAlign.Start, false) { typed ->
                        val ticks = item.text.lines().map { it.startsWith("[x] ") }
                        onText(typed.lines().mapIndexed { i, l -> (if (ticks.getOrElse(i) { false }) "[x] " else "[ ] ") + l }.joinToString("\n"))
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().padding(top = CHECK_TOP.dp, end = 10.dp)) {
                    item.text.lines().forEach { l ->
                        val done = l.startsWith("[x] ")
                        Row(Modifier.height(CHECK_ROW.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.width(36.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    if (done) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank, contentDescription = null,
                                    tint = if (done) c.accentInk else c.inkMuted, modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                l.removePrefix("[x] ").removePrefix("[ ] "), style = OxygenType.body,
                                color = if (done) c.inkMuted else c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        BoardItemKind.CODE -> {
            val shape = RoundedCornerShape(12.dp)
            Box(Modifier.fillMaxSize().background(c.surfaceVariant, shape).border(1.dp, tint ?: c.line, shape).padding(12.dp)) {
                ItemText(item, editing, onText, OxygenType.body.copy(fontFamily = FontFamily.Monospace), TextAlign.Start)
            }
        }
        // Drawn by BlockItem.
        BoardItemKind.BLOCK -> Unit
        BoardItemKind.QUOTE -> Row(Modifier.fillMaxSize().background(c.surface.copy(alpha = 0.8f), RoundedCornerShape(8.dp))) {
            Box(Modifier.width(4.dp).fillMaxSize().background(tint ?: c.accent, RoundedCornerShape(2.dp)))
            Box(Modifier.fillMaxSize().padding(12.dp)) {
                ItemText(item, editing, onText, OxygenType.bodyLarge.copy(fontStyle = FontStyle.Italic), TextAlign.Start)
            }
        }
    }
}

@Composable
private fun Card(tint: Color?, content: @Composable () -> Unit) {
    val c = OrigamiAccents.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .fillMaxSize()
            .pane(Fill.surface, shape)
            .border(if (tint != null) 2.dp else 0.dp, tint ?: Color.Transparent, shape)
    ) { content() }
}

@Composable
private fun ItemText(
    item: BoardItem,
    editing: Boolean,
    onText: (String) -> Unit,
    style: androidx.compose.ui.text.TextStyle,
    align: TextAlign,
    singleLine: Boolean = false
) {
    val c = OrigamiAccents.colors
    val styled = if (style.color == Color.Unspecified) style.copy(color = c.ink) else style
    if (editing) EditField(item.text, styled, align, singleLine, onText)
    else Text(item.text, style = styled, textAlign = align, overflow = TextOverflow.Ellipsis, maxLines = if (singleLine) 1 else Int.MAX_VALUE)
}

/** Typing on the board. Opens with everything selected, so the first key replaces a placeholder. */
@Composable
private fun EditField(
    initial: String,
    style: androidx.compose.ui.text.TextStyle,
    align: TextAlign,
    singleLine: Boolean,
    onChange: (String) -> Unit
) {
    val c = OrigamiAccents.colors
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        value = value,
        onValueChange = {
            value = it
            if (it.text != initial) onChange(it.text)
        },
        textStyle = style.copy(textAlign = align, color = if (style.color == Color.Unspecified) c.ink else style.color),
        singleLine = singleLine,
        cursorBrush = SolidColor(c.accentInk),
        modifier = Modifier.fillMaxWidth().focusRequester(focus)
    )
}

private fun shapePath(kind: BoardItemKind, size: Size): Path = Path().apply {
    val w = size.width; val h = size.height
    val i = 1.5f // keep the outline inside
    when (kind) {
        BoardItemKind.CIRCLE -> addOval(Rect(i, i, w - i, h - i))
        BoardItemKind.TRIANGLE -> { moveTo(w / 2, i); lineTo(w - i, h - i); lineTo(i, h - i); close() }
        BoardItemKind.DIAMOND -> { moveTo(w / 2, i); lineTo(w - i, h / 2); lineTo(w / 2, h - i); lineTo(i, h / 2); close() }
        else -> addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(i, i, w - i, h - i), CornerRadius(minOf(w, h) * 0.14f)))
    }
}

/** A pill placed just above [anchor] (or below it when there is no room), kept on screen. */
@Composable
private fun ContextPill(anchor: Rect, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val gap = with(density) { 14.dp.toPx() }
    // Below the top bar, in this layer's space.
    val top = with(density) { 72.dp.toPx() }
    // The board runs under the status bar; this layer starts below it.
    val shift = WindowInsets.statusBars.getTop(density).toFloat()
    Box(
        Modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                val x = (anchor.center.x - p.width / 2).roundToInt().coerceIn(0, (constraints.maxWidth - p.width).coerceAtLeast(0))
                var y = anchor.top - shift - gap - p.height
                if (y < top) y = anchor.bottom - shift + gap
                val yi = y.roundToInt().coerceIn(0, (constraints.maxHeight - p.height).coerceAtLeast(0))
                layout(constraints.maxWidth, constraints.maxHeight) { p.place(x, yi) }
            }
    ) {
        Box(Modifier.wrapContentSize()) { ToolPill(vertical = false) { content() } }
    }
}

/** Room kept clear around the board when recentering: the tool strips' width and a margin. */
private const val RecenterInset = 96f
