package com.origaminotes.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.core.model.NoteBlock

/**
 * Colour for a link, by kind: note links in the accent, web links in blue. Shared by the editor
 * and the Dashboard previews so a link looks the same in both.
 */
@Composable
fun rememberLinkColors(): (url: String) -> Color {
    val noteLink = OrigamiAccents.ink
    val webLink = OrigamiAccents.webLink
    return remember(noteLink, webLink) {
        { url -> if (NoteBlock.noteIdFrom(url) != null) noteLink else webLink }
    }
}
