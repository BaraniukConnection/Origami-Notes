package com.origaminotes.app.feature.editor.blocks

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.logic.LinkPreviews
import com.origaminotes.core.model.MediaKind
import com.origaminotes.core.model.NoteBlock
import java.io.File

/**
 * An insert as a Dashboard card shows it: the same look as in the note, small, read-only and
 * short — a few lines of a quote or code, the first rows of a table, a picture's thumbnail.
 * Nothing here takes a touch: a tap on it is a tap on the card.
 */
@Composable
fun InsertPreview(block: NoteBlock) {
    when (block) {
        is NoteBlock.Quote -> QuotePreview(block)
        is NoteBlock.Code -> CodePreview(block)
        is NoteBlock.Table -> TablePreview(block)
        is NoteBlock.LinkCard -> LinkPreview(block)
        is NoteBlock.Media -> when (block.kind) {
            MediaKind.IMAGE -> PicturePreview(block.uri, play = false)
            MediaKind.VIDEO -> PicturePreview(block.uri, play = true)
            MediaKind.AUDIO -> SoundPreview(block)
        }
        else -> Unit
    }
}

private val Small = RoundedCornerShape(10.dp)

@Composable
private fun QuotePreview(block: NoteBlock.Quote) {
    val c = OrigamiAccents.colors
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(c.accentInk, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(8.dp))
        Text(
            "“${block.text}”", style = OxygenType.body.copy(fontStyle = FontStyle.Italic),
            color = c.ink, maxLines = 3, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CodePreview(block: NoteBlock.Code) {
    val c = OrigamiAccents.colors
    Text(
        block.code.lines().take(4).joinToString("\n"),
        style = OxygenType.caption.copy(fontFamily = FontFamily.Monospace),
        color = c.toolIcon, maxLines = 4, overflow = TextOverflow.Clip, softWrap = false,
        modifier = Modifier.fillMaxWidth().background(c.tool, Small).padding(horizontal = 10.dp, vertical = 8.dp)
    )
}

/** The first rows and columns of the table, in its grid. */
@Composable
private fun TablePreview(block: NoteBlock.Table) {
    val c = OrigamiAccents.colors
    val line = c.ink.copy(alpha = 0.45f)
    Column(Modifier.fillMaxWidth().border(1.dp, line, RoundedCornerShape(4.dp))) {
        block.cells.take(4).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                row.take(4).forEach { cell ->
                    Text(
                        cell, style = OxygenType.caption, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).fillMaxHeight().border(0.5.dp, line).padding(horizontal = 6.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkPreview(block: NoteBlock.LinkCard) {
    val c = OrigamiAccents.colors
    val context = LocalContext.current
    val file = remember(block.image) { block.image?.let { File(LinkPreviewFetcher.folder(context.filesDir), it) } }
    val picture by produceState<Bitmap?>(null, file) {
        value = file?.takeIf { it.exists() }?.let { MediaFiles.image(context, Uri.fromFile(it), 480) }
    }
    Column(Modifier.fillMaxWidth().background(c.surfaceVariant, Small).border(1.dp, c.line, Small).clip(Small)) {
        Text(
            block.title.ifBlank { LinkPreviews.hostOf(block.url) }, style = OxygenType.label, color = c.ink,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
        picture?.let {
            Image(
                it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(1.9f)
            )
        }
    }
}

/** A photo's or a video's thumbnail, cropped wide; a video gets a small play mark. */
@Composable
private fun PicturePreview(uri: String, play: Boolean) {
    val c = OrigamiAccents.colors
    val context = LocalContext.current
    val parsed = remember(uri) { Uri.parse(uri) }
    val state by produceState<MediaLoad<Bitmap>>(MediaLoad.Loading, parsed, play) {
        value = (if (play) MediaFiles.videoFrame(context, parsed)?.first else MediaFiles.image(context, parsed, 480))
            ?.let { MediaLoad.Ready(it) } ?: MediaLoad.Missing
    }
    Box(Modifier.fillMaxWidth().aspectRatio(1.9f).clip(Small).background(c.surfaceVariant), contentAlignment = Alignment.Center) {
        when (val s = state) {
            is MediaLoad.Ready -> Image(s.value.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(1.9f))
            MediaLoad.Missing -> Icon(Icons.Default.BrokenImage, contentDescription = null, tint = c.inkMuted)
            MediaLoad.Loading -> Unit
        }
        if (play) {
            Box(Modifier.size(30.dp).background(c.accent, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun SoundPreview(block: NoteBlock.Media) {
    val c = OrigamiAccents.colors
    Row(
        Modifier.fillMaxWidth().background(c.surfaceVariant, Small).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(24.dp).background(c.accent, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(14.dp))
        }
        Text(block.name.ifBlank { "Sound" }, style = OxygenType.caption, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Whether a note's blocks hold anything a card would show beyond its text. */
fun hasInserts(blocks: List<NoteBlock>): Boolean =
    blocks.any { it !is NoteBlock.Text && it !is NoteBlock.Task }
