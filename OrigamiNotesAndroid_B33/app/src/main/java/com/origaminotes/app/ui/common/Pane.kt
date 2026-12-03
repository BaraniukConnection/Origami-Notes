package com.origaminotes.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.theme.LocalIsDarkTheme
import com.origaminotes.app.ui.theme.OrigamiAccents

// Vision DesignSystem 2 — SourApple: mobile apps have no glass. What floats over content — the
// island, menus, bubbles, the radial ring, dialogs — is a solid pane (`surface`, `accent`, `tool`,
// `danger`, `attention`) lifted by an elevation token.

/** The shadow tokens, as Android elevations. */
enum class Elevation(val dp: Dp) {
    /** `elev-2`: the create disc, radial buttons, a dragged item. */
    Two(6.dp),
    /** `elev-3`: the island's tab pieces, menus, the bubble panel, dialogs. */
    Three(10.dp)
}

/** The fills of floating panes, for the active theme. */
object Fill {
    val surface: Color @Composable get() = OrigamiAccents.colors.surface
    val accent: Color @Composable get() = OrigamiAccents.colors.accent
    val danger: Color @Composable get() = OrigamiAccents.colors.danger
    val attention: Color @Composable get() = OrigamiAccents.colors.attention

    /**
     * A neutral radial action: `surface` in dark; in light the green, which is what keeps the ring
     * readable over a pale page.
     */
    val radialNeutral: Color
        @Composable get() = if (LocalIsDarkTheme.current) surface else accent
}

/** Content colour on [Fill.radialNeutral]. */
val radialNeutralContent: Color
    @Composable get() = if (LocalIsDarkTheme.current) OrigamiAccents.ink else OrigamiAccents.onAccent

/** A solid floating pane: [fill] in [shape], with the [elevation] shadow under it. */
@Composable
fun Modifier.pane(fill: Color, shape: Shape, elevation: Elevation = Elevation.Three): Modifier {
    val shadowColor = if (LocalIsDarkTheme.current) Color.Black else ShadowLight
    return shadow(elevation.dp, shape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
        .background(fill, shape)
}

/** The light theme's shadows are green-black (`#10221c`), not black. */
private val ShadowLight = Color(0xFF10221C)
