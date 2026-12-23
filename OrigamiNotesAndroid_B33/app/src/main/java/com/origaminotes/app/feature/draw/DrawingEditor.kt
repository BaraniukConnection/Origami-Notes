package com.origaminotes.app.feature.draw

import com.origaminotes.app.feature.editor.rememberNoteExport
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Interests
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PanoramaFishEye
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.origaminotes.app.feature.canvas.CanvasTopBar
import com.origaminotes.app.feature.canvas.HistoryPill
import com.origaminotes.app.feature.canvas.InkPanel
import com.origaminotes.app.feature.canvas.MenuPanel
import com.origaminotes.app.feature.canvas.MenuRow
import com.origaminotes.app.feature.canvas.ToolButton
import com.origaminotes.app.feature.canvas.ToolPill
import com.origaminotes.app.feature.editor.EditorViewModel
import com.origaminotes.app.ui.common.Fill
import com.origaminotes.app.ui.common.pane
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.logic.DrawingCodec
import com.origaminotes.core.model.DrawLayer
import com.origaminotes.core.model.DrawOp
import com.origaminotes.core.model.DrawShape
import com.origaminotes.core.model.Drawing
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class DrawTool { PEN, ERASER, FILL, FIGURE }

/** Which pop-up is open over the page. */
private enum class DrawPanel { NONE, PEN, ERASER, FIGURE, COLOR, OPACITY, LAYER }

/** Undo goes this far back. Each step is a reference to an immutable [Drawing], so steps are cheap. */
private const val HISTORY = 60

/**
 * A drawing being edited: the [Drawing] itself, its undo/redo, and one bitmap per layer kept in
 * step with it. A new op is drawn straight onto its layer; anything else (undo, a removed layer)
 * replays the layers whose ops changed.
 */
@Stable
private class DrawingSession(initial: Drawing) {
    var drawing by mutableStateOf(initial)
        private set
    private val undoStack = ArrayDeque<Drawing>()
    private val redoStack = ArrayDeque<Drawing>()
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set
    var activeLayerId by mutableStateOf(initial.layers.last().id)

    val bitmaps = mutableMapOf<String, Bitmap>()
    private val rendered = mutableMapOf<String, List<DrawOp>>()

    /** Bumped whenever a bitmap changes, so what draws them draws again. */
    var frame by mutableIntStateOf(0)

    init { sync() }

    val activeLayer: DrawLayer get() = drawing.layers.firstOrNull { it.id == activeLayerId } ?: drawing.layers.last()

    fun commit(next: Drawing) {
        undoStack.addLast(drawing)
        if (undoStack.size > HISTORY) undoStack.removeFirst()
        redoStack.clear()
        drawing = next
        sync()
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(drawing)
        drawing = previous
        sync()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(drawing)
        drawing = next
        sync()
    }

    /** Adds [op] to the active layer — which shows again if it was hidden. */
    fun addOp(op: DrawOp) {
        val layer = activeLayer
        commit(drawing.copy(layers = drawing.layers.map {
            if (it.id == layer.id) it.copy(ops = it.ops + op, visible = true) else it
        }))
    }

    fun updateLayer(id: String, change: (DrawLayer) -> DrawLayer) =
        commit(drawing.copy(layers = drawing.layers.map { if (it.id == id) change(it) else it }))

    private fun sync() {
        if (drawing.layers.none { it.id == activeLayerId }) activeLayerId = drawing.layers.last().id
        drawing.layers.forEach { layer ->
            val bitmap = bitmaps.getOrPut(layer.id) { DrawingRenderer.newLayerBitmap(drawing) }
            val old = rendered[layer.id]
            when {
                old === layer.ops -> Unit
                // One op added on top of what is drawn: draw just that one.
                old != null && layer.ops.size == old.size + 1 && (old.isEmpty() || layer.ops[old.size - 1] === old.last()) ->
                    DrawingRenderer.apply(layer.ops.last(), AndroidCanvas(bitmap), bitmap)
                else -> DrawingRenderer.replay(layer, bitmap)
            }
            rendered[layer.id] = layer.ops
        }
        (bitmaps.keys - drawing.layers.map { it.id }.toSet()).forEach { bitmaps.remove(it)?.recycle(); rendered.remove(it) }
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
        frame++
    }

