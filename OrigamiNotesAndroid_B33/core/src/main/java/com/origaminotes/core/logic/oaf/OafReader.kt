package com.origaminotes.core.logic.oaf

import com.origaminotes.core.logic.BoardCodec
import com.origaminotes.core.logic.BoardEdit
import com.origaminotes.core.logic.DrawingCodec
import com.origaminotes.core.logic.Markdown
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.model.Board
import com.origaminotes.core.model.BoardItem
import com.origaminotes.core.model.BoardItemKind
import com.origaminotes.core.model.Drawing
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.MediaKind
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.NoteType
import com.origaminotes.core.model.PinSize
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipFile

/** Links between notes: a row number inside the app, a stable id in an archive. */
internal object OafLinks {
    private val NOTE = Regex(NoteBlock.NOTE_LINK_SCHEME + "://(\\d+)/?")
    private val DOCUMENT = Regex(Regex.escape(Oaf.DOCUMENT_LINK) + "([0-9A-Za-z-]+)")

    /** Leaves a link whose note is unknown as it is. */
    fun map(block: NoteBlock, address: (Long) -> String?): NoteBlock =
        rewrite(block, NOTE) { m -> m.groupValues[1].toLongOrNull()?.let(address) ?: m.value }

    /** A link to a note that is not here points at no note, like a link to a deleted one. */
    fun resolve(block: NoteBlock, idOf: (String) -> Long?): NoteBlock =
        rewrite(block, DOCUMENT) { m -> NoteBlock.linkTo(idOf(m.groupValues[1]) ?: 0L) }

    private fun rewrite(block: NoteBlock, pattern: Regex, to: (MatchResult) -> String): NoteBlock = when (block) {
        is NoteBlock.Text -> block.copy(html = pattern.replace(block.html, to))
        is NoteBlock.Task -> block.copy(description = pattern.replace(block.description, to))
        else -> block
    }
}

/**
 * An `.oaf` archive read into notes. Tolerant, as the spec asks: an unknown block shows its summary,
 * a missing file its name. Only a file that is no archive, or reaches outside itself, is refused.
 */
class OafReader private constructor(private val zip: ZipFile) {

    /** One note in the archive. Media still point into the archive, links still use stable ids. */
    private data class Document(
        val uid: String,
        val title: String,
        val folder: String?,
        val created: Long,
        val modified: Long,
        val own: JSONObject,
        val blocks: List<NoteBlock>,
        val drawing: Drawing?,
        val canvas: OafCanvas.Read?
    )

    private val manifest = JSONObject(text("manifest.json") ?: error("Not an Oxygen archive: it has no manifest"))
    private val blocks: Map<String, JSONObject> = manifest.optJSONArray("blocks").objects().associateBy { it.optString("id") }
    val newerVersion: Boolean = (manifest.optString("oaf_version").substringBefore('.').toIntOrNull() ?: 1) > 1

    companion object {
        /** No text file in an archive is anywhere near this; past it, it is a zip bomb. */
        private const val MAX_TEXT = 64 * 1024 * 1024

        /** Reads [file] and gives [use] the archive while it is open. */
        inline fun <T> open(file: File, use: (OafReader) -> T): T = ZipFile(file).use { use(checked(it)) }

        @PublishedApi
        internal fun checked(zip: ZipFile): OafReader {
            zip.entries().asSequence().forEach { e ->
                require(!e.name.startsWith("/") && '\\' !in e.name && e.name.split('/').none { it == ".." }) { "Unsafe path in archive: ${e.name}" }
            }
            return OafReader(zip)
        }
    }

    private val folders = manifest.optJSONArray("folders").objects().filter { it.optString("id").isNotBlank() }
    private val documents: List<Document> = run {
        val seen = mutableSetOf<String>()
        // Without `documents` the whole archive is one.
        val list = if (manifest.has("documents")) manifest.optJSONArray("documents").objects()
        else listOf(JSONObject(manifest.toString()).put("blocks", JSONArray(blocks.keys)))
        // Two documents under one id would overwrite each other: the second gets its own.
        list.map(::document).map { if (seen.add(it.uid)) it else it.copy(uid = UUID.randomUUID().toString()) }
    }

