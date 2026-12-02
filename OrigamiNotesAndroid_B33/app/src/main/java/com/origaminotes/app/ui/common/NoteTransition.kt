package com.origaminotes.app.ui.common

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.theme.OrigamiMotion

// Opening a note grows its Dashboard card into the editor, and closing it shrinks the editor back
// into the card: one shared bounds, keyed by the note id, on both ends.

/** The layout the whole navigation sits in; `null` outside it (previews, the widget picker). */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransition = compositionLocalOf<SharedTransitionScope?> { null }

/** The destination's own enter / exit, given by the NavHost. */
val LocalNavAnimation = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** The card's radius: the editor starts and ends with the card's corners. */
private val CardCorners = RoundedCornerShape(12.dp)

/** `spring-spatial-slow`, as dialogs and sheets open: calm, no bounce. */
@OptIn(ExperimentalSharedTransitionApi::class)
private val NoteBounds = BoundsTransform { _: Rect, _: Rect -> spring(Spring.DampingRatioNoBouncy, 300f) }

/**
 * Marks this as note [noteId] for the open/close transition — the Dashboard card on one side, the
 * editor on the other. Nothing happens without a partner (a new note, a note opened from a widget
 * or a link) or with "remove animations" on: the screens just fade.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.noteBounds(noteId: Long?): Modifier {
    val shared = LocalSharedTransition.current ?: return this
    val nav = LocalNavAnimation.current ?: return this
    if (noteId == null || OrigamiMotion.reduce) return this
    return with(shared) {
        this@noteBounds.sharedBounds(
            sharedContentState = rememberSharedContentState(key = "note-$noteId"),
            animatedVisibilityScope = nav,
            boundsTransform = NoteBounds,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(CardCorners)
        )
    }
}
