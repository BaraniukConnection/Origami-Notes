package com.origaminotes.app.ui.common

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/** How long a press shows at the least: long enough for a press-in morph to reach its shape. */
private const val MinPressMs = 180L

/**
 * Whether to draw a control as pressed. Unlike [collectIsPressedAsState], a quick tap still plays
 * the whole press-in before the release: the pressed look holds for at least [MinPressMs], so a
 * tap and a slow press look the same instead of the tap showing half a morph.
 */
@Composable
fun InteractionSource.collectFullPressAsState(): State<Boolean> {
    val pressed by collectIsPressedAsState()
    val shown = remember { mutableStateOf(false) }
    var since by remember { mutableLongStateOf(0L) }
    LaunchedEffect(pressed) {
        if (pressed) {
            since = System.currentTimeMillis()
            shown.value = true
        } else if (shown.value) {
            val left = MinPressMs - (System.currentTimeMillis() - since)
            if (left > 0) delay(left)
            shown.value = false
        }
    }
    return shown
}