    /** Every media file the notes use: its path in the archive, name and type. */
    val media: List<Media> = run {
        val types = manifest.optJSONArray("media").objects().associateBy { it.optString("path") }
        documents.flatMap { d -> d.blocks + d.canvas?.board?.items?.mapNotNull { it.block }.orEmpty() }
            .mapNotNull { b ->
                when (b) {
                    is NoteBlock.Media -> if (isInside(b.uri)) Media(b.uri, b.name.ifBlank { b.uri.substringAfterLast('/') }, false) else null
                    is NoteBlock.LinkCard -> b.image?.let { Media(it, it.substringAfterLast('/'), true) }
                    else -> null
                }
            }
            .distinctBy { it.path }
            .map { m -> types[m.path].let { m.copy(type = it?.optString("media_type").orEmpty(), sha256 = it?.optString("sha256").orEmpty()) } }
    }

    data class Media(val path: String, val name: String, val isPreview: Boolean, val type: String = "", val sha256: String = "")

    fun openMedia(path: String): InputStream = zip.getInputStream(zip.getEntry(path))

    val missingMedia: Int = documents.sumOf { d ->
        (d.blocks + d.canvas?.board?.items?.mapNotNull { it.block }.orEmpty()).count { it is NoteBlock.Media && !isInside(it.uri) }
    }
    val noteUids: Set<String> get() = documents.map { it.uid }.toSet()

    // ── One document ─────────────────────────────────────────────────────────

    private fun document(o: JSONObject): Document {
        val own = o.optJSONObject("extensions")?.optJSONObject(Oaf.APP) ?: JSONObject()
        val ids = o.optJSONArray("blocks").let { a -> (0 until (a?.length() ?: 0)).map { a!!.optString(it) } }
        val entries = ids.mapNotNull { blocks[it] }
        val drawing = entries.firstOrNull { it.optString("type") == Oaf.DRAWING }?.let { DrawingCodec.decode(text(it.optString("path"))) }
        val canvasEntry = entries.firstOrNull { it.optString("type") == "canvas" }.takeIf { drawing == null }
        val onCards = mutableSetOf<String>()
        val canvas = canvasEntry?.let { entry ->
            runCatching { JSONObject(text(entry.optString("path")).orEmpty()) }.getOrNull()?.let { json ->
                OafCanvas.read(json) { ref ->
                    val id = ref.removePrefix(Oaf.BLOCK_LINK)
                    onCards += id
                    blocks[id]?.let(::blocksOf).orEmpty()
                }
            }
        }
        val rest = entries.filter { it !== canvasEntry && it.optString("id") !in onCards }
        val now = System.currentTimeMillis()
        val modified = Oaf.time(o.optString("modified")) ?: now
        return Document(
            uid = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            title = o.optString("title"), folder = o.optString("folder").takeIf { !o.isNull("folder") && it.isNotBlank() },
            created = Oaf.time(o.optString("created")) ?: modified, modified = modified, own = own,
            // A drawing's picture is only for programs that cannot draw it.
            blocks = if (drawing != null) emptyList() else rest.flatMap(::blocksOf),
            drawing = drawing,
            canvas = canvas
        )
    }

    private fun blocksOf(entry: JSONObject): List<NoteBlock> {
        val content = text(entry.optString("path"))
        val summary = entry.optString("summary")
        val fallback = if (summary.isBlank()) emptyList() else listOf(NoteBlock.Text(html = "<p>${Markdown.escapeHtml(summary)}</p>"))
        if (content == null) return fallback
        fun json() = runCatching { JSONObject(content) }.getOrNull()
        return when (entry.optString("type")) {
            "note", "instruction" -> own(entry, content) ?: Markdown.parse(content)
            "link" -> json()?.let { o ->
                o.optString("url").takeIf { it.isNotBlank() }?.let { url ->
                    listOf(NoteBlock.LinkCard(url = url, title = o.optString("title"), image = o.optString("image").takeIf(::isInside)))
                }
            } ?: fallback
            "image" -> json()?.let { listOf(media(it, MediaKind.IMAGE, it.optString("alt").ifBlank { summary })) } ?: fallback
            "attachment" -> json()?.let { o ->
                val name = o.optString("name").ifBlank { summary }
                when (o.optString("media_type").substringBefore('/')) {
                    "image" -> listOf(media(o, MediaKind.IMAGE, name))
                    "video" -> listOf(media(o, MediaKind.VIDEO, name))
                    "audio" -> listOf(media(o, MediaKind.AUDIO, name))
                    // Origami has no block for other files; the name says one was here.
                    else -> listOf(NoteBlock.Text(html = "<p>${Markdown.escapeHtml(name)}</p>"))
                }
            } ?: fallback
            else -> fallback
        }
    }

