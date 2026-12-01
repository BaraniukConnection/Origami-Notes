package com.origaminotes.app.feature.branches.assign

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.ui.common.dashedOutline
import com.origaminotes.app.ui.common.icon
import com.origaminotes.app.ui.theme.OrigamiAccents

/**
 * Where a dragged item would land, drawn where it would land: a faint copy of it in a dashed slot.
 * The slot takes real space, so the rows around it part to make room, and its indent says whether
 * the drop goes beside a folder or into it.
 *
 * Always composed, shown by [visible], so it can open and close smoothly as the target moves. On
 * release ([DropPreview.animate] false) it vanishes at once: the item it stood for is already in its place.
 */
@Composable
internal fun DropSlot(
    visible: Boolean,
    preview: DropPreview,
    startPadding: Dp,
    large: Boolean = false
) {
    val accent = OrigamiAccents.ink
    val corner = if (large) 16.dp else 8.dp
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(160)) + fadeIn(tween(160)),
        exit = if (preview.animate) shrinkVertically(tween(160)) + fadeOut(tween(120)) else ExitTransition.None
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startPadding, end = 4.dp, top = 3.dp, bottom = 3.dp)
                .background(accent.copy(alpha = 0.08f), RoundedCornerShape(corner))
                .dashedOutline(accent, 1.5.dp, corner, dash = 10f, gap = 6f)
                .padding(horizontal = 12.dp, vertical = if (large) 16.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(preview.icon, null, tint = accent.copy(alpha = 0.7f), modifier = Modifier.size(if (large) 26.dp else 20.dp))
            Text(
                preview.label,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                fontSize = if (large) 20.sp else 17.sp,
                fontWeight = if (large) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
