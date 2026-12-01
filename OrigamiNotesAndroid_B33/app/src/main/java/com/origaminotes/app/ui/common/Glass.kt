package com.origaminotes.app.ui.common

import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.theme.LocalIsDarkTheme
import com.origaminotes.app.ui.theme.OrigamiAccents
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

// Glass, Vision DesignSystem 2: the material of everything that floats over content. A flat
// frosted pane — the content behind blurred by `glass-blur`, a 50% `glass-*` fill over it and the
// plain `elev-glass` shadow. No rim, no shine. What rests on the ground (cards, rows) stays solid.

/** `glass-blur`. */
val GlassBlur = 25.dp

/** `scrim-blur`: enough to push the content back, not enough to lose your place. */
val ScrimBlur = 4.dp

/**
 * The content glass on this screen blurs. A screen marks its content with `Modifier.haze(state)`
 * and provides the state here; glass drawn without one is solid.
 */
val LocalGlassSource = compositionLocalOf<HazeState?> { null }

/**
 * Whether glass can blur here. Without backdrop blur (before Android 12) the design system asks
 * for the solid fallback instead; so does battery saver, the closest thing Android has to the
 * "reduce transparency" setting.
 */
@Composable
fun glassAvailable(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            context.getSystemService(PowerManager::class.java)?.isPowerSaveMode != true
    }
}

/** One glass material: its 50% fill, and the solid colour it falls back to. */
class GlassFill(val glass: Color, val solid: Color)

/** The materials of the design system, for the active theme. */
object Glass {
    /** `glass-surface`: the island's tab pieces, menus, panels, dialogs. */
    val surface: GlassFill
        @Composable get() = OrigamiAccents.colors.let { GlassFill(it.glassSurface, it.surface) }

    /** `glass-accent`: the create disc, bubble discs, the accent radial action. */
    val accent: GlassFill
        @Composable get() = OrigamiAccents.colors.let { GlassFill(it.glassAccent, it.accent) }

    /** `glass-danger`: Delete in the radial menu. */
    val danger: GlassFill
        @Composable get() = OrigamiAccents.colors.let { GlassFill(it.glassDanger, it.danger) }

    /** `glass-attention`: Pin in the radial menu. */
    val attention: GlassFill
        @Composable get() = OrigamiAccents.colors.let { GlassFill(it.glassAttention, it.attention) }

    /**
     * A neutral radial action: quiet glass in dark; in light the green glass, which is what
     * keeps the ring readable over a pale page.
     */
    val radialNeutral: GlassFill
        @Composable get() = if (LocalIsDarkTheme.current) surface else accent
}

/** Content colour on [Glass.radialNeutral]. */
val radialNeutralContent: Color
    @Composable get() = if (LocalIsDarkTheme.current) OrigamiAccents.ink else OrigamiAccents.onAccent

/**
 * Draws this element as glass of [fill] in [shape]: the screen's content blurred behind it, the
 * fill over that, the `elev-glass` shadow under it. Where glass is not available it is the solid
 * fallback with the same shadow — never something that depends on the blur to be read.
 *
 * [elevated] off for a piece that sits inside another glass piece (its own shadow would show
 * through the pane around it).
 */
@Composable
fun Modifier.glass(fill: GlassFill, shape: Shape, elevated: Boolean = true): Modifier {
    val source = LocalGlassSource.current
    val blur = source != null && glassAvailable()
    val shadowColor = if (LocalIsDarkTheme.current) Color.Black else GlassShadowLight
    val lifted = if (elevated) {
        shadow(GlassElevation, shape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
    } else this
    return if (blur) {
        lifted.clip(shape).hazeChild(
            state = source!!,
            style = HazeStyle(
                backgroundColor = OrigamiAccents.colors.bg,
                tint = HazeTint(fill.glass),
                blurRadius = GlassBlur,
                noiseFactor = 0f
            )
        )
    } else {
        lifted.background(fill.solid, shape)
    }
}

/**
 * A fill that sits on another glass pane rather than on the content — a bubble's disc inside the
 * bubble panel. The pane already blurs; this only tints, and turns solid where glass is off.
 */
@Composable
fun Modifier.glassTint(fill: GlassFill, shape: Shape): Modifier {
    val blur = LocalGlassSource.current != null && glassAvailable()
    return background(if (blur) fill.glass else fill.solid, shape)
}

/** `elev-glass`, as an Android elevation. */
private val GlassElevation: Dp = 12.dp

/** The light theme's shadows are green-black (`#10221c`), not black. */
private val GlassShadowLight = Color(0xFF10221C)
