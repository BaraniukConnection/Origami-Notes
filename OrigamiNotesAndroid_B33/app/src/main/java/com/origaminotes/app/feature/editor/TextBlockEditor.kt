package com.origaminotes.app.feature.editor

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextDecoration
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import com.mohamedrejeb.richeditor.model.RichSpanStyle
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.material3.RichTextEditor
import com.mohamedrejeb.richeditor.ui.material3.RichTextEditorDefaults
import com.origaminotes.app.ui.common.rememberLinkColors
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.logic.UrlDetector
import com.origaminotes.core.model.NoteBlock

/**
 * The live editor state of every text block on screen, keyed by block id, and which one has the
 * caret. The toolbar formats [focused]; saving reads the text back out of all of them.
 */
@Stable
class TextBlockStates {
    private val states = mutableStateMapOf<String, RichTextState>()
    var focusedId by mutableStateOf<String?>(null)

    /** The editor the caret is in, if any. */
    val focused: RichTextState? get() = focusedId?.let { states[it] }

    private val focusRequesters = mutableMapOf<String, FocusRequester>()

    fun register(blockId: String, state: RichTextState) {
        states[blockId] = state
    }

    fun registerFocus(blockId: String, requester: FocusRequester) {
        focusRequesters[blockId] = requester
    }

    /** A tap below the last line: the caret goes to the end of the note's last text block. */
    fun focusEnd(blocks: List<NoteBlock>) {
        val last = blocks.lastOrNull { it is NoteBlock.Text } ?: return
        val state = states[last.id] ?: return
        runCatching { focusRequesters[last.id]?.requestFocus() }
        state.selection = TextRange(state.annotatedString.text.length)
    }

    /**
     * The text block with the caret, cut at the caret: its id, the HTML before the caret and the
     * HTML after it. `null` when no text block has the caret. A selection is cut at its start.
     */
    fun splitFocused(): Triple<String, String, String>? {
        val id = focusedId ?: return null
        val state = states[id] ?: return null
        val html = state.toHtml()
        val length = state.annotatedString.text.length
        val at = state.selection.min.coerceIn(0, length)
        val head = RichTextState().setHtml(html).apply { if (at < length) removeTextRange(TextRange(at, length)) }.toHtml()
        val tail = RichTextState().setHtml(html).apply { if (at > 0) removeTextRange(TextRange(0, at)) }.toHtml()
        return Triple(id, head, tail)
    }

    /** [blocks] with every text block's HTML replaced by what its editor holds now. */
    fun snapshot(blocks: List<NoteBlock>): List<NoteBlock> = blocks.map { block ->
        when (block) {
            is NoteBlock.Text -> block.copy(
                html = states[block.id]?.toHtml() ?: block.html
            )
            else -> block
        }
    }

    /**
     * The plain mirror, taken from the editors themselves.
     *
     * Not from stripping `toHtml()`: `toText()` is the engine's own answer, lists and all.
     */
    fun plainText(blocks: List<NoteBlock>): String = blocks.joinToString("\n") { block ->
        when (block) {
            is NoteBlock.Text -> states[block.id]?.toText() ?: NoteBlocks.toPlainText(listOf(block))
            // Tasks and inserts never went through HTML, so the pure projection is already correct.
            else -> NoteBlocks.toPlainText(listOf(block))
        }
    }.trim()
}

/** One run of rich text. Registers its state with [states] once the block's HTML is in it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextBlockEditor(
    block: NoteBlock.Text,
    isOnlyBlock: Boolean,
    states: TextBlockStates,
    /** A link was tapped in [RichTextState]; its [RichTextState.tappedLink] says which. */
    onLinkTap: (RichTextState, String) -> Unit
) {
    val state = rememberRichTextState()
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { states.registerFocus(block.id, focus) }

    // Note links in the accent, web links in blue.
    val linkColors = rememberLinkColors()
    LaunchedEffect(state, linkColors) { state.config.linkColorFor = linkColors }

    // Typer reports link taps itself; the latest callback is read at tap time.
    val currentOnLinkTap by rememberUpdatedState(onLinkTap)
    LaunchedEffect(state) { state.onLinkClick = { url -> currentOnLinkTap(state, url) } }

    // setHtml only on first bind: re-running it on every recomposition would fight the user's
    // typing and reset the caret.
    LaunchedEffect(state) {
        state.setHtml(block.html)
        // Note links read as accent pills, not as underlined web links.
        state.config.linkTextDecoration = TextDecoration.None
        states.register(block.id, state)
    }

    // Auto-link: runs on text *and* caret changes, so a pasted address links immediately while
    // one still being typed is left alone until the caret leaves it.
    LaunchedEffect(state) {
        snapshotFlow { state.annotatedString.text to state.selection }
            .collect { (text, selection) -> autoLinkUrls(state, text, selection) }
    }

    RichTextEditor(
        state = state,
        placeholder = if (isOnlyBlock) {
            { Text("Start typing...", style = MaterialTheme.typography.bodyLarge, color = Color.Gray) }
        } else null,
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = RichTextEditorDefaults.richTextEditorColors(
            containerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        ),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .onFocusChanged { if (it.isFocused) states.focusedId = block.id }
    )
}

/**
 * Turns bare web addresses in [text] into links.
 *
 * Skips any address the caret currently sits inside — that one is probably still being typed, and
 * linking it mid-word would fight the user. Skips ranges that are already links so this can run on
 * every keystroke without looping.
 */
@OptIn(ExperimentalRichTextApi::class)
internal fun autoLinkUrls(state: RichTextState, text: String, selection: TextRange) {
    if (text.isEmpty()) return
    // Never while a range is selected: restyling under the selection made it collapse or jump.
    if (!selection.collapsed) return
    UrlDetector.detect(text).forEach { found ->
        if (selection.start in found.start..found.endExclusive) return@forEach
        val range = TextRange(found.start, found.endExclusive)
        if (state.getRichSpanStyle(range) is RichSpanStyle.Link) return@forEach
        state.addLinkToTextRange(found.url, range)
    }
}

/** Applies a link to the selection, or inserts [fallbackLabel] as the link text when there is none. */
fun RichTextState.insertLink(url: String, fallbackLabel: String) {
    if (selection.collapsed) addLink(fallbackLabel, url) else addLinkToSelection(url)
}