    /** Origami's own copy of a text block — unless the file was edited since, which makes it stale. */
    private fun own(entry: JSONObject, content: String): List<NoteBlock>? {
        val own = entry.optJSONObject("extensions")?.optJSONObject(Oaf.APP) ?: return null
        if (own.optString("sha256") != Oaf.sha256(content.toByteArray().inputStream())) return null
        val stored = own.optJSONArray("blocks") ?: return null
        // Only what a text file can hold: a file reference here would not be one of the archive's.
        return NoteBlocks.decode(JSONObject().put("blocks", stored).toString(), "")
            .filter { it !is NoteBlock.Media && it !is NoteBlock.LinkCard }
    }

    private fun media(o: JSONObject, kind: MediaKind, name: String): NoteBlock.Media {
        val src = o.optString("src").takeIf(::isInside)
        // Only a picked file's address is taken from an archive; a path into the app's storage never is.
        val before = o.optJSONObject("extensions")?.optJSONObject(Oaf.APP)?.optString("uri")?.takeIf { it.startsWith("content://") }
        return NoteBlock.Media(kind = kind, uri = src ?: before ?: "missing:file", name = name)
    }

    private fun isInside(path: String?) = path != null && path.startsWith("media/") && zip.getEntry(path) != null

    private fun text(path: String): String? {
        val entry = zip.getEntry(path) ?: return null
        val out = java.io.ByteArrayOutputStream()
        zip.getInputStream(entry).use { data ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = data.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                require(out.size() <= MAX_TEXT) { "$path is too large" }
            }
        }
        return out.toString("UTF-8")
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    // ── Into the database ────────────────────────────────────────────────────

