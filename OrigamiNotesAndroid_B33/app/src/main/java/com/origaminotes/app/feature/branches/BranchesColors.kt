package com.origaminotes.app.feature.branches

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.origaminotes.app.ui.theme.OrigamiAccents

/** The lines of the tree: the guide down the side of an open folder, the dividers inside a panel (`line`). */
internal val TreeLineColor: Color
    @Composable get() = OrigamiAccents.colors.line

/** Secondary text and idle icons in the tree and in Assign Mode (`ink-muted`). */
internal val TreeTextMuted: Color
    @Composable get() = OrigamiAccents.colors.inkMuted
