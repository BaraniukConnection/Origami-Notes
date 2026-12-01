package com.origaminotes.app.feature.canvas

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.origaminotes.app.feature.board.BoardRenderer
import com.origaminotes.app.feature.draw.DrawingRenderer
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.core.logic.BoardCodec
import com.origaminotes.core.logic.DrawingCodec
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteBody
import com.origaminotes.core.model.NoteType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A Draw or Whiteboard note as a picture [widthPx] wide; `null` when nothing is on it. */
fun canvasPicture(note: Note, widthPx: Int, palette: BoardRenderer.Palette): Bitmap? =
    when (NoteType.of(note).body) {
        NoteBody.DRAWING -> DrawingCodec.decode(note.blocks)?.takeIf { !it.isBlank }?.let { DrawingRenderer.picture(it, widthPx) }
        NoteBody.BOARD -> BoardCodec.decode(note.blocks)?.let { BoardRenderer.picture(it, widthPx, palette) }
        else -> null
    }

/** The theme's colours for [BoardRenderer]. */
@Composable
fun boardPalette(): BoardRenderer.Palette {
    val c = OrigamiAccents.colors
    return BoardRenderer.Palette(
        ink = c.ink.toArgb(), muted = c.inkMuted.toArgb(), line = c.line.toArgb(),
        fill = c.accentSoft.toArgb(), accent = c.accentInk.toArgb(), card = c.surfaceVariant.toArgb()
    )
}

/**
 * A canvas note's card body: its picture, drawn off the main thread. [room] is a pinned tile's
 * height; an unpinned card takes the picture's own shape, kept between wide and square.
 */
@Composable
fun CanvasPreview(note: Note, room: Dp?) {
    val palette = boardPalette()
    val picture by produceState<Bitmap?>(null, note.blocks, palette) {
        value = withContext(Dispatchers.Default) { canvasPicture(note, 480, palette) }
    }
    val bitmap = picture
    if (bitmap == null) {
        Text(
            "Nothing here yet",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )
        return
    }
    val shape = RoundedCornerShape(10.dp)
    val size = if (room != null) Modifier.fillMaxWidth().height(room)
    else Modifier.fillMaxWidth().aspectRatio((bitmap.width.toFloat() / bitmap.height).coerceIn(1f, 2f))
    Image(
        bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = if (room != null) ContentScale.Fit else ContentScale.Crop,
        // A tall page or board is cut at the bottom, never the top: where it starts is what is recognised.
        alignment = Alignment.TopCenter,
        modifier = size.clip(shape)
    )
}
