package com.mohamedrejeb.richeditor.utils

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange

/**
 * The selection a long-press drag means: from the word the finger went down on ([anchor]) to the
 * word the finger is on [now] — on the line the finger is on.
 *
 * The text field works this out itself, but at a line's end it goes wrong: right of a line's text
 * the offset under the finger is past the paragraph separator (or the space a wrap broke at), so
 * the selection's end jumped onto the next line, and the word boundaries around that separator
 * moved its start to the end of the line too. Here the finger's offset never leaves its line
 * ([caretForTap]), and the start stays on the word that was pressed.
 *
 * A selection grown backwards keeps the pressed word's end as its anchor (start > end), as the
 * text field's own does, so the handles stay the right way round.
 */
internal fun selectionUnderFinger(layout: TextLayoutResult, anchor: TextRange, now: Offset, text: String): TextRange {
    val at = caretForTap(layout, now, text)
    return when {
        at >= anchor.max -> TextRange(anchor.min, wordEnd(layout, at, text))
        at <= anchor.min -> TextRange(anchor.max, wordStart(layout, at, text))
        else -> TextRange(anchor.min, anchor.max)
    }
}

/** The word the finger went down on, within its line; an empty spot gives the caret there. */
internal fun wordUnderFinger(layout: TextLayoutResult, down: Offset, text: String): TextRange {
    val at = caretForTap(layout, down, text)
    if (text.isEmpty()) return TextRange(0)
    val word = layout.getWordBoundary(at.coerceIn(0, text.length))
    val (start, end) = lineText(layout, at, text)
    return TextRange(word.start.coerceIn(start, end), word.end.coerceIn(start, end))
}

private fun wordEnd(layout: TextLayoutResult, at: Int, text: String): Int {
    if (at >= text.length) return text.length
    val (_, end) = lineText(layout, at, text)
    // At a word's very end the boundary is that word's: the finger is still on it.
    return layout.getWordBoundary(at).end.coerceIn(at, end)
}

private fun wordStart(layout: TextLayoutResult, at: Int, text: String): Int {
    if (at <= 0) return 0
    val (start, _) = lineText(layout, at, text)
    return layout.getWordBoundary(at).start.coerceIn(start, at)
}

/** The text of the line [offset] is on: its start, and its end before a trailing separator. */
private fun lineText(layout: TextLayoutResult, offset: Int, text: String): Pair<Int, Int> {
    val line = layout.getLineForOffset(offset.coerceIn(0, text.length))
    val start = layout.getLineStart(line)
    var end = layout.getLineEnd(line).coerceAtMost(text.length)
    if (end > start && end < text.length && text[end - 1] == ' ') end -= 1
    return start to end
}
