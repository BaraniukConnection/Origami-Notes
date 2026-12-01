package com.mohamedrejeb.richeditor.utils

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextLayoutResult

/**
 * Where a tap at [press] (in the text layout's coordinates) puts the caret, the way Keep does it:
 *
 *  - right of a line's text → the end of that line's text, on that line;
 *  - left of it → the line's start;
 *  - below the last line → the end of the text;
 *  - on the text → the nearest character boundary, as the text field itself decides.
 *
 * A line's last character is often not text: the space VDS: Typer writes as a paragraph
 * separator, or the space a soft wrap broke at. The caret after it is drawn at the start of the
 * NEXT line, which is where taps right of a line used to land. It stops before that space.
 */
internal fun caretForTap(layout: TextLayoutResult, press: Offset, text: String): Int {
    if (layout.lineCount == 0 || text.isEmpty()) return 0
    if (press.y >= layout.size.height) return text.length
    val line = layout.getLineForVerticalPosition(press.y.coerceAtLeast(0f))
    val start = layout.getLineStart(line)
    var end = layout.getLineEnd(line).coerceAtMost(text.length)
    if (end > start && end < text.length && text[end - 1] == ' ') end -= 1
    return when {
        press.x >= layout.getLineRight(line) -> end
        press.x <= layout.getLineLeft(line) -> start
        else -> layout.getOffsetForPosition(press).coerceIn(start, end)
    }
}
