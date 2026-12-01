package com.origaminotes.app.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.graphicsLayer
import com.origaminotes.app.ui.theme.OrigamiMotion
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Between two discs leaving the finger. */
private const val RADIAL_STAGGER_MS = 20L

/** Distance of the radial buttons from their centre, and their size. */
private val RadialRadius = 90.dp
private val RadialButtonSize = 60.dp

/**
 * One button of a long-press ring. [angle] is in degrees, clockwise from three o'clock — so 90 is
 * straight down and 225 is up-left. [label] is not drawn; it is what a screen reader says.
 */
class RadialAction(
    val icon: ImageVector,
    val label: String,
    val angle: Double,
    val fill: Color,
    val content: Color,
    val onClick: () -> Unit
)

/**
 * The ring of buttons a long press opens around [anchor]: 60dp solid discs (`elev-2`), 90dp out.
 * The whole ring stays on the screen — the centre moves in from any edge the ring would cross,
 * while the pressed card stays lit where it is.
 *
 * The discs fly out of the touch point along their own angle, from 40%, in list order (Delete is
 * first) 20ms apart, on `spring-lively`. With reduced motion they only fade in, in place.
 */
@Composable
fun RadialMenu(anchor: Offset, actions: List<RadialAction>) {
    val density = LocalDensity.current
    val radiusPx = with(density) { RadialRadius.toPx() }
    val halfButtonPx = with(density) { (RadialButtonSize / 2).toPx() }
    val reachPx = radiusPx + halfButtonPx + with(density) { 8.dp.toPx() }

    val motion = OrigamiMotion
    val progress = remember(actions.size) { List(actions.size) { Animatable(0f) } }
    progress.forEachIndexed { index, anim ->
        LaunchedEffect(anim) {
            if (!motion.reduce) delay(index * RADIAL_STAGGER_MS)
            anim.animateTo(1f, motion.lively())
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val center = Offset(
            x = anchor.x.coerceIn(reachPx, (widthPx - reachPx).coerceAtLeast(reachPx)),
            y = anchor.y.coerceIn(reachPx, (heightPx - reachPx).coerceAtLeast(reachPx))
        )

        actions.forEachIndexed { index, action ->
            val radians = Math.toRadians(action.angle)
            val anim = progress[index]
            IconButton(
                onClick = action.onClick,
                modifier = Modifier
                    .offset {
                        // From the touch point out along the disc's own angle.
                        val travel = if (motion.reduce) 1f else anim.value
                        IntOffset(
                            x = (center.x + radiusPx * travel * cos(radians) - halfButtonPx).roundToInt(),
                            y = (center.y + radiusPx * travel * sin(radians) - halfButtonPx).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        val p = anim.value
                        alpha = p.coerceIn(0f, 1f)
                        val from = motion.enterScale(0.4f)
                        scaleX = from + (1f - from) * p
                        scaleY = from + (1f - from) * p
                    }
                    .size(RadialButtonSize)
                    .pane(action.fill, CircleShape, Elevation.Two)
            ) {
                Icon(action.icon, contentDescription = action.label, tint = action.content, modifier = Modifier.size(26.dp))
            }
        }
    }
}

/**
 * The ring for a note on the Dashboard. Every note: Delete up-left, Pin up-right, Folder
 * down-left. Pinned notes also get Move straight down and Resize down-right — size and order are
 * things only pinned notes have.
 */
@Composable
fun NoteRadialMenu(
    anchor: Offset,
    isPinned: Boolean,
    onDelete: () -> Unit,
    onFolder: () -> Unit,
    onPin: () -> Unit,
    onMove: () -> Unit,
    onResize: () -> Unit
) {
    val neutral = Fill.radialNeutral
    val onNeutral = radialNeutralContent
    RadialMenu(
        anchor = anchor,
        actions = buildList {
            add(deleteAction(onDelete))
            add(
                RadialAction(
                    icon = if (isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                    label = if (isPinned) "Unpin" else "Pin",
                    angle = 315.0,
                    fill = Fill.attention,
                    content = OrigamiAccents.colors.onAttention,
                    onClick = onPin
                )
            )
            add(RadialAction(Icons.Default.Folder, "Folder", 135.0, neutral, onNeutral, onFolder))
            if (isPinned) {
                add(RadialAction(Icons.Default.OpenWith, "Move", 90.0, neutral, onNeutral, onMove))
                add(RadialAction(Icons.Default.AspectRatio, "Resize", 45.0, neutral, onNeutral, onResize))
            }
        }
    )
}

/** The ring for a row of the Branches tree, folder or note: Delete up-left, Rename up-right. */
@Composable
fun RenameDeleteRadialMenu(anchor: Offset, onRename: () -> Unit, onDelete: () -> Unit) {
    RadialMenu(
        anchor = anchor,
        actions = listOf(
            deleteAction(onDelete),
            RadialAction(Icons.Default.Edit, "Rename", 315.0, Fill.accent, OrigamiAccents.onAccent, onRename)
        )
    )
}

/** Delete: always `danger`, always up-left, so muscle memory works in every app. */
@Composable
private fun deleteAction(onDelete: () -> Unit) =
    RadialAction(Icons.Default.Delete, "Delete", 225.0, Fill.danger, OrigamiAccents.colors.onDanger, onDelete)
