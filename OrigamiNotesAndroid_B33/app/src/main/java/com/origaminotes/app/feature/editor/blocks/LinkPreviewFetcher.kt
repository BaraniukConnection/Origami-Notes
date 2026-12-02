package com.origaminotes.app.feature.editor.blocks

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.origaminotes.core.logic.LinkPreviews
import com.origaminotes.core.model.NoteBlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * The one thing in the app that goes online: a link card's preview, fetched once when the card is
 * inserted. The page's head gives the title and the picture's address; the picture is scaled down
 * and kept as a file, so the card never needs the network again.
 */
object LinkPreviewFetcher {
    private const val TAG = "LinkPreview"
    private const val PAGE_LIMIT = 512 * 1024
    private const val IMAGE_LIMIT = 8 * 1024 * 1024
    private const val MAX_WIDTH = 1200

    /** [card] with what was found, or `null` when nothing was (offline, not a page, an error). */
    suspend fun fetch(card: NoteBlock.LinkCard, dir: File): NoteBlock.LinkCard? = withContext(Dispatchers.IO) {
        try {
            val html = open(card.url).use { it.readLimited(PAGE_LIMIT) }.toString(Charsets.UTF_8)
            val preview = LinkPreviews.parse(html, card.url)
            val image = preview.imageUrl?.let { address -> runCatching { saveImage(address, File(dir, "${card.id}.jpg")) }.getOrNull() }
            card.copy(title = preview.title.ifBlank { card.title }, image = image)
        } catch (e: Exception) {
            Log.w(TAG, "No preview for ${card.url}", e)
            null
        }
    }

    /** The folder previews are kept in. */
    fun folder(filesDir: File): File = File(filesDir, "link-previews").apply { mkdirs() }

    private fun open(address: String): InputStream {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 8000
        connection.readTimeout = 8000
        connection.instanceFollowRedirects = true
        // Many sites only give their preview tags to something that looks like a browser.
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 (KHTML, like Gecko) Mobile")
        connection.setRequestProperty("Accept-Language", "en,*")
        return connection.inputStream
    }

    private fun saveImage(address: String, target: File): String? {
        val bytes = open(address).use { it.readLimited(IMAGE_LIMIT) }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= MAX_WIDTH) sample *= 2
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bitmap.recycle()
        return target.name
    }

    private fun InputStream.readLimited(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (out.size() < limit) {
            val n = read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }
}
