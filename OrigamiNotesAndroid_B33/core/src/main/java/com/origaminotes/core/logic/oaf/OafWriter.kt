package com.origaminotes.core.logic.oaf

import com.origaminotes.core.logic.BoardCodec
import com.origaminotes.core.logic.DrawingCodec
import com.origaminotes.core.logic.Markdown
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.model.Board
import com.origaminotes.core.model.Drawing
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.MediaKind
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.NoteBody
import com.origaminotes.core.model.NoteType
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Notes as an `.oaf` archive: one note (`.note.oaf`, `.board.oaf`), or everything with its folders
 * (`.oaf`, the backup).
 *
 * Every block is written for any program to read — Markdown, JSON, media files. What Markdown cannot
 * say (colours, task times) goes beside it in `extensions.origami`, with the hash of the file it
 * belongs to: if another program edits the file, the hash no longer fits and the file wins.
 */
class OafWriter private constructor(
    private val files: OafFiles,
    private val appVersion: String,
    /** Every note's stable id, for links between notes. */
    private val uids: Map<Long, String>,
    /** A backup also keeps how things are arranged, and where a file it could not read was. */
    private val backup: Boolean
) {
    private class Media(val path: String, val type: String, val sha256: String, val size: Long, val crc: Long, val open: () -> InputStream?)

    private val blocks = JSONArray()
    private val blockFiles = mutableListOf<Pair<String, ByteArray>>()
    private val media = linkedMapOf<String, Media>()
    private val mediaByRef = mutableMapOf<String, String?>()
    private var missing = 0

    companion object {
        fun writeNote(note: Note, uids: Map<Long, String>, appVersion: String, files: OafFiles, out: OutputStream): OafResult {
            val writer = OafWriter(files, appVersion, uids, backup = false)
            writer.blocksOf(note)
            val manifest = writer.manifest(Oaf.profileOf(note), note.uid, note.title, note.createdAt, note.modifiedAt)
                .put("extensions", writer.extensionsOf(note))
            val thumbnail = if (NoteType.of(note) == NoteType.WHITEBOARD) files.picture(note) else null
            writer.zip(manifest, thumbnail, out)
            return OafResult(notes = 1, missingMedia = writer.missing)
        }

        fun writeAll(folders: List<Folder>, notes: List<Note>, appVersion: String, files: OafFiles, out: OutputStream): OafResult {
            val writer = OafWriter(files, appVersion, notes.associate { it.id to it.uid }, backup = true)
            val folderUids = folders.associate { it.id to it.uid }
            val documents = JSONArray()
            notes.forEach { note ->
                val ids = writer.blocksOf(note)
                documents.put(
                    JSONObject().put("id", note.uid).put("title", note.title).put("profile", Oaf.profileOf(note))
                        .put("folder", note.folderId?.let(folderUids::get) ?: JSONObject.NULL)
                        .put("created", Oaf.time(note.createdAt)).put("modified", Oaf.time(note.modifiedAt))
                        .put("blocks", JSONArray(ids)).put("extensions", writer.extensionsOf(note))
                )
            }
            val now = System.currentTimeMillis()
            val manifest = writer.manifest("pack", UUID.randomUUID().toString(), "Origami Notes", now, now)
                .put("folders", JSONArray().apply {
                    folders.forEach { f ->
                        put(
                            JSONObject().put("id", f.uid).put("name", f.name)
                                .put("parent", f.parentId?.let(folderUids::get) ?: JSONObject.NULL).put("order", f.sortOrder)
                        )
                    }
                })
                .put("documents", documents)
            writer.zip(manifest, null, out)
            return OafResult(notes.size, folders.size, writer.missing)
        }
    }

    private fun manifest(profile: String, id: String, title: String, created: Long, modified: Long) = JSONObject()
        .put("oaf_version", Oaf.VERSION).put("profile", profile).put("id", id).put("title", title)
        .put("created", Oaf.time(created)).put("modified", Oaf.time(modified))
        .put("generator", JSONObject().put("app", "Origami Notes").put("version", appVersion))
        .put("blocks", blocks)
        .put("media", JSONArray().apply {
            media.values.forEach { put(JSONObject().put("path", it.path).put("media_type", it.type).put("sha256", it.sha256)) }
        })

    private fun extensionsOf(note: Note): JSONObject {
        val own = JSONObject().put("type", note.type)
        if (backup) own.put("pinned", note.isPinned).put("pin_size", note.pinSize).put("pin_order", note.pinOrder)
            .put("sort_order", note.sortOrder).put("last_opened", note.lastOpenedAt)
        return JSONObject().put(Oaf.APP, own)
    }

    // ── Blocks ───────────────────────────────────────────────────────────────

    /** Writes [note]'s body and returns the ids of its blocks, in order. */
    private fun blocksOf(note: Note): List<String> {
        when (NoteType.of(note).body) {
            NoteBody.DRAWING -> {
                val drawing = DrawingCodec.decode(note.blocks) ?: Drawing.blank(1080, 1920)
                val id = json(Oaf.DRAWING, JSONObject(DrawingCodec.encode(drawing)), summary = note.title.ifBlank { "Drawing" })
                val png = files.picture(note) ?: return listOf(id)
                val src = addMedia("picture:${note.uid}", Oaf.safeName(note.title) + ".png", "image/png") { png.inputStream() }
                return listOf(id, json("image", JSONObject().put("src", src).put("alt", note.title).put("preview_of", Oaf.BLOCK_LINK + id)))
            }
            NoteBody.BOARD -> {
                val board = BoardCodec.decode(note.blocks) ?: Board()
                val cards = mutableListOf<String>()
                val canvas = OafCanvas.write(
                    board,
                    cardRef = { content -> groups(content.ifEmpty { listOf(NoteBlock.Text()) }).also { cards += it }.first().let { Oaf.BLOCK_LINK + it } },
                    uidOf = uids::get
                )
                return listOf(json("canvas", canvas, summary = note.title.ifBlank { "Whiteboard" })) + cards
            }
            else -> return groups(NoteBlocks.decode(note.blocks, note.content))
        }
    }

    /** Text, tasks, quotes, code and tables next to each other are one Markdown file; the rest stand alone. */
    private fun groups(content: List<NoteBlock>): List<String> {
        val ids = mutableListOf<String>()
        val run = mutableListOf<NoteBlock>()
        fun endRun() { if (run.isNotEmpty()) ids += markdown(run.toList()); run.clear() }
        content.forEach { block ->
            when (block) {
                is NoteBlock.LinkCard -> { endRun(); ids += link(block) }
                is NoteBlock.Media -> { endRun(); ids += media(block) }
                else -> run += block
            }
        }
        endRun()
        return ids
    }

    private fun markdown(content: List<NoteBlock>): String {
        val linked = content.map { OafLinks.map(it) { id -> uids[id]?.let { uid -> Oaf.DOCUMENT_LINK + uid } } }
        val bytes = Markdown.of(linked).toByteArray()
        val own = JSONObject().put("sha256", Oaf.sha256(bytes.inputStream()))
            .put("blocks", JSONObject(NoteBlocks.encode(linked)).getJSONArray("blocks"))
        return block("note", "md", bytes).also { blocks.getJSONObject(blocks.length() - 1).put("extensions", JSONObject().put(Oaf.APP, own)) }
    }

    private fun link(card: NoteBlock.LinkCard): String {
        val image = card.image?.let { name -> addMedia("preview:$name", name, "image/jpeg") { files.openPreview(name) } }
        val o = JSONObject().put("url", card.url).put("title", card.title)
        if (image != null) o.put("image", image)
        return json("link", o, summary = card.title.ifBlank { card.url })
    }

    private fun media(block: NoteBlock.Media): String {
        // The type says which kind of block to make of it again, so it must agree with the kind.
        val kind = when (block.kind) { MediaKind.IMAGE -> "image/"; MediaKind.VIDEO -> "video/"; MediaKind.AUDIO -> "audio/" }
        val type = files.mediaType(block.uri, block.name).takeIf { it.startsWith(kind) } ?: "$kind*"
        val src = addMedia(block.uri, files.fileName(block.uri, block.name), type) { files.openMedia(block.uri) }
        if (src == null) missing++
        val o = JSONObject().put("src", src ?: JSONObject.NULL)
        if (block.kind == MediaKind.IMAGE) o.put("alt", block.name) else o.put("name", block.name).put("media_type", type)
        // Restored on this phone, the note can still find a file that was only out of reach.
        if (src == null && backup) o.put("extensions", JSONObject().put(Oaf.APP, JSONObject().put("uri", block.uri)))
        return json(if (block.kind == MediaKind.IMAGE) "image" else "attachment", o, summary = block.name)
    }

    private fun json(type: String, content: JSONObject, summary: String = ""): String =
        block(type, "json", content.toString(2).toByteArray(), summary)

    private fun block(type: String, extension: String, bytes: ByteArray, summary: String = ""): String {
        val id = "b%03d".format(blocks.length() + 1)
        val path = "blocks/$id.$extension"
        blockFiles += path to bytes
        blocks.put(JSONObject().put("id", id).put("type", type).put("path", path).apply { if (summary.isNotBlank()) put("summary", summary) })
        return id
    }

    // ── Media ────────────────────────────────────────────────────────────────

    /** Reads the file once for its size and hashes; its bytes go straight to the archive later. */
    private fun addMedia(ref: String, name: String, type: String, open: () -> InputStream?): String? = mediaByRef.getOrPut(ref) {
        val crc = CRC32()
        val digest = MessageDigest.getInstance("SHA-256")
        var size = 0L
        val read = runCatching {
            (open() ?: return@getOrPut null).use { data ->
                val buffer = ByteArray(64 * 1024)
                while (true) { val n = data.read(buffer); if (n < 0) break; crc.update(buffer, 0, n); digest.update(buffer, 0, n); size += n }
            }
        }
        if (read.isFailure) return@getOrPut null
        val sha = Oaf.hex(digest.digest())
        media.values.firstOrNull { it.sha256 == sha }?.let { return@getOrPut it.path }
        val safe = Oaf.safeName(name.ifBlank { "file" })
        val stem = safe.substringBeforeLast('.')
        val extension = safe.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        var path = "media/$safe"
        var n = 2
        while (path.lowercase() in media) path = "media/$stem-${n++}$extension"
        media[path.lowercase()] = Media(path, type, sha, size, crc.value, open)
        path
    }

    // ── The archive ──────────────────────────────────────────────────────────

    private fun zip(manifest: JSONObject, thumbnail: ByteArray?, out: OutputStream) {
        val zip = ZipOutputStream(out)
        // First and uncompressed, so the file's kind shows in its first bytes.
        stored(zip, "mimetype", Oaf.MIME.toByteArray())
        zip.entry("manifest.json") { it.write(manifest.toString(2).toByteArray()) }
        blockFiles.forEach { (path, bytes) -> zip.entry(path) { it.write(bytes) } }
        media.values.forEach { m ->
            zip.putNextEntry(storedEntry(m.path, m.size, m.crc))
            // Gone or changed since it was measured: the archive would be broken, so the export fails.
            (m.open() ?: error("${m.path} is gone")).use { it.copyTo(zip) }
            zip.closeEntry()
        }
        if (thumbnail != null) stored(zip, "meta/thumbnail.png", thumbnail)
        zip.finish()
        zip.flush()
    }

    private fun stored(zip: ZipOutputStream, path: String, bytes: ByteArray) {
        zip.putNextEntry(storedEntry(path, bytes.size.toLong(), CRC32().apply { update(bytes) }.value))
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun storedEntry(path: String, length: Long, checksum: Long) = ZipEntry(path).apply {
        method = ZipEntry.STORED
        size = length
        compressedSize = length
        crc = checksum
    }

    private fun ZipOutputStream.entry(path: String, write: (OutputStream) -> Unit) {
        putNextEntry(ZipEntry(path))
        write(this)
        closeEntry()
    }
}
