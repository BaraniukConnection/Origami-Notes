package com.origaminotes.app.ui.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.toSize

/**
 * Where this layout sits in the window, whole — unlike `boundsInRoot()`, a row half scrolled out
 * of view still reports its full rectangle. Drag targets and the spotlight are measured with it.
 */
fun LayoutCoordinates.rectInRoot(): Rect = Rect(positionInRoot(), size.toSize())

/** A dashed rounded outline over the content: how a drop target and a landing slot are marked. */
fun Modifier.dashedOutline(color: Color, width: Dp, corner: Dp, dash: Float, gap: Float): Modifier =
    drawWithContent {
        drawContent()
        drawRoundRect(
            color = color,
            style = Stroke(width.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f)),
            cornerRadius = CornerRadius(corner.toPx())
        )
    }
