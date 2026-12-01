package com.origaminotes.app.ui.common

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import com.origaminotes.app.ui.theme.OxygenType

object FitTextDefaults {
    /** Largest first: what a tile tries, stepping down as the text grows or the tile shrinks. */
    val steps = listOf(
        OxygenType.display,
        OxygenType.screenTitle,
        OxygenType.title,
        OxygenType.bodyLarge,
        OxygenType.body,
        OxygenType.caption
    )
}

/**
 * [text] at the largest type step (from `display` down to `caption`) that fits the space it is
 * given, whole. Only when even the smallest step overflows does it cut the text, with an ellipsis.
 */
@Composable
fun FitText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    decoration: TextDecoration? = null,
    steps: List<TextStyle> = FitTextDefaults.steps
) {
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val chosen = remember(text, width, height, steps) {
            steps.firstOrNull { style ->
                val layout = measurer.measure(
                    text,
                    style = style,
                    constraints = Constraints(maxWidth = width.coerceAtLeast(1))
                )
                // Whole words only: a word broken mid-way does not count as fitting.
                layout.size.height <= height && !layout.hasVisualOverflow &&
                    (0 until layout.lineCount).all { line ->
                        val end = layout.getLineEnd(line, visibleEnd = true)
                        end >= text.length || end == 0 || !text[end - 1].isLetterOrDigit() ||
                            !text[end].isLetterOrDigit()
                    }
            }
        }
        val style = chosen ?: steps.last()
        val lines = if (chosen != null) Int.MAX_VALUE
        else (height / with(androidx.compose.ui.platform.LocalDensity.current) {
            style.lineHeight.toPx()
        }).toInt().coerceAtLeast(1)
        Text(
            text,
            style = style,
            color = color,
            textDecoration = decoration,
            maxLines = lines,
            overflow = TextOverflow.Ellipsis
        )
    }
}
