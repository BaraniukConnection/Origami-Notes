package com.origaminotes.app.feature.dashboard

import com.origaminotes.app.ui.theme.OrigamiMotion

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Crop169
import androidx.compose.material.icons.filled.CropPortrait
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import com.origaminotes.core.model.TaskTileSize
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.ui.common.Fill
import com.origaminotes.app.ui.common.pane
import com.origaminotes.app.ui.common.icon
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.model.PinSize
import kotlin.math.roundToInt

private fun PinSize.icon(): ImageVector = when (this) {
    PinSize.SQUARE -> Icons.Default.CropSquare
    PinSize.WIDE -> Icons.Default.Crop169
    PinSize.TALL -> Icons.Default.CropPortrait
    PinSize.FULL -> Icons.Default.Fullscreen
}

/** The four sizes a pinned note can take, offered beside its card — never off the screen. */
@Composable
fun NoteResizePicker(
    current: PinSize,
    cardBounds: Rect,
    onSelectSize: (PinSize) -> Unit
) = SizeBubbles(PinSize.entries, current, { it.label }, { it.icon() }, cardBounds, onSelectSize)

/** The four sizes a task tile can take: the same shapes as a pinned note's. */
fun TaskTileSize.icon(): ImageVector = when (this) {
    TaskTileSize.SMALL -> Icons.Default.CropSquare
    TaskTileSize.WIDE -> Icons.Default.Crop169
    TaskTileSize.TALL -> Icons.Default.CropPortrait
    TaskTileSize.FULL -> Icons.Default.Fullscreen
}

/**
 * Size bubbles: one solid pane per size in a row beside [cardBounds] (below it when there is room,
 * above when not), the current one in green. A pinned note's sizes and a task tile's.
 */
@Composable
fun <T> SizeBubbles(
    options: List<T>,
    current: T,
    label: (T) -> String,
    icon: (T) -> ImageVector,
    cardBounds: Rect,
    onSelectSize: (T) -> Unit
) {
    val density = LocalDensity.current
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = OrigamiMotion.lively(),
        label = "resize"
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // Below the card when there is room, above it when not — a tall tile near the bottom
        // would otherwise push the picker off the screen.
        val yPx = with(density) {
            val panel = 72.dp.toPx()
            val gap = 14.dp.toPx()
            val margin = 16.dp.toPx()
            val below = cardBounds.bottom + gap
            if (below + panel <= maxHeight.toPx() - margin) below
            else (cardBounds.top - gap - panel).coerceIn(margin, maxHeight.toPx() - margin - panel)
        }.roundToInt()

        Row(
            modifier = Modifier
                .offset { IntOffset(0, yPx) }
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .scale(scale),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            options.forEach { size ->
                SizeOptionPanel(
                    icon = icon(size),
                    label = label(size),
                    isSelected = size == current,
                    onClick = { onSelectSize(size) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SizeOptionPanel(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // A sub-menu over the content, so solid panes: the current size in green, the rest `surface`.
    // The current one is also bold — on light grounds the green alone would not say it.
    val shape = RoundedCornerShape(16.dp)
    val fgColor = if (isSelected) OrigamiAccents.onAccent else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = modifier
            .height(72.dp)
            .pane(if (isSelected) Fill.accent else Fill.surface, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = fgColor, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = OxygenType.micro,
            color = fgColor,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
        )
    }
}
