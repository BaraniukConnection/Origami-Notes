package com.origaminotes.core.logic

import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import java.text.Normalizer

/** One search result: the note, and where it lives (`null` = Home, in no folder). */
data class SearchHit(val note: Note, val folderPath: String?)

/**
 * Search across every note, whatever folder the Dashboard shows and whatever the kind: the title
 * and the plain mirror ([Note.content], which already holds list and task text) are matched.
 *
 * Case-insensitive; every word of the query must appear (in any order). Latin accents are ignored
 * (`cafe` finds `Café`), Cyrillic letters are kept as they are — `й` and `ї` are letters of their
 * own, not `и` and `і` with a mark.
 */
object NoteSearch {

    /** Between folder names in a result's path. */
    const val PATH_SEPARATOR = " > "

    fun search(query: String, notes: List<Note>, folders: List<Folder>): List<SearchHit> {
        val words = normalize(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val byId = folders.associateBy { it.id }
        val paths = HashMap<Long, String>()
        return notes
            .filter { note ->
                val haystack = normalize(note.title) + "\n" + normalize(note.content)
                words.all { it in haystack }
            }
            .map { note ->
                val path = note.folderId?.let { id ->
                    byId[id]?.let { folder ->
                        paths.getOrPut(id) { FolderTree.path(folder, folders, PATH_SEPARATOR) }
                    }
                }
                SearchHit(note, path)
            }
    }

    /** Lower case, whitespace collapsed to single spaces, accents off Latin letters. */
    fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        val out = StringBuilder(decomposed.length)
        var lastSpace = false
        for (c in decomposed) {
            when {
                // A combining mark after a Latin letter is an accent: drop it. After any other
                // script it is part of the letter (Cyrillic й, ї), so it stays.
                Character.getType(c) == Character.NON_SPACING_MARK.toInt() -> {
                    val base = out.lastOrNull()
                    if (base == null || base.code >= LATIN_END) out.append(c)
                }
                c.isWhitespace() -> { if (!lastSpace) out.append(' '); lastSpace = true; continue }
                else -> out.append(c)
            }
            lastSpace = false
        }
        // Recompose, so a kept mark matches the precomposed letter in the other string.
        return Normalizer.normalize(out.toString().trim(), Normalizer.Form.NFC)
    }

    /** Latin, Latin-1 Supplement and Latin Extended-A/B end here. */
    private const val LATIN_END = 0x250
}
