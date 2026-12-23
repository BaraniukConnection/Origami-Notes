package com.origaminotes.app.feature.canvas

import com.origaminotes.app.feature.editor.NoteMenu
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.common.Fill
import com.origaminotes.app.ui.common.pane
import com.origaminotes.app.ui.theme.MarkColors
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType

// What Draw and Whiteboard share: everything floats over the canvas as solid panes (Vision 2 —
// SourApple), round buttons in pills, the name in a pill of its own.

/** The size of a round tool button. */
val ToolSize = 48.dp

/**
 * The top row of a canvas note: back, the note's name, pin, delete — each its own pane, so the
 * canvas shows between them.
 */
@Composable
fun CanvasTopBar(
    title: String,
    onTitleChange: (String) -> Unit,
    pinned: Boolean,
    onTogglePin: () -> Unit,
    canDelete: Boolean,
    onDelete: () -> Unit,
    onExport: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = OrigamiAccents.colors
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = onBack)
        Box(
            modifier = Modifier
                .weight(1f)
                .height(ToolSize)
                .pane(Fill.surface, CircleShape)
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            BasicTextField(
                value = title,
                onValueChange = onTitleChange,
                singleLine = true,
                textStyle = OxygenType.title.copy(color = c.ink, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(c.accentInk),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.Center) {
                        if (title.isEmpty()) Text("Name", style = OxygenType.title, color = c.inkMuted)
                        field()
                    }
                }
            )
        }
        RoundButton(
            if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
            if (pinned) "Unpin" else "Pin",
            tint = if (pinned) c.attentionInk else c.ink,
            onClick = onTogglePin
        )
        NoteMenu(canDelete, onExport, onDelete) { open -> RoundButton(Icons.Default.MoreVert, "Note menu", onClick = open) }
    }
}

/** A round button on its own pane. */
@Composable
fun RoundButton(icon: ImageVector, label: String, tint: Color = OrigamiAccents.colors.ink, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(ToolSize)
            .pane(Fill.surface, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp)) }
}

/** Round tool buttons in one pill, stacked or in a row. */
@Composable
fun ToolPill(vertical: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(ToolSize / 2 + 4.dp)
    val inner = modifier.pane(Fill.surface, shape).padding(4.dp)
    if (vertical) Column(inner, verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
    else Row(inner, horizontalArrangement = Arrangement.spacedBy(2.dp)) { content() }
}

/**
 * A tool in a pill. The chosen one sits on `accent-soft` with its icon in `accent-ink` — a fill
 * alone never carries a state, so the icon changes too. [swatch] shows the tool's current colour.
 */
@Composable
fun ToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    swatch: Color? = null,
    enabled: Boolean = true,
    /** Degrees: a square turned 45° is the diamond. */
    rotation: Float = 0f
) {
    val c = OrigamiAccents.colors
    Box(
        modifier = Modifier
            .size(ToolSize)
            .background(if (selected) c.accentSoft else Color.Transparent, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.38f),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) c.accentInk else c.ink, modifier = Modifier.size(22.dp).rotate(rotation))
        if (swatch != null) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 7.dp)
                    .size(width = 16.dp, height = 3.dp)
                    .background(swatch, RoundedCornerShape(2.dp))
            )
        }
    }
}

/** Undo and redo, bottom left. */
@Composable
fun HistoryPill(canUndo: Boolean, canRedo: Boolean, onUndo: () -> Unit, onRedo: () -> Unit, modifier: Modifier = Modifier) {
    ToolPill(vertical = false, modifier = modifier) {
        ToolButton(Icons.AutoMirrored.Filled.Undo, "Undo", selected = false, onClick = onUndo, enabled = canUndo)
        ToolButton(Icons.AutoMirrored.Filled.Redo, "Redo", selected = false, onClick = onRedo, enabled = canRedo)
    }
}

/** The ink colours on offer: black and white first, then the nine `mark-*`. */
val InkColors: List<Int> = listOf(0xFF10221C.toInt(), 0xFFFFFFFF.toInt()) + MarkColors.map { it.toArgb() }

/**
 * Colour and thickness for a tool: what a second tap on the tool opens. Either part can be left
 * out ([onPick] or [onWidth] null).
 */
@Composable
fun InkPanel(
    title: String,
    color: Int?,
    onPick: ((Int) -> Unit)?,
    width: Float?,
    widthRange: ClosedFloatingPointRange<Float> = 2f..40f,
    onWidth: ((Float) -> Unit)?,
    alpha: Float? = null,
    onAlpha: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = OrigamiAccents.colors
    Column(
        modifier = modifier
            .widthIn(max = 300.dp)
            .pane(Fill.surface, RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, style = OxygenType.overline, color = c.inkMuted)
        if (onPick != null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InkColors.chunked(6).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { swatch ->
                            val on = swatch == color
                            Box(
                                Modifier
                                    .size(if (on) 34.dp else 30.dp)
                                    .background(Color(swatch), CircleShape)
                                    .border(if (on) 2.dp else 1.dp, if (on) c.accentInk else c.line, CircleShape)
                                    .clickable { onPick(swatch) }
                            )
                        }
                    }
                }
            }
        }
        if (onWidth != null && width != null) LabelledSlider("Thickness", width, widthRange, onWidth) { "${it.toInt()}" }
        if (onAlpha != null && alpha != null) LabelledSlider("Opacity", alpha, 0.05f..1f, onAlpha) { "${(it * 100).toInt()}%" }
    }
}

@Composable
fun LabelledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onChangeFinished: (() -> Unit)? = null,
    format: (Float) -> String
) {
    val c = OrigamiAccents.colors
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = OxygenType.label, color = c.ink, modifier = Modifier.weight(1f))
            Text(format(value), style = OxygenType.caption, color = c.inkMuted)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onChangeFinished,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surfaceVariant)
        )
    }
}

/** A labelled choice in a pop-up list (a figure, an insert). */
@Composable
fun MenuRow(icon: ImageVector, label: String, selected: Boolean = false, onClick: () -> Unit) {
    val c = OrigamiAccents.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) c.accentSoft else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) c.accentInk else c.ink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = OxygenType.body, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A pop-up panel of [MenuRow]s. */
@Composable
fun MenuPanel(modifier: Modifier = Modifier, width: Dp = 220.dp, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .width(width)
            .pane(Fill.surface, RoundedCornerShape(20.dp))
            .padding(6.dp)
    ) { content() }
}