    fun release() {
        bitmaps.values.forEach { it.recycle() }
        bitmaps.clear()
    }
}

/**
 * A Draw note: a sheet of paper with up to five layers. Pen, eraser, fill and figures on the left;
 * a second tap on a tool opens its thickness (and, for figures, which one). Opacity and colour
 * bottom left, undo and redo bottom right, the layers behind the handle on the right.
 */
@Composable
fun DrawingEditor(viewModel: EditorViewModel, onNavigateBack: () -> Unit) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val density = LocalDensity.current
        // A new drawing's page takes the shape of the screen it is started on, 1080 wide.
        val pageAspect = with(density) { (maxHeight - 96.dp).toPx() / (maxWidth - 24.dp).toPx() }
        val session = remember(viewModel.generation) {
            DrawingSession(
                DrawingCodec.decode(viewModel.canvasJson)
                    ?: Drawing.blank(1080, (1080 * pageAspect).roundToInt().coerceIn(600, 4000))
            )
        }
        DisposableEffect(session) { onDispose { session.release() } }
        DrawingScreen(viewModel, session, onNavigateBack)
    }
}

@Composable
private fun DrawingScreen(viewModel: EditorViewModel, session: DrawingSession, onNavigateBack: () -> Unit) {
    val c = OrigamiAccents.colors
    var tool by remember { mutableStateOf(DrawTool.PEN) }
    var panel by remember { mutableStateOf(DrawPanel.NONE) }
    var figure by remember { mutableStateOf(DrawShape.RECT) }
    var color by remember { mutableIntStateOf(0xFF10221C.toInt()) }
    var alpha by remember { mutableFloatStateOf(1f) }
    var penWidth by remember { mutableFloatStateOf(8f) }
    var eraserWidth by remember { mutableFloatStateOf(40f) }
    var layersOpen by remember { mutableStateOf(false) }
    var layerMenuId by remember { mutableStateOf<String?>(null) }

    fun save() {
        val d = session.drawing
        viewModel.saveCanvas(DrawingCodec.encode(d), "", hasContent = !d.isBlank)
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
    BackHandler { if (panel != DrawPanel.NONE) panel = DrawPanel.NONE else leave() }

    /** First tap picks a tool; a second tap on the picked one opens its settings. */
    fun pick(t: DrawTool, settings: DrawPanel) {
        if (tool == t) panel = if (panel == settings) DrawPanel.NONE else settings
        else { tool = t; panel = DrawPanel.NONE }
    }

    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        // The page lies on the board, under every pane; the name row floats over it.
            Page(
                session = session,
                tool = tool,
                figure = figure,
                color = color,
                alpha = alpha,
                width = if (tool == DrawTool.ERASER) eraserWidth else penWidth,
                modifier = Modifier.fillMaxSize()
            )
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


        // ── Tools, left ─────────────────────────────────────────────────────
        ToolPill(vertical = true, modifier = Modifier.align(Alignment.TopStart).padding(start = 20.dp, top = 84.dp)) {
            ToolButton(Icons.Default.Edit, "Pen", tool == DrawTool.PEN, { pick(DrawTool.PEN, DrawPanel.PEN) }, swatch = Color(color))
            ToolButton(Icons.Outlined.AutoFixNormal, "Eraser", tool == DrawTool.ERASER, { pick(DrawTool.ERASER, DrawPanel.ERASER) })
            ToolButton(Icons.Default.FormatColorFill, "Fill", tool == DrawTool.FILL, { pick(DrawTool.FILL, DrawPanel.COLOR) })
            ToolButton(Icons.Default.Interests, "Figure", tool == DrawTool.FIGURE, { pick(DrawTool.FIGURE, DrawPanel.FIGURE) })
        }

        // ── Opacity and colour, bottom left ────────────────────────────────
        ToolPill(vertical = false, modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 20.dp)) {
            ToolButton(Icons.Default.Opacity, "Opacity", panel == DrawPanel.OPACITY, {
                panel = if (panel == DrawPanel.OPACITY) DrawPanel.NONE else DrawPanel.OPACITY
            })
            ToolButton(Icons.Default.Palette, "Colour", panel == DrawPanel.COLOR, {
                panel = if (panel == DrawPanel.COLOR) DrawPanel.NONE else DrawPanel.COLOR
            }, swatch = Color(color))
        }

        // ── Undo / redo, bottom right ──────────────────────────────────────
        HistoryPill(
            canUndo = session.canUndo, canRedo = session.canRedo,
            onUndo = session::undo, onRedo = session::redo,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 20.dp)
        )

        // ── Layers, right ──────────────────────────────────────────────────
        LayersHandle(
            open = layersOpen,
            onToggle = { layersOpen = !layersOpen; layerMenuId = null },
            modifier = Modifier.align(Alignment.CenterEnd)
        )
        AnimatedVisibility(
            visible = layersOpen,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 84.dp, end = 28.dp)
        ) {
            LayersPanel(
                session = session,
                onEye = { id -> layerMenuId = if (layerMenuId == id) null else id },
                onAdd = {
                    val d = session.drawing
                    val layer = DrawLayer(name = "Layer ${(d.layers.size + 1)}")
                    session.commit(d.copy(layers = d.layers + layer))
                    session.activeLayerId = layer.id
                }
            )
        }

        // ── Pop-ups ─────────────────────────────────────────────────────────
        if (panel != DrawPanel.NONE || layerMenuId != null) {
            Box(
                Modifier.fillMaxSize().clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ) { panel = DrawPanel.NONE; layerMenuId = null }
            )
        }
        val toolPanelPlace = Modifier.align(Alignment.TopStart).padding(start = 84.dp, top = 84.dp)
        when (panel) {
            DrawPanel.PEN -> InkPanel("Pen", color, { color = it }, penWidth, 1f..60f, { penWidth = it }, modifier = toolPanelPlace)
            DrawPanel.ERASER -> InkPanel("Eraser", null, null, eraserWidth, 8f..160f, { eraserWidth = it }, modifier = toolPanelPlace)
            DrawPanel.FIGURE -> Column(toolPanelPlace, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MenuPanel {
                    MenuRow(Icons.Default.HorizontalRule, DrawShape.LINE.label, figure == DrawShape.LINE) { figure = DrawShape.LINE }
                    MenuRow(Icons.Default.CropSquare, DrawShape.RECT.label, figure == DrawShape.RECT) { figure = DrawShape.RECT }
                    MenuRow(Icons.Default.PanoramaFishEye, DrawShape.ELLIPSE.label, figure == DrawShape.ELLIPSE) { figure = DrawShape.ELLIPSE }
                }
                InkPanel("Outline", null, null, penWidth, 1f..60f, { penWidth = it })
            }
            DrawPanel.COLOR -> InkPanel(
                "Colour", color, { color = it }, null, onWidth = null,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 84.dp)
            )
            DrawPanel.OPACITY -> InkPanel(
                "Ink", null, null, null, onWidth = null, alpha = alpha, onAlpha = { alpha = it },
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 84.dp)
            )
            else -> Unit
        }
        layerMenuId?.let { id ->
            session.drawing.layers.firstOrNull { it.id == id }?.let { layer ->
                LayerMenu(
                    layer = layer,
                    canDelete = session.drawing.layers.size > 1,
                    onVisible = { v -> session.updateLayer(id) { it.copy(visible = v) } },
                    onOpacity = { o -> session.updateLayer(id) { it.copy(opacity = o) } },
                    onDelete = {
                        val d = session.drawing
                        session.commit(d.copy(layers = d.layers.filter { it.id != id }))
                        layerMenuId = null
                    },
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 84.dp, end = 176.dp)
                )
            }
        }
    }
}

