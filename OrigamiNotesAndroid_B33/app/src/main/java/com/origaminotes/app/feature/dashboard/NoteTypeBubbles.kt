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
import com.origaminotes.app.ui.common.Glass
import com.origaminotes.app.ui.common.glass
import com.origaminotes.app.ui.common.glassTint
import com.origaminotes.app.ui.common.icon
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.model.NoteType

/**
 * Panel of type bubbles that rises above the add button on a long press.
 *
 * Driven straight off [NoteType.offered], so a new kind appears here with no change to this file.
 */
@Composable
fun NoteTypeBubbles(
    onPick: (NoteType) -> Unit,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(160),
        label = "bubbles"
    )

    // A sub-menu floating over the content: a glass pane, `radius-xl`, discs `space-5` apart.
    val panel = RoundedCornerShape(24.dp)
    Box(modifier = modifier.scale(progress).alpha(progress).glass(Glass.surface, panel)) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NoteType.offered.forEach { option ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { onPick(option) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .glassTint(Glass.accent, CircleShape),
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
                    Text(option.label, color = MaterialTheme.colorScheme.onSurface, style = OxygenType.micro)
                }
            }
        }
    }
}
