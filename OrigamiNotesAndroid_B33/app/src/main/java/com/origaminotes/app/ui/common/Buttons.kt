package com.origaminotes.app.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType

/** The variants of Vision DesignSystem 2's Button. */
enum class ButtonVariant {
    /** The one confirming action of the screen: Accept, Create, Save. `accent` + `on-accent`. */
    Primary,
    /** Confirming but not yet valid (an empty name): a 2dp `accent-ink` ring on `surface-variant`. */
    Secondary,
    /** Dismiss: Cancel. No fill, `ink-muted`. */
    Quiet,
    /** Abort a mode (Assign → Cancel): a 1.5dp `danger-ink` ring. */
    Danger,
    /** Only the final Delete. `danger` + `on-danger`. */
    DangerFill
}

/**
 * A labelled action: `radius-lg`, the `button` style, 56dp tall (`size-row`) — a quiet one 40dp.
 * The label is a Title Case verb, one or two words. Dismissive left, confirming right.
 */
@Composable
fun OxygenButton(
    text: String,
    onClick: () -> Unit,
    variant: ButtonVariant,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val c = OrigamiAccents.colors
    val (container, content) = when (variant) {
        ButtonVariant.Primary -> c.accent to c.onAccent
        ButtonVariant.Secondary -> c.surfaceVariant to c.accentInk
        ButtonVariant.Quiet -> Color.Transparent to c.inkMuted
        ButtonVariant.Danger -> Color.Transparent to c.dangerInk
        ButtonVariant.DangerFill -> c.danger to c.onDanger
    }
    val border = when (variant) {
        ButtonVariant.Secondary -> BorderStroke(2.dp, c.accentInk)
        ButtonVariant.Danger -> BorderStroke(1.5.dp, c.dangerInk)
        else -> null
    }
    val quiet = variant == ButtonVariant.Quiet

    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(if (quiet) 40.dp else 56.dp).defaultMinSize(minWidth = 64.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            // Disabled is `opacity-disabled`, never a new colour.
            disabledContainerColor = container.copy(alpha = container.alpha * 0.38f),
            disabledContentColor = content.copy(alpha = 0.38f)
        ),
        border = border,
        contentPadding = PaddingValues(horizontal = if (quiet) 16.dp else 24.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = OxygenType.button, fontWeight = if (quiet) FontWeight.SemiBold else FontWeight.Bold)
    }
}