/**
 * The sheet itself, fitted into the space and centred. Strokes and figures are drawn live over
 * their layer while the finger is down and become ops when it lifts; the eraser works on the layer
 * straight away, so what it takes is gone as it passes.
 */
@Composable
private fun Page(
    session: DrawingSession,
    tool: DrawTool,
    figure: DrawShape,
    color: Int,
    alpha: Float,
    width: Float,
    modifier: Modifier
) {
    val drawing = session.drawing
    val live = remember { mutableStateListOf<Float>() }
    var liveFrame by remember { mutableIntStateOf(0) }
    val currentTool by rememberUpdatedState(tool)
    val currentFigure by rememberUpdatedState(figure)
    val currentColor by rememberUpdatedState(color)
    val currentAlpha by rememberUpdatedState(alpha)
    val currentWidth by rememberUpdatedState(width)
    val lineColor = OrigamiAccents.colors.line
    /** Where two fingers have moved and zoomed the page, from where it first fits. */
    var pan by remember(session) { mutableStateOf(Offset.Zero) }
    var zoom by remember(session) { mutableFloatStateOf(1f) }

    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        // The page first fits the room under the name row and between the side tools, centred.
        val room = with(density) {
            androidx.compose.ui.geometry.Rect(
                PageSide.toPx(), PageTop.toPx(), constraints.maxWidth - PageSide.toPx(), constraints.maxHeight - PageBottom.toPx()
            )
        }
        val aspect = drawing.width.toFloat() / drawing.height
        val fitW = minOf(room.width, room.height * aspect)
        val fitH = fitW / aspect
        val fit = androidx.compose.ui.geometry.Rect(Offset(room.center.x - fitW / 2, room.center.y - fitH / 2), Size(fitW, fitH))
        val currentFit by rememberUpdatedState(fit)

        Canvas(Modifier.fillMaxSize()) { drawDots(pan, zoom, lineColor) }
        Box(
            Modifier
                .offset { IntOffset(fit.left.roundToInt(), fit.top.roundToInt()) }
                .size(with(density) { fitW.toDp() }, with(density) { fitH.toDp() })
                .graphicsLayer {
                    translationX = pan.x
                    translationY = pan.y
                    scaleX = zoom
                    scaleY = zoom
                }
                .pane(Color(DrawingRenderer.PAPER), RoundedCornerShape(4.dp))
                .border(1.dp, lineColor, RoundedCornerShape(4.dp))
        ) {
            Canvas(Modifier.fillMaxSize()) {
                // Read so the page draws again when a bitmap or the live line changes.
                session.frame; liveFrame
                val scale = size.width / drawing.width
                val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                val dest = RectF(0f, 0f, size.width, size.height)
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    drawing.layers.forEach { layer ->
                        if (!layer.visible) return@forEach
                        session.bitmaps[layer.id]?.let { bmp ->
                            paint.alpha = (layer.opacity * 255).roundToInt()
                            native.drawBitmap(bmp, null, dest, paint)
                        }
                        // The line being drawn sits on its own layer, under the layers above it.
                        if (layer.id == session.activeLayer.id && live.size >= 2 && tool != DrawTool.ERASER) {
                            native.save()
                            native.scale(scale, scale)
                            val p = live.toList()
                            val ink = DrawingRenderer.strokePaint(color, width, alpha * layer.opacity, erase = false)
                            if (tool == DrawTool.FIGURE && p.size >= 4) {
                                DrawingRenderer.shape(DrawOp.Shape(figure, color, width, alpha * layer.opacity, p[0], p[1], p[2], p[3]), native)
                            } else if (tool == DrawTool.PEN) {
                                native.drawPath(DrawingRenderer.strokePath(p), ink)
                            }
                            native.restore()
                        }
                    }
                }
            }
        }

        // One finger draws on the page, two move and zoom it. The gestures are the board's, not
        // the page's, so drawing can start beside the page and the page can be grabbed anywhere.
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(session) {
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val f = currentFit
                        /** Screen → page units: undo the pan and zoom (about the page's centre), then the fit. */
                        fun page(o: Offset): Offset {
                            val cx = f.center.x + pan.x
                            val cy = f.center.y + pan.y
                            val k = session.drawing.width / f.width
                            return Offset(((o.x - cx) / zoom + f.width / 2) * k, ((o.y - cy) / zoom + f.height / 2) * k)
                        }
                        val down = awaitFirstDown()
                        val t = currentTool
                        val start = page(down.position)
                        var moved = false
                        var multi = false
                        var total = Offset.Zero
                        live.clear(); live.add(start.x); live.add(start.y)
                        val eraseBitmap = if (t == DrawTool.ERASER) session.bitmaps[session.activeLayer.id] else null
                        val eraseCanvas = eraseBitmap?.let { AndroidCanvas(it) }
                        val erasePaint = DrawingRenderer.strokePaint(0, currentWidth, 1f, erase = true)
                        var last = start
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break
                            if (pressed.size >= 2) {
                                if (!multi) {
                                    multi = true
                                    // A second finger turns the gesture into moving the page: the
                                    // line so far is dropped (the eraser keeps what it took).
                                    if (t == DrawTool.ERASER && live.size >= 4) {
                                        session.addOp(DrawOp.Stroke(0, currentWidth, 1f, erase = true, points = live.toList()))
                                    }
                                    live.clear(); liveFrame++
                                }
                                val centroid = event.calculateCentroid()
                                val factor = event.calculateZoom()
                                val next = (zoom * factor).coerceIn(MinZoom, MaxZoom)
                                val applied = next / zoom
                                // Zoom about the fingers: the point under them stays put.
                                val pageCentre = f.center + pan
                                pan += (centroid - pageCentre) * (1 - applied) + event.calculatePan()
                                zoom = next
                                event.changes.forEach { it.consume() }
                                continue
                            }
                            if (multi) continue
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            total += change.positionChange()
                            if (total.getDistance() > slop) moved = true
                            change.consume()
                            if (t == DrawTool.FILL) continue
                            val p = page(change.position)
                            if (t == DrawTool.FIGURE) {
                                if (live.size >= 4) { live[2] = p.x; live[3] = p.y } else { live.add(p.x); live.add(p.y) }
                            } else if (hypot(p.x - last.x, p.y - last.y) >= 2f) {
                                if (eraseCanvas != null) {
                                    eraseCanvas.drawLine(last.x, last.y, p.x, p.y, erasePaint)
                                    session.frame++
                                }
                                live.add(p.x); live.add(p.y)
                                last = p
                            }
                            liveFrame++
                        }
                        val points = live.toList()
                        live.clear(); liveFrame++
                        if (multi) return@awaitEachGesture
                        when (t) {
                            DrawTool.FILL -> if (!moved && start.x in 0f..session.drawing.width.toFloat() && start.y in 0f..session.drawing.height.toFloat()) {
                                session.addOp(DrawOp.Fill(start.x.roundToInt(), start.y.roundToInt(), currentColor, currentAlpha))
                            }
                            DrawTool.FIGURE -> if (points.size >= 4) session.addOp(
                                DrawOp.Shape(currentFigure, currentColor, currentWidth, currentAlpha, points[0], points[1], points[2], points[3])
                            )
                            DrawTool.ERASER -> session.addOp(DrawOp.Stroke(0, currentWidth, 1f, erase = true, points = points))
                            else -> session.addOp(DrawOp.Stroke(currentColor, currentWidth, currentAlpha, erase = false, points = points))
                        }
                    }
                }
        )
    }
}

