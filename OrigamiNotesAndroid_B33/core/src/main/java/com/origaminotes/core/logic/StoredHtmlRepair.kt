package com.origaminotes.core.logic

import com.mohamedrejeb.ksoup.entities.KsoupEntities
import org.json.JSONObject

/**
 * Before B33, VDS: Typer wrote every non-ASCII letter as a named entity (`Резюме` →
 * `&Rcy;&iecy;…`), and reading that back dropped the spaces between words. The encoder now keeps
 * real UTF-8; this rewrites HTML stored before that, once, so no reader ever sees entity runs.
 */
object StoredHtmlRepair {

    private val ENTITY = Regex("&(#\\d+|#[xX][0-9a-fA-F]+|[a-zA-Z][a-zA-Z0-9]*);")

    /** Entities that carry markup meaning — decoding these would corrupt the HTML. */
    private val STRUCTURAL = setOf("lt", "gt", "amp", "quot", "apos", "nbsp")
    private val MARKUP_CHARS = setOf("&", "<", ">", "\"", "'", " ")

    /** Character entities become the characters themselves; markup ones are left alone. */
    fun decodeCharacters(html: String): String = ENTITY.replace(html) { match ->
        if (match.groupValues[1] in STRUCTURAL) return@replace match.value
        val decoded = KsoupEntities.decodeHtml(match.value)
        // Unknown entities decode to themselves; numeric ones may spell a markup character.
        if (decoded.isEmpty() || decoded == match.value || decoded in MARKUP_CHARS) match.value else decoded
    }

    /**
     * [Note.blocks][com.origaminotes.core.model.Note.blocks] with every text block's HTML decoded,
     * or null when nothing changes — including JSON that does not parse, which is left as it is.
     * Only the `html` fields are touched; everything else is written back as it was read.
     */
    fun repairBlocks(json: String?): String? {
        if (json.isNullOrBlank() || '&' !in json) return null
        return try {
            val root = JSONObject(json)
            val blocks = root.getJSONArray("blocks")
            var changed = false
            for (i in 0 until blocks.length()) {
                val block = blocks.getJSONObject(i)
                val html = block.optString("html", "")
                if (html.isEmpty()) continue
                val decoded = decodeCharacters(html)
                if (decoded != html) {
                    block.put("html", decoded)
                    changed = true
                }
            }
            if (changed) root.toString() else null
        } catch (e: Exception) {
            null
        }
    }
}
