package com.origaminotes.app.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import com.origaminotes.app.ui.theme.OrigamiMotion

private val DialogShape = RoundedCornerShape(24.dp)

/** `.ox-dialog`: 340dp wide, never wider than the screen allows. */
private val DialogWidth = 340.dp

/**
 * One overlay open over the app — a dialog or a menu: the full-screen layer it draws, and what Back
 * (or a tap outside, which the layer itself handles) does.
 */
@Stable
internal class OverlayEntry(val onDismiss: State<() -> Unit>, val layer: State<@Composable () -> Unit>)

/** The overlays open over the app, oldest first. */
@Stable
class DialogHostState internal constructor() {
    internal val entries = mutableStateListOf<OverlayEntry>()
}

private val LocalDialogHost = staticCompositionLocalOf<DialogHostState?> { null }

/**
 * Where the app's dialogs and menus are drawn: in the app's own window, over [content].
 *
 * Not in windows of their own: drawn here they share the app's theme, insets and keyboard, a menu
 * can be placed against the control that opened it, and none of them takes focus from the editor.
 */
@Composable
fun DialogHost(content: @Composable () -> Unit) {
    val host = remember { DialogHostState() }
    CompositionLocalProvider(LocalDialogHost provides host) {
        Box(Modifier.fillMaxSize()) {
            content()
            host.entries.forEach { entry ->
                key(entry) {
                    BackHandler { entry.onDismiss.value() }
                    entry.layer.value()
                }
            }
        }
    }
}

/**
 * Shows [layer] over the whole app for as long as this stays in composition. Returns false — and
 * shows nothing — outside a [DialogHost], where the caller falls back to a window of its own.
 */
@Composable
internal fun showOverlay(onDismiss: () -> Unit, layer: @Composable () -> Unit): Boolean {
    val host = LocalDialogHost.current ?: return false
    val dismiss = rememberUpdatedState(onDismiss)
    val content = rememberUpdatedState(layer)
    val entry = remember { OverlayEntry(dismiss, content) }
    DisposableEffect(host, entry) {
        host.entries.add(entry)
        onDispose { host.entries.remove(entry) }
    }
    return true
}

/**
 * A dialog's layer: the scrim, and the `surface` pane centred above the keyboard. It settles from
 * 96% with a fade on `spring-spatial-slow` — no overshoot: a dialog asks, it doesn't perform.
 */
@Composable
private fun DialogLayer(onDismiss: () -> Unit, body: @Composable () -> Unit) {
    val motion = OrigamiMotion
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val progress by animateFloatAsState(if (visible) 1f else 0f, motion.spatialSlow(), label = "dialog")
    val from = motion.enterScale(0.96f)

    SpotlightOverlay(cardBounds = Rect.Zero, onDismiss = onDismiss)
    Box(Modifier.fillMaxSize().imePadding().padding(16.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .widthIn(max = DialogWidth)
                .graphicsLayer {
                    alpha = progress.coerceIn(0f, 1f)
                    val scale = from + (1f - from) * progress
                    scaleX = scale
                    scaleY = scale
                }
                .pane(Fill.surface, DialogShape)
                // A tap on the pane is not a tap on the scrim behind it.
                .pointerInput(Unit) { detectTapGestures { } }
        ) { body() }
    }
}

/**
 * A short, blocking question (Vision DesignSystem 2 Dialog): `radius-xl`, `space-6` padding, the
 * title, one field or one sentence, then the actions bottom-right — dismiss, then confirm. It is
 * a solid `surface` pane (`elev-3`) over the scrim; a tap outside or Back dismisses.
 *
 * The same slots as Material's AlertDialog, so call sites read alike.
 */
@Composable
fun OxygenDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null
) {
    val body: @Composable () -> Unit = { DialogBody(confirmButton, dismissButton, title, text) }
    val shown = showOverlay(onDismissRequest) { DialogLayer(onDismissRequest, body) }
    if (!shown) {
        // Outside a DialogHost (previews, tests): a plain window and a solid pane.
        Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false)) {
            Box(
                Modifier
                    .padding(16.dp)
                    .widthIn(max = DialogWidth)
                    .pane(Fill.surface, DialogShape)
            ) { body() }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogBody(
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)?,
    title: (@Composable () -> Unit)?,
    text: (@Composable () -> Unit)?
) {
    CompositionLocalProvider(LocalContentColor provides OrigamiAccents.colors.ink) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            title?.invoke()
            if (text != null) ProvideTextStyle(OxygenType.body) { text() }
            // Flows onto a second line rather than squeezing: three actions (Delete, Cancel,
            // Save) do not fit one row of a phone dialog in every language.
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dismissButton?.invoke()
                confirmButton()
            }
        }
    }
}