/** Room kept clear around the page when it first fits: the name row above, the tool pills aside. */
private val PageTop = 76.dp
private val PageSide = 12.dp
private val PageBottom = 12.dp
private const val MinZoom = 0.5f
private const val MaxZoom = 6f

/** The board's dots, travelling with the page. */
private fun DrawScope.drawDots(pan: Offset, zoom: Float, color: Color) {
    val step = 24f * density * (if (zoom < 0.75f) 2f else 1f) * zoom.coerceIn(0.75f, 1.5f)
    val ox = ((pan.x % step) + step) % step
    val oy = ((pan.y % step) + step) % step
    val points = ArrayList<Offset>()
    var y = oy
    while (y < size.height) {
        var x = ox
        while (x < size.width) { points.add(Offset(x, y)); x += step }
        y += step
    }
    drawPoints(points, PointMode.Points, color, strokeWidth = 2f * density, cap = StrokeCap.Round)
}

/** The "<" tab on the right edge that slides the layers out. */
@Composable
private fun LayersHandle(open: Boolean, onToggle: () -> Unit, modifier: Modifier) {
    Box(
        modifier = modifier
            .padding(end = 4.dp)
            .size(width = 22.dp, height = 96.dp)
            .pane(Fill.surface, RoundedCornerShape(11.dp))
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (open) Icons.Default.ChevronRight else Icons.Default.ChevronLeft,
            contentDescription = if (open) "Hide layers" else "Show layers",
            tint = OrigamiAccents.colors.ink,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** Up to five layers, top first; the one being drawn on is outlined. */
@Composable
private fun LayersPanel(session: DrawingSession, onEye: (String) -> Unit, onAdd: () -> Unit) {
    val c = OrigamiAccents.colors
    val drawing = session.drawing
    Column(
        Modifier
            .width(140.dp)
            .pane(Fill.surface, RoundedCornerShape(24.dp))
            .padding(8.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        drawing.layers.asReversed().forEach { layer ->
            val active = layer.id == session.activeLayer.id
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(c.surfaceVariant, RoundedCornerShape(16.dp))
                    .border(if (active) 2.dp else 1.dp, if (active) c.accentInk else c.line, RoundedCornerShape(16.dp))
                    .clickable { session.activeLayerId = layer.id }
                    .padding(6.dp)
            ) {
                Canvas(Modifier.fillMaxSize().padding(bottom = 22.dp)) {
                    session.frame
                    val bmp = session.bitmaps[layer.id] ?: return@Canvas
                    val s = minOf(size.width / bmp.width, size.height / bmp.height)
                    val w = bmp.width * s; val h = bmp.height * s
                    drawIntoCanvas {
                        val l = (size.width - w) / 2; val t = (size.height - h) / 2
                        val nc = it.nativeCanvas
                        nc.drawRect(l, t, l + w, t + h, Paint().apply { this.color = DrawingRenderer.PAPER })
                        nc.drawBitmap(bmp, null, RectF(l, t, l + w, t + h), Paint(Paint.FILTER_BITMAP_FLAG).apply {
                            this.alpha = if (layer.visible) (layer.opacity * 255).roundToInt() else 60
                        })
                    }
                }
                Text(layer.name, style = OxygenType.caption, color = c.ink, modifier = Modifier.align(Alignment.BottomStart).padding(start = 4.dp, bottom = 2.dp))
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(28.dp)
                        .background(c.surface, CircleShape)
                        .border(1.dp, c.line, CircleShape)
                        .clickable { onEye(layer.id) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = "Layer opacity",
                        tint = if (layer.visible) c.accentInk else c.inkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        if (drawing.layers.size < Drawing.MAX_LAYERS) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .border(1.dp, c.line, CircleShape)
                    .clickable(onClick = onAdd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.Add, null, tint = c.accentInk, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("New layer", style = OxygenType.label, color = c.ink)
            }
        }
    }
}

/** What the eye on a layer opens: show or hide it, how see-through it is, remove it. */
@Composable
private fun LayerMenu(
    layer: DrawLayer,
    canDelete: Boolean,
    onVisible: (Boolean) -> Unit,
    onOpacity: (Float) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier
) {
    val c = OrigamiAccents.colors
    var opacity by remember(layer.id) { mutableFloatStateOf(layer.opacity) }
    Column(
        modifier
            .width(216.dp)
            .pane(Fill.surface, RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(layer.name.uppercase(), style = OxygenType.overline, color = c.inkMuted)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Visible", style = OxygenType.label, color = c.ink, modifier = Modifier.weight(1f))
            Switch(
                checked = layer.visible, onCheckedChange = onVisible,
                colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent)
            )
        }
        // Written when the finger lets go, so one slide is one undo step, not fifty.
        com.origaminotes.app.feature.canvas.LabelledSlider(
            "Opacity", opacity, 0.05f..1f, { opacity = it }, onChangeFinished = { onOpacity(opacity) }
        ) { "${(it * 100).toInt()}%" }
        if (canDelete) {
            Text(
                "Delete layer",
                style = OxygenType.label, color = c.dangerInk,
                modifier = Modifier.clickable(onClick = onDelete).padding(vertical = 8.dp)
            )
        }
    }
}
