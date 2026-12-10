package com.origaminotes.app.feature.editor.tasks

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.material3.RichTextEditor
import com.mohamedrejeb.richeditor.ui.material3.RichTextEditorDefaults
import com.origaminotes.app.feature.editor.FormattingToolbar
import com.origaminotes.app.feature.editor.autoLinkUrls
import com.origaminotes.app.ui.common.ButtonVariant
import com.origaminotes.app.ui.common.Fill
import com.origaminotes.app.ui.common.OxygenButton
import com.origaminotes.app.ui.common.SpotlightOverlay
import com.origaminotes.app.ui.common.pane
import com.origaminotes.app.ui.common.rectInRoot
import com.origaminotes.app.ui.common.rememberLinkColors
import com.origaminotes.app.ui.common.showOverlay
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OrigamiMotion
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.TaskImportance
import com.origaminotes.core.model.TaskTileSize

/** What a task card needs from the editor around it: links, as the note's own text has them. */
class TaskCardLinks(
    /** The description's editor gained or lost the caret: the link dialogs act on it. */
    val onEditorFocus: (RichTextState?) -> Unit,
    val onLinkNote: () -> Unit,
    val onLinkWeb: () -> Unit,
    /** A link was tapped in the description; its [RichTextState.tappedLink] says which. */
    val onLinkTap: (RichTextState, String) -> Unit
)

private val CardShape = RoundedCornerShape(24.dp)
private val CardWidth = 360.dp

/**
 * A task, opened: a small `surface` card over the board that grows out of the tapped tile
 * ([from], on `spring-spatial-slow`). It holds the title, a description written with the full
 * VDS: Typer editor and the note's own formatting bar, the importance and the tile size.
 *
 * Back or a tap outside keeps the changes, as Keep does; a new task with nothing in it is
 * simply dropped.
 */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun TaskCard(
    task: NoteBlock.Task,
    isNew: Boolean,
    from: Rect,
    links: TaskCardLinks,
    onSave: (NoteBlock.Task) -> Unit,
    onDelete: () -> Unit,
    onDiscard: () -> Unit
) {
    var title by remember(task.id) { mutableStateOf(task.text) }
    var importance by remember(task.id) { mutableStateOf(task.importance) }
    var size by remember(task.id) { mutableStateOf(TaskTileSize.of(task)) }
    val description = rememberRichTextState()
    val linkColors = rememberLinkColors()
    var descriptionFocused by remember { mutableStateOf(false) }

    LaunchedEffect(description) {
        description.setHtml(task.description)
        description.config.linkTextDecoration = TextDecoration.None
    }
    LaunchedEffect(description, linkColors) { description.config.linkColorFor = linkColors }
    val currentLinks by rememberUpdatedState(links)
    LaunchedEffect(description) { description.onLinkClick = { url -> currentLinks.onLinkTap(description, url) } }
    LaunchedEffect(description) {
        snapshotFlow { description.annotatedString.text to description.selection }
            .collect { (text, selection) -> autoLinkUrls(description, text, selection) }
    }

    fun close() {
        links.onEditorFocus(null)
        val html = if (description.toText().isBlank()) "" else description.toHtml()
        val edited = task.copy(
            text = title.trim(),
            description = html,
            importance = importance,
            size = size
        )
        if (isNew && edited.text.isEmpty() && html.isEmpty()) onDiscard() else onSave(edited)
    }

    showOverlay(onDismiss = ::close) {
        val motion = OrigamiMotion
        val progress = remember { Animatable(0f) }
        LaunchedEffect(Unit) { progress.animateTo(1f, motion.spatialSlow()) }
        var card by remember { mutableStateOf(Rect.Zero) }

        SpotlightOverlay(cardBounds = Rect.Zero, onDismiss = ::close)
        Column(Modifier.fillMaxSize().imePadding()) {
            Box(
                Modifier.fillMaxWidth().weight(1f).padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = CardWidth)
                        .fillMaxWidth()
                        .onGloballyPositioned { card = it.rectInRoot() }
                        .graphicsLayer {
                            // Out of the tile: from its centre and its width, to the card's own.
                            val p = progress.value
                            val ready = card != Rect.Zero && from != Rect.Zero && !motion.reduce
                            alpha = if (card == Rect.Zero) 0f else p.coerceIn(0f, 1f)
                            if (ready) {
                                val start = (from.width / card.width).coerceIn(0.2f, 1f)
                                val scale = start + (1f - start) * p
                                scaleX = scale
                                scaleY = scale
                                translationX = (from.center.x - card.center.x) * (1f - p)
                                translationY = (from.center.y - card.center.y) * (1f - p)
                            }
                        }
                        .pane(Fill.surface, CardShape)
                        .pointerInput(Unit) { detectTapGestures { } }
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val c = OrigamiAccents.colors
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        textStyle = OxygenType.screenTitle.copy(color = c.ink),
                        cursorBrush = SolidColor(c.accentInk),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { field ->
                            if (title.isEmpty()) Text("What needs doing?", style = OxygenType.screenTitle, color = c.inkMuted)
                            field()
                        }
                    )

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 96.dp, max = 240.dp)
                            .border(1.dp, if (descriptionFocused) c.accentInk else c.line, RoundedCornerShape(12.dp))
                            .verticalScroll(rememberScrollState())
                    ) {
                        RichTextEditor(
                            state = description,
                            placeholder = { Text("Description", style = OxygenType.body, color = c.inkMuted) },
                            textStyle = OxygenType.body.copy(color = c.ink),
                            colors = RichTextEditorDefaults.richTextEditorColors(
                                containerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged {
                                    descriptionFocused = it.isFocused
                                    links.onEditorFocus(if (it.isFocused) description else null)
                                }
                        )
                    }

                    ChoiceRow("Importance", TaskImportance.entries, importance, { it.label }) { importance = it }
                    ChoiceRow("Size", TaskTileSize.entries, size, { it.label }) { size = it }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isNew) {
                            TextButton(onClick = { links.onEditorFocus(null); onDelete() }) {
                                Icon(Icons.Default.Delete, null, tint = c.dangerInk, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Delete", color = c.dangerInk, style = OxygenType.button)
                            }
                        }
                        OxygenButton(text = if (isNew) "Add" else "Done", variant = ButtonVariant.Primary, onClick = ::close)
                    }
                }
            }
            // The note's own formatting bar, on the keyboard, while the description has the caret.
            if (descriptionFocused) {
                FormattingToolbar(
                    focusedState = description,
                    onLinkNote = links.onLinkNote,
                    onLinkWeb = links.onLinkWeb
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceRow(label: String, options: List<T>, selected: T, name: (T) -> String, onPick: (T) -> Unit) {
    val c = OrigamiAccents.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = c.inkMuted, style = OxygenType.label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                val on = option == selected
                val outline = (option as? TaskImportance)?.let { importanceOutline(it) }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (on) c.accentSoft else c.surfaceVariant,
                    modifier = Modifier
                        .then(if (outline != null) Modifier.border(1.5.dp, outline, RoundedCornerShape(10.dp)) else Modifier)
                        .clickable { onPick(option) }
                ) {
                    Text(
                        name(option),
                        color = if (on) c.ink else c.inkMuted,
                        style = if (on) OxygenType.label else OxygenType.body,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
