package com.mohamedrejeb.richeditor.model

import androidx.compose.ui.text.TextRange

/**
 * A link in the text (Origami, B38): what it reads, where it points and where it sits — enough to
 * edit or remove that one link later. [range] is in the text field's own indices.
 */
public data class LinkSpan(
    val text: String,
    val url: String,
    val range: TextRange,
)
