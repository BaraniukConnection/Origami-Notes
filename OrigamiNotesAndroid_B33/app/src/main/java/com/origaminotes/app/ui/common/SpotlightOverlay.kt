package com.origaminotes.app.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OrigamiMotion

/**
 * The `scrim` under a long-press menu, the create bubbles or a dialog: a plain dim layer (mobile
 * apps have no blur), fading in on `spring-effects-slow`. [cardBounds] — the card or row
 * a long press landed on — is cut out and stays sharp, so it is clear what the menu acts on;
 * `Rect.Zero` covers everything. A tap anywhere on it dismisses.
 */
@Composable
fun SpotlightOverlay(cardBounds: Rect, onDismiss: () -> Unit) {
    val cornerPx = with(LocalDensity.current) { 12.dp.toPx() }
    val scrim = OrigamiAccents.colors.scrim

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, OrigamiMotion.effectsSlow(), label = "scrim")

    // The whole screen minus the spotlit card: what the scrim is allowed to cover.
    val holed = remember(cardBounds, cornerPx) {
        GenericShape { size, _ ->
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            if (cardBounds != Rect.Zero) addRoundRect(RoundRect(cardBounds, CornerRadius(cornerPx)))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                this.alpha = alpha
                shape = holed
                clip = true
            }
            // The layer's clip already leaves the card out.
            .drawBehind { drawRect(scrim) }
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
    )
}

