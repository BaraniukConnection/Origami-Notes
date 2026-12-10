package com.origaminotes.app.feature.editor.blocks

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reading the photos, videos and sounds a note points at. None of it is copied into the app. */
internal object MediaFiles {

    /** A picked file stays readable after the app restarts — or as long as the system allows. */
    fun keepAccess(context: Context, uri: Uri) {
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    fun displayName(context: Context, uri: Uri): String =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment.orEmpty()

    /** The picture at [uri], no wider than [maxWidth]; `null` when it is gone or unreadable. */
    suspend fun image(context: Context, uri: Uri, maxWidth: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            open(context, uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0) return@runCatching null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxWidth) sample *= 2
            open(context, uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
        }.getOrNull()
    }

    /** A frame from the video at [uri] and its length in ms; `null` when it is gone. */
    suspend fun videoFrame(context: Context, uri: Uri): Pair<Bitmap, Long>? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val frame = retriever.getFrameAtTime(0) ?: return@withContext null
            val length = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            frame to length
        } catch (e: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun open(context: Context, uri: Uri) =
        if (uri.scheme == "file") uri.path?.let { java.io.File(it).inputStream() }
        else context.contentResolver.openInputStream(uri)

    /** m:ss */
    /** Playback speeds a sound or video steps through, a tap each (B38). */
    val Speeds = listOf(1f, 1.5f, 2f)

    fun nextSpeed(speed: Float): Float = Speeds[(Speeds.indexOf(speed) + 1) % Speeds.size]

    /** `1×`, `1.5×`, `2×`. */
    fun speedLabel(speed: Float): String =
        (if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()) + "×"

    /**
     * Plays [player] at [speed]. Setting a non-zero speed starts a MediaPlayer by itself, so this
     * is how playback starts or resumes — and never how a paused one is told its new speed.
     */
    fun playAt(player: android.media.MediaPlayer, speed: Float) {
        player.playbackParams = player.playbackParams.setSpeed(speed)
        if (!player.isPlaying) player.start()
    }

    fun clock(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }
}
