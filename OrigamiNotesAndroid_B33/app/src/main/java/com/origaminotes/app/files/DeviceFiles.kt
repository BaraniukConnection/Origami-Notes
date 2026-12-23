package com.origaminotes.app.files

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.webkit.MimeTypeMap
import com.origaminotes.app.feature.canvas.LightBoardPalette
import com.origaminotes.app.feature.canvas.canvasPicture
import com.origaminotes.app.feature.editor.blocks.LinkPreviewFetcher
import com.origaminotes.app.feature.editor.blocks.MediaFiles
import com.origaminotes.core.data.AppSettings
import com.origaminotes.core.logic.DrawingCodec
import com.origaminotes.core.logic.oaf.Oaf
import com.origaminotes.core.logic.oaf.OafFiles
import com.origaminotes.core.model.MediaMode
import com.origaminotes.core.model.Note
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.UUID

/** The phone's side of an archive: the files notes point at, and where imported ones go. */
class DeviceFiles(private val context: Context, private val settings: AppSettings) : OafFiles {

    override fun openMedia(uri: String): InputStream? = open(context, Uri.parse(uri))

    override fun mediaType(uri: String, name: String): String = typeOf(context, Uri.parse(uri), name)

    override fun fileName(uri: String, name: String): String = nameWithExtension(context, Uri.parse(uri), name)

    override fun openPreview(name: String): InputStream? =
        File(LinkPreviewFetcher.folder(context.filesDir), File(name).name).takeIf { it.exists() }?.inputStream()

    override fun picture(note: Note): ByteArray? = png(context, note)

    override fun saveMedia(name: String, mediaType: String, data: InputStream): String {
        val folder = settings.mediaFolder?.takeIf { settings.mediaMode != MediaMode.KEEP }?.let(Uri::parse)
        if (folder != null) {
            // The folder may be gone (a card taken out): then the app keeps the file itself.
            runCatching { MediaFolder.create(context, folder, name, mediaType) }.getOrNull()?.let { target ->
                context.contentResolver.openOutputStream(target)!!.use { data.copyTo(it) }
                return target.toString()
            }
        }
        // ponytail: kept until the app is uninstalled, like recordings, even once no note uses it;
        // sweep unused files if the folder ever grows too large.
        val file = File(File(context.filesDir, "media").apply { mkdirs() }, "${UUID.randomUUID()}-${Oaf.safeName(name).takeLast(60)}")
        file.outputStream().use { data.copyTo(it) }
        return Uri.fromFile(file).toString()
    }

    override fun savePreview(data: InputStream): String {
        val name = "${UUID.randomUUID()}.jpg"
        File(LinkPreviewFetcher.folder(context.filesDir), name).outputStream().use { data.copyTo(it) }
        return name
    }

    companion object {
        /** Of the app's own files only what notes keep there is opened, never its database. */
        fun open(context: Context, uri: Uri): InputStream? =
            if (uri.scheme == ContentResolver.SCHEME_FILE) uri.path?.let { File(it).canonicalFile }
                ?.takeIf { it.startsWith(context.filesDir.canonicalFile) && it.exists() }?.inputStream()
            else runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()

        fun typeOf(context: Context, uri: Uri, name: String): String =
            runCatching { context.contentResolver.getType(uri) }.getOrNull()
                ?: listOf(uri.lastPathSegment.orEmpty(), name).firstNotNullOfOrNull {
                    MimeTypeMap.getSingleton().getMimeTypeFromExtension(it.substringAfterLast('.', "").lowercase())
                }.orEmpty()

        fun nameWithExtension(context: Context, uri: Uri, name: String): String {
            val safe = Oaf.safeName(name)
            val map = MimeTypeMap.getSingleton()
            if (map.hasExtension(safe.substringAfterLast('.', "").lowercase())) return safe
            val extension = uri.lastPathSegment.orEmpty().substringAfterLast('.', "").lowercase().takeIf(map::hasExtension)
                ?: map.getExtensionFromMimeType(typeOf(context, uri, name))
            return if (extension == null) safe else "$safe.$extension"
        }

        /** A drawing at its own size, or a whole board, on paper; `null` when nothing is on it. */
        fun png(context: Context, note: Note): ByteArray? {
            val width = DrawingCodec.decode(note.blocks)?.width ?: 2048
            val picture = canvasPicture(note, width, LightBoardPalette) { photo ->
                // Already on a background thread: an export draws nothing on screen.
                runBlocking { MediaFiles.image(context, Uri.parse(photo.uri), 1200) }
            } ?: return null
            val page = Bitmap.createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888)
            page.eraseColor(android.graphics.Color.WHITE)
            Canvas(page).drawBitmap(picture, 0f, 0f, null)
            picture.recycle()
            return ByteArrayOutputStream().also { page.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray().also { page.recycle() }
        }
    }
}