    /**
     * The rows to store. A note or folder already here (same stable id) keeps its row and is
     * brought up to date; the rest get new rows from [nextFolderId] and [nextNoteId] on.
     * [stored] says where each media file ended up, by its path in the archive.
     */
    fun plan(
        oldFolders: List<Folder>, oldNotes: List<Note>,
        nextFolderId: Long, nextNoteId: Long,
        stored: Map<String, String>
    ): OafImportPlan {
        val foldersHere = oldFolders.associateBy { it.uid }
        var folderId = nextFolderId
        val folderIds = folders.map { it.getString("id") }.distinct().associateWith { foldersHere[it]?.id ?: folderId++ }
        // A folder inside itself would hang the tree: such a loop is cut at the top.
        val parents = folders.associate { it.getString("id") to it.optString("parent").takeIf { p -> p in folderIds } }
        fun loops(uid: String): Boolean {
            val seen = mutableSetOf(uid)
            var up = parents[uid]
            while (up != null) { if (!seen.add(up)) return true; up = parents[up] }
            return false
        }
        val newFolders = folders.distinctBy { it.getString("id") }.map { o ->
            val uid = o.getString("id")
            Folder(
                id = folderIds.getValue(uid), uid = uid, name = o.optString("name").ifBlank { "Folder" },
                parentId = parents[uid]?.takeUnless { loops(uid) }?.let(folderIds::get), sortOrder = o.optInt("order", 0)
            )
        }

        val notesHere = oldNotes.associateBy { it.uid }
        var noteId = nextNoteId
        val noteIds = documents.associate { it.uid to (notesHere[it.uid]?.id ?: noteId++) }
        fun idOf(uid: String): Long? = noteIds[uid] ?: notesHere[uid]?.id

        fun place(b: NoteBlock): NoteBlock = when (b) {
            is NoteBlock.Media -> b.copy(uri = stored[b.uri] ?: if (b.uri.startsWith("media/")) "missing:file" else b.uri)
            is NoteBlock.LinkCard -> b.copy(image = b.image?.let(stored::get))
            else -> OafLinks.resolve(b, ::idOf)
        }

        val notes = documents.map { d ->
            val old = notesHere[d.uid]
            val body = d.blocks.map(::place)
            val (type, json, text) = when {
                d.drawing != null -> Triple(NoteType.DRAW, DrawingCodec.encode(d.drawing), "")
                d.canvas != null -> {
                    val board = withRest(
                        d.canvas.board.copy(items = d.canvas.board.items.map { i ->
                            i.copy(block = i.block?.let(::place), noteId = d.canvas.links[i.id]?.let(::idOf))
                        }),
                        body
                    )
                    Triple(NoteType.WHITEBOARD, BoardCodec.encode(board), BoardEdit.plainText(board))
                }
                else -> {
                    val (kind, content) = written(NoteType.fromName(d.own.optString("type")), body)
                    Triple(kind, NoteBlocks.encode(content), NoteBlocks.toPlainText(content))
                }
            }
            val base = old ?: Note(title = "", content = "", uid = d.uid)
            base.copy(
                id = noteIds.getValue(d.uid), title = d.title, content = text, blocks = json, type = type.name,
                // A note sent on its own says nothing about folders: one already here stays put.
                folderId = if (manifest.has("documents")) d.folder?.let(folderIds::get) else old?.folderId,
                isPinned = d.own.optBoolean("pinned", base.isPinned),
                pinSize = d.own.optString("pin_size").takeIf { size -> PinSize.entries.any { it.name == size } } ?: base.pinSize,
                pinOrder = d.own.optLong("pin_order", base.pinOrder),
                sortOrder = d.own.optLong("sort_order", base.sortOrder),
                lastOpenedAt = d.own.optLong("last_opened", base.lastOpenedAt),
                createdAt = d.created, modifiedAt = d.modified
            )
        }
        return OafImportPlan(newFolders, notes)
    }

    /**
     * A task note shows only tasks and a text note only text, so a body that mixes them (written
     * elsewhere) becomes a text note with its tasks as lines.
     */
    private fun written(type: NoteType, body: List<NoteBlock>): Pair<NoteType, List<NoteBlock>> {
        val tasks = body.filterIsInstance<NoteBlock.Task>()
        val other = body.any { it !is NoteBlock.Task && !(it is NoteBlock.Text && NoteBlocks.toPlainText(listOf(it)).isBlank()) }
        return when {
            type.holdsTasks && !other -> type to tasks
            tasks.isNotEmpty() && !other -> NoteType.LIST to tasks.mapIndexed { i, t -> t.copy(order = i) }
            else -> NoteType.TEXT to body.map { b ->
                if (b is NoteBlock.Task) NoteBlock.Text(html = "<p>${if (b.done) "☑" else "☐"} ${Markdown.escapeHtml(b.text)}</p>${b.description}") else b
            }.fold(emptyList<NoteBlock>()) { all, b ->
                val last = all.lastOrNull()
                if (last is NoteBlock.Text && b is NoteBlock.Text) all.dropLast(1) + last.copy(html = last.html + b.html) else all + b
            }.let { if (it.lastOrNull() is NoteBlock.Text) it else it + NoteBlock.Text() }
        }
    }

    /** Blocks beside the canvas that no card shows are put under the board, so they are not lost. */
    private fun withRest(board: Board, rest: List<NoteBlock>): Board {
        if (rest.isEmpty()) return board
        val bounds = BoardEdit.bounds(board)
        var y = (bounds?.get(3) ?: 0f) + 48f
        return board.copy(items = board.items + rest.map { b ->
            val insert = b !is NoteBlock.Text && b !is NoteBlock.Task
            BoardItem(
                kind = if (insert) BoardItemKind.BLOCK else BoardItemKind.CARD, x = bounds?.get(0) ?: 0f, y = y, w = 240f, h = 140f,
                text = if (insert) "" else NoteBlocks.toPlainText(listOf(b)), block = b.takeIf { insert }
            ).also { y += 164f }
        })
    }
}
