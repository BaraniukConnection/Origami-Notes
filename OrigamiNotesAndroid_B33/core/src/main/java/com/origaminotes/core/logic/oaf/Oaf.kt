package com.origaminotes.core.logic.oaf

import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteType
import java.io.InputStream
import java.security.MessageDigest
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId

/**
 * OAF, the Oxygen Archive Format: a ZIP of a manifest, one file per block and the media they use.
 * The spec is the "OAF — Oxygen Archive Format" document; this package is Origami's side of it.
 */
object Oaf {
    const val VERSION = "1.0"
    const val MIME = "application/vnd.oxygen.oaf+zip"
    const val APP = "origami"

    /** Origami's own block: a drawing, as [com.origaminotes.core.logic.DrawingCodec] writes it. */
    const val DRAWING = "origami:drawing"
    const val BLOCK_LINK = "oaf:block/"
    const val DOCUMENT_LINK = "oaf:document/"

    fun profileOf(note: Note): String = if (NoteType.of(note) == NoteType.WHITEBOARD) "board" else "note"

    /** `Borsch.note.oaf` — a title made safe to be a file name, and the profile's double extension. */
    fun fileName(note: Note): String = "${safeName(note.title)}.${profileOf(note)}.oaf"

    fun safeName(title: String): String =
        title.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ").replace(Regex("\\s+"), " ").trim(' ', '.')
            .take(80).ifBlank { "Untitled" }

    internal fun time(ms: Long): String =
        OffsetDateTime.ofInstant(Instant.ofEpochMilli(ms), ZoneId.systemDefault()).toString()

    internal fun time(text: String?): Long? =
        runCatching { OffsetDateTime.parse(text).toInstant().toEpochMilli() }.getOrNull()

    internal fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    fun sha256(data: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) { val n = data.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
        return hex(digest.digest())
    }
}

/** What the archive needs from the device: the files notes point at. The app implements it. */
interface OafFiles {
    /** The photo, video or sound at [uri]; `null` when it is gone. */
    fun openMedia(uri: String): InputStream?
    fun mediaType(uri: String, name: String): String
    /** What to call the file at [uri] in an archive: [name], with an extension if it lacks one. */
    fun fileName(uri: String, name: String): String
    /** A link card's picture, by its file name. */
    fun openPreview(name: String): InputStream?
    /** A drawing or board as a PNG, for programs that cannot draw it themselves. */
    fun picture(note: Note): ByteArray?

    /** Keeps an imported file and returns the address a note can use. */
    fun saveMedia(name: String, mediaType: String, data: InputStream): String
    /** Keeps an imported link card's picture and returns its file name. */
    fun savePreview(data: InputStream): String
}

/** What came of an export or import, for the message at the end. */
data class OafResult(
    val notes: Int,
    val folders: Int = 0,
    /** Files that could not be read, so only their names are in the archive (or note). */
    val missingMedia: Int = 0,
    /** Written by a newer major version of the format: some content may not show. */
    val newerVersion: Boolean = false
)

/** Rows ready to be stored; ids are already the ones they will have. */
data class OafImportPlan(val folders: List<Folder>, val notes: List<Note>)
