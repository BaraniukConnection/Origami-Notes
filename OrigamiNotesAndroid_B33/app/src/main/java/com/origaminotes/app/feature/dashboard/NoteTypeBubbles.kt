package com.origaminotes.app.feature.dashboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.ui.common.Fill
import com.origaminotes.app.ui.common.pane
import com.origaminotes.app.ui.theme.OrigamiMotion
import com.origaminotes.app.ui.theme.OxygenMotion
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import com.origaminotes.app.ui.common.icon
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.model.NoteType

/**
 * ActionBubbles: the panel of note kinds that rises above the create disc on a long press —
 * `surface`, `radius-xl`, `elev-3`, 52dp `accent` discs `space-5` apart.
 *
 * Driven straight off [NoteType.offered], so a new kind appears here with no change to this file.
 */
@Composable
fun NoteTypeBubbles(
    onPick: (NoteType) -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = OrigamiMotion
    val options = NoteType.offered
    // The panel, then each bubble `stagger` apart (the sixth and on arrive with the fifth).
    val panel = remember { Animatable(0f) }
    val bubbles = remember(options.size) { List(options.size) { Animatable(0f) } }
    LaunchedEffect(panel) { panel.animateTo(1f, motion.lively()) }
    bubbles.forEachIndexed { index, anim ->
        LaunchedEffect(anim) {
            if (!motion.reduce) delay(minOf(index, 4) * OxygenMotion.STAGGER_MS.toLong())
            anim.animateTo(1f, motion.lively())
        }
    }

    // Grows out of the create disc below it: origin at the bottom centre, from 60%.
    val shape = RoundedCornerShape(24.dp)
    val panelFrom = motion.enterScale(0.6f)
    Box(
        modifier = modifier
            .graphicsLayer {
                val p = panel.value
                alpha = p.coerceIn(0f, 1f)
                scaleX = panelFrom + (1f - panelFrom) * p
                scaleY = panelFrom + (1f - panelFrom) * p
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .pane(Fill.surface, shape)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { index, option ->
                val bubbleFrom = motion.enterScale(0.6f)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .graphicsLayer {
                            val p = bubbles[index].value
                            alpha = p.coerceIn(0f, 1f)
                            scaleX = bubbleFrom + (1f - bubbleFrom) * p
                            scaleY = bubbleFrom + (1f - bubbleFrom) * p
                        }
                        .clickable { onPick(option) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(Fill.accent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            option.icon,
                            contentDescription = option.label,
                            tint = OrigamiAccents.onAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(option.label, color = OrigamiAccents.colors.ink, style = OxygenType.micro)
                }
            }
        }
    }
}
