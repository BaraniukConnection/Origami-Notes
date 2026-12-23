package com.origaminotes.app.files

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.origaminotes.core.logic.oaf.Oaf
import com.origaminotes.core.model.MediaKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.security.DigestInputStream
import java.security.MessageDigest

/**
 * The OrigamiNotes folder: where media goes when the user asked for it to be kept there. The place
 * is chosen once in the system's own picker, so the app never needs access to all files.
 */
object MediaFolder {

    private const val NAME = "OrigamiNotes"

    /** Where the picker opens. The top of the storage, its own first choice, cannot be picked. */
    val Documents: Uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents")

    /** Keeps access to the picked place and finds or makes the folder in it. */
    fun choose(context: Context, tree: Uri): Uri {
        val resolver = context.contentResolver
        resolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val root = DocumentsContract.buildDocumentUriUsingTree(tree, rootId)
        if (displayName(context, root) == NAME) return root
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId)
        resolver.query(children, arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE), null, null, null)?.use { c ->
            while (c.moveToNext()) {
                if (c.getString(1) == NAME && c.getString(2) == Document.MIME_TYPE_DIR) return DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0))
            }
        }
        return DocumentsContract.createDocument(resolver, root, Document.MIME_TYPE_DIR, NAME) ?: error("The folder could not be made")
    }

    fun create(context: Context, folder: Uri, name: String, type: String): Uri? =
        DocumentsContract.createDocument(context.contentResolver, folder, type.ifBlank { "application/octet-stream" }, name)

    /**
     * Copies [source] into [folder] and reads the copy back to be sure it is whole. Returns the
     * copy, or `null` — with nothing left behind — when it could not be made.
     */
    suspend fun copy(context: Context, folder: Uri, source: Uri, name: String, kind: MediaKind): Uri? = withContext(Dispatchers.IO) {
        var target: Uri? = null
        try {
            val type = DeviceFiles.typeOf(context, source, name).ifBlank {
                when (kind) { MediaKind.IMAGE -> "image/jpeg"; MediaKind.VIDEO -> "video/mp4"; MediaKind.AUDIO -> "audio/mpeg" }
            }
            val resolver = context.contentResolver
            val data = DeviceFiles.open(context, source) ?: return@withContext null
            val digest = MessageDigest.getInstance("SHA-256")
            data.use { raw ->
                val copy = create(context, folder, DeviceFiles.nameWithExtension(context, source, name), type) ?: return@withContext null
                target = copy
                resolver.openOutputStream(copy)!!.use { out ->
                    val input = DigestInputStream(raw, digest)
                    val buffer = ByteArray(256 * 1024)
                    while (true) { ensureActive(); val n = input.read(buffer); if (n < 0) break; out.write(buffer, 0, n) }
                }
            }
            val written = resolver.openInputStream(target!!)!!.use(Oaf::sha256)
            check(written == digest.digest().joinToString("") { "%02x".format(it) }) { "The copy differs from the original" }
            target
        } catch (e: Exception) {
            target?.let { delete(context, it) }
            if (e is CancellationException) throw e
            null
        }
    }

    /** Whether the file is gone. Not every place lets an app delete from it. */
    fun delete(context: Context, uri: Uri): Boolean = runCatching {
        if (uri.scheme == "file") java.io.File(uri.path!!).delete() else DocumentsContract.deleteDocument(context.contentResolver, uri)
    }.getOrDefault(false)

    /** Where the folder is, as a person would say it: `Documents/OrigamiNotes`. */
    fun label(folder: Uri): String =
        runCatching { DocumentsContract.getDocumentId(folder).substringAfter(':') }.getOrNull()?.ifBlank { null } ?: NAME

    fun contains(folder: Uri, uri: Uri): Boolean = runCatching {
        folder.authority == uri.authority && DocumentsContract.getDocumentId(uri).startsWith(DocumentsContract.getDocumentId(folder) + "/")
    }.getOrDefault(false)

    private fun displayName(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
}
