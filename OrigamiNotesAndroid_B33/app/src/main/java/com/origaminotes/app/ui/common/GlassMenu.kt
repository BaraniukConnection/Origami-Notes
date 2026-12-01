package com.origaminotes.app.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.origaminotes.app.ui.theme.OrigamiAccents
import kotlin.math.roundToInt

/** Menus: `radius-lg`. */
private val MenuShape = RoundedCornerShape(16.dp)

/** Between the control and its menu, and the menu and the screen's edge. */
private val MenuGap = 4.dp
private val ScreenMargin = 8.dp

/** A solid menu's lift: `elev-glass`, as for the glass one. */
private val SolidMenuElevation = 12.dp

/**
 * A drop-down menu that is glass (Vision DesignSystem 2: menus over content are frosted panes).
 *
 * Material's DropdownMenu opens in a window of its own, where nothing of the app can be blurred;
 * this one is drawn by the [DialogHost], in the app's window. Call it inside the [Box] that holds
 * the control opening it — the menu drops below that box, or above it when there is no room below
 * (the editor's tool strip sits on the keyboard).
 *
 * No scrim: a tap outside closes it, and so does Back. It takes no focus, so the keyboard stays up
 * and the selection being formatted stays selected.
 *
 * [solid]: a `surface` pane instead of glass (Vision 2 SourApple: mobile tool strips and what
 * they open stay solid).
 */
@Composable
fun BoxScope.GlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    solid: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    var anchor by remember { mutableStateOf(Rect.Zero) }
    Box(Modifier.matchParentSize().onGloballyPositioned { anchor = it.rectInRoot() })
    if (!expanded) return

    val shown = showOverlay(onDismissRequest) { MenuLayer(anchor, solid, onDismissRequest, content) }
    if (!shown) {
        // Outside a DialogHost: Material's own menu, solid.
        DropdownMenu(
            expanded = true,
            onDismissRequest = onDismissRequest,
            containerColor = OrigamiAccents.colors.surface,
            properties = PopupProperties(focusable = false),
            content = content
        )
    }
}

@Composable
private fun MenuLayer(
    anchor: Rect,
    solid: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val pane = if (solid) {
        Modifier
            .shadow(SolidMenuElevation, MenuShape)
            .background(OrigamiAccents.colors.surface, MenuShape)
    } else {
        Modifier.glass(Glass.surface, MenuShape)
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val progress by animateFloatAsState(if (visible) 1f else 0f, tween(160), label = "menu")

    // Outside the pane: a tap closes the menu and goes no further.
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } })

    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            Column(
                modifier = Modifier
                    .graphicsLayer {
                        alpha = progress
                        scaleX = 0.9f + 0.1f * progress
                        scaleY = 0.9f + 0.1f * progress
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    }
                    .then(pane)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .width(IntrinsicSize.Max)
                    .widthIn(min = 112.dp, max = 280.dp)
                    .padding(vertical = 8.dp)
            ) {
                CompositionLocalProvider(LocalContentColor provides OrigamiAccents.colors.ink) { content() }
            }
        }
    ) { measurables, constraints ->
        val pane = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val margin = ScreenMargin.roundToPx()
        val gap = MenuGap.roundToPx()
        val maxX = (constraints.maxWidth - margin - pane.width).coerceAtLeast(margin)
        val maxY = (constraints.maxHeight - margin - pane.height).coerceAtLeast(margin)

        // Start-aligned with the control; if that runs off the right, end-aligned with it.
        val x = (if (anchor.left + pane.width <= constraints.maxWidth - margin) anchor.left
                 else anchor.right - pane.width).roundToInt().coerceIn(margin, maxX)
        // Below the control; if there is no room, above it.
        val below = anchor.bottom.roundToInt() + gap
        val y = (if (below + pane.height <= constraints.maxHeight - margin) below
                 else anchor.top.roundToInt() - gap - pane.height).coerceIn(margin, maxY)

        layout(constraints.maxWidth, constraints.maxHeight) { pane.place(x, y) }
    }
}
