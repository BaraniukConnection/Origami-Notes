package com.origaminotes.app.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Motion 2.0 of Vision DesignSystem 2 — the `spring-*` tokens (damping ratio, stiffness; mass 1),
 * taken from Material 3 Expressive and calmed for Oxygen.
 *
 * Calm springs ([spatialFast], [spatial], [spatialSlow]) move everything and never bounce.
 * Lively ones ([livelyFast], [lively]) overshoot once, softly, and only for the create disc, what
 * grows out of it, the radial discs and the island under the thumb. Effects springs change colour
 * and opacity and never overshoot.
 *
 * With [reduce] on (the system's "remove animations": animator duration scale 0) nothing travels
 * or overshoots: every spring becomes a 150ms fade-length tween, and callers drop enter transforms.
 */
@Immutable
class OxygenMotion(val reduce: Boolean) {
    private fun <T> pick(damping: Float, stiffness: Float): FiniteAnimationSpec<T> =
        if (reduce) tween(REDUCED_MS) else spring(damping, stiffness)

    /** `spring-spatial-fast` 0.9 / 1400: press-in shape morphs, small toggles. */
    fun <T> spatialFast(): FiniteAnimationSpec<T> = pick(0.9f, 1400f)
    /** `spring-spatial` 0.9 / 700: release, chevrons, the island on scroll. */
    fun <T> spatial(): FiniteAnimationSpec<T> = pick(0.9f, 700f)
    /** `spring-spatial-slow` 0.9 / 300: dialogs, sheets. */
    fun <T> spatialSlow(): FiniteAnimationSpec<T> = pick(0.9f, 300f)

    /** `spring-lively-fast` 0.7 / 800: island squish, create-disc press. */
    fun <T> livelyFast(): FiniteAnimationSpec<T> = pick(0.7f, 800f)
    /** `spring-lively` 0.8 / 380: ActionBubbles, radial discs, + → ×. */
    fun <T> lively(): FiniteAnimationSpec<T> = pick(0.8f, 380f)

    /** `spring-effects-fast` 1 / 3800. */
    fun <T> effectsFast(): FiniteAnimationSpec<T> = pick(1f, 3800f)
    /** `spring-effects` 1 / 1600: colour of every state change. */
    fun <T> effects(): FiniteAnimationSpec<T> = pick(1f, 1600f)
    /** `spring-effects-slow` 1 / 800: the scrim. */
    fun <T> effectsSlow(): FiniteAnimationSpec<T> = pick(1f, 800f)

    /** Where an element grows from on entry: [from] normally, full size with reduced motion. */
    fun enterScale(from: Float): Float = if (reduce) 1f else from

    companion object {
        /** `stagger`, capped at five items by the callers. */
        const val STAGGER_MS = 30
        private const val REDUCED_MS = 150

        /** Reads "remove animations": the animator duration scale set to 0. */
        fun from(context: Context): OxygenMotion = OxygenMotion(
            reduce = Settings.Global.getFloat(
                context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
            ) == 0f
        )
    }
}

val LocalOxygenMotion = staticCompositionLocalOf { OxygenMotion(reduce = false) }

/** The motion tokens of the running app. */
val OrigamiMotion: OxygenMotion
    @Composable get() = LocalOxygenMotion.current
