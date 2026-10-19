package com.origaminotes.app.data

import androidx.core.text.HtmlCompat

/**
 * The rich-text library's `toHtml()` escapes every non-ASCII character as a named entity
 * (`Резюме` → `&Rcy;&iecy;&zcy;…`), and its parser then drops the literal spaces sitting between
 * two such entity runs — so `Резюме на АІ` comes back as `РезюменаАІ`. Latin text is unaffected
 * because it is never escaped. Upstream fixed this, but every version carrying the fix needs a
 * newer Kotlin than this project is on.
 *
 * Storing the HTML with real UTF-8 characters instead sidesteps it entirely: with no entity runs
 * there is nothing for the parser to collapse between.
 *
 * ponytail: drop this whole file once the toolchain moves to Kotlin 2.4+ and the library upgrades.
 */
object HtmlEntities {

    private val ENTITY = Regex("&(#\\d+|#[xX][0-9a-fA-F]+|[a-zA-Z][a-zA-Z0-9]*);")

    /** Entities that carry markup meaning — decoding these would corrupt the HTML. */
    private val STRUCTURAL = setOf("lt", "gt", "amp", "quot", "apos", "nbsp")

    /**
     * Decodes character entities to the characters themselves, leaving [STRUCTURAL] ones alone.
     * Uses the platform parser rather than a hand-written table: the named set runs to thousands
     * of entries.
     */
    fun decodeCharacters(html: String): String = ENTITY.replace(html) { match ->
        val body = match.groupValues[1]
        if (body in STRUCTURAL) return@replace match.value
        val decoded = HtmlCompat.fromHtml(match.value, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
        // An unknown entity decodes to nothing or to itself; keep the original rather than lose it.
        if (decoded.isEmpty() || decoded == match.value) match.value else decoded
    }
}
