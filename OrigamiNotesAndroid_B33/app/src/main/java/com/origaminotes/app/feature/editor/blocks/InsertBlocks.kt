package com.origaminotes.app.feature.editor.blocks

import com.origaminotes.app.widget.containerOf
import com.origaminotes.app.ui.common.launchReported
import com.origaminotes.app.files.DeviceFiles
import com.origaminotes.app.files.CreateFile
import androidx.core.content.FileProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.net.Uri
import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.android.awaitFrame
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.origaminotes.app.ui.common.OxygenDropdownMenu
import com.origaminotes.app.ui.theme.MarkColors
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.logic.LinkPreviews
import com.origaminotes.core.model.MediaKind
import com.origaminotes.core.model.NoteBlock
import kotlinx.coroutines.delay
import java.io.File

/** What the Insert menu offers, in its order. */
enum class InsertKind(val label: String, val icon: ImageVector) {
    QUOTE("Quote", Icons.Default.FormatQuote),
    CODE("Code", Icons.Default.Code),
    TABLE("Table", Icons.Default.TableChart),
    LINK("Link card", Icons.Default.Link),
    PHOTO("Photo", Icons.Default.Image),
    VIDEO("Video", Icons.Default.Movie),
    RECORD("Record sound", Icons.Default.Mic),
    SOUND("Sound file", Icons.Default.AudioFile)
}

/** What an insert block needs from the screen. */
class InsertActions(
    val onChange: (NoteBlock) -> Unit,
    val onRemove: (NoteBlock) -> Unit,
    /** A web address was tapped: goes through the screen's link confirmation. */
    val onOpenUrl: (String) -> Unit,
    val linkPreviewDir: File,
    val isFetching: (String) -> Boolean,
    /**
     * Its field takes the caret as soon as it shows: on a whiteboard an insert is opened with a
     * tap, and that tap should not have to be followed by another one to start typing.
     */
    val autoFocus: Boolean = false
)

/** An insert between runs of text: a quote, code, a table, a link card, a photo, a video, a sound. */
@Composable
fun InsertBlockView(block: NoteBlock, actions: InsertActions) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        when (block) {
            is NoteBlock.Quote -> QuoteBlock(block, actions)
            is NoteBlock.Code -> CodeBlock(block, actions)
            is NoteBlock.Table -> TableBlock(block, actions)
            is NoteBlock.LinkCard -> LinkCardBlock(block, actions)
            is NoteBlock.Media -> when (block.kind) {
                MediaKind.IMAGE -> ImageBlock(block, actions)
                MediaKind.VIDEO -> VideoBlock(block, actions)
                MediaKind.AUDIO -> AudioBlock(block, actions)
            }
            else -> Unit
        }
    }
}

// ── Shared pieces ───────────────────────────────────────────────────────────

/** The ⋮ in a block's top-right corner: Remove (and Open, where there is something to open). */
@Composable
internal fun BoxScope.BlockMenu(
    onRemove: () -> Unit,
    tint: Color = OrigamiAccents.colors.inkMuted,
    onOpen: (() -> Unit)? = null,
    onSave: (() -> Unit)? = null
) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.align(Alignment.TopEnd)) {
        IconButton(onClick = { open = true }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.MoreVert, contentDescription = "Block menu", tint = tint, modifier = Modifier.size(18.dp))
        }
        OxygenDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (onOpen != null) DropdownMenuItem(text = { Text("Open") }, onClick = { open = false; onOpen() })
            if (onSave != null) DropdownMenuItem(text = { Text("Save a copy") }, onClick = { open = false; onSave() })
            DropdownMenuItem(
                text = { Text("Remove", color = OrigamiAccents.colors.dangerInk) },
                onClick = { open = false; onRemove() }
            )
        }
    }
}

/**
 * A plain multi-line field that keeps its own caret and hands every change up. [initial] is read
 * once: the block it came from is replaced on every keystroke, the field is not.
 */
@Composable
internal fun PlainField(
    initial: String,
    onChange: (String) -> Unit,
    style: TextStyle,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    transformation: VisualTransformation = VisualTransformation.None,
    autoFocus: Boolean = false
) {
    val c = OrigamiAccents.colors
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            awaitFrame()
            runCatching { focus.requestFocus() }
        }
    }
    BasicTextField(
        value = value,
        onValueChange = {
            val changed = it.text != value.text
            value = it
            if (changed) onChange(it.text)
        },
        textStyle = style,
        cursorBrush = SolidColor(c.accentInk),
        visualTransformation = transformation,
        modifier = modifier.focusRequester(focus),
        decorationBox = { field ->
            Box {
                if (value.text.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = style.copy(color = c.inkMuted))
                field()
            }
        }
    )
}

// ── Quote ───────────────────────────────────────────────────────────────────

/** A quotation: large quote marks top-left and bottom-right, the words in italics between them. */
@Composable
private fun QuoteBlock(block: NoteBlock.Quote, actions: InsertActions) {
    val c = OrigamiAccents.colors
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .background(c.surfaceVariant, shape)
            .border(1.5.dp, c.line, shape)
            .padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 6.dp)
    ) {
        Column {
            Text("\u201C", style = OxygenType.display, color = c.accentInk, modifier = Modifier.height(36.dp))
            PlainField(
                initial = block.text,
                onChange = { actions.onChange(block.copy(text = it)) },
                style = OxygenType.bodyLarge.copy(fontStyle = FontStyle.Italic, color = c.ink),
                placeholder = "Quote",
                autoFocus = actions.autoFocus,
                modifier = Modifier.fillMaxWidth().padding(end = 12.dp)
            )
            Text(
                "\u201D", style = OxygenType.display, color = c.accentInk,
                modifier = Modifier.align(Alignment.End).height(40.dp)
            )
        }
        BlockMenu(onRemove = { actions.onRemove(block) })
    }
}

// ── Code ────────────────────────────────────────────────────────────────────

/**
 * Code as an IDE shows it: a dark card in both themes (the `tool` ground), numbered lines, a bar
 * between the numbers and the code, monospace. Lines never wrap — the code scrolls sideways — so
 * every number stays beside its line.
 */
@Composable
private fun CodeBlock(block: NoteBlock.Code, actions: InsertActions) {
    val c = OrigamiAccents.colors
    var lines by remember { mutableStateOf(block.code.lines().size) }
    val style = OxygenType.body.copy(fontFamily = FontFamily.Monospace, color = c.toolIcon)
    val highlight = remember(c) { CodeHighlight(keyword = MarkColors[2], text = MarkColors[1], number = MarkColors[3], comment = MarkColors[0]) }
    Box(
        Modifier
            .fillMaxWidth()
            .background(c.tool, RoundedCornerShape(16.dp))
            .padding(start = 12.dp, top = 14.dp, bottom = 14.dp, end = 36.dp)
    ) {
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            // One text, not one per number: a single-line Text loses its line spacing, so separate
            // numbers would drift above the code lines they belong to.
            Text(
                (1..lines.coerceAtLeast(1)).joinToString("\n"),
                style = style.copy(color = c.toolIcon.copy(alpha = 0.5f), textAlign = androidx.compose.ui.text.style.TextAlign.End),
                modifier = Modifier.widthIn(min = 18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Box(Modifier.width(2.dp).fillMaxHeight().background(c.toolIcon.copy(alpha = 0.7f)))
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                PlainField(
                    initial = block.code,
                    onChange = { lines = it.lines().size; actions.onChange(block.copy(code = it)) },
                    style = style,
                    placeholder = "Code",
                    autoFocus = actions.autoFocus,
                    transformation = highlight,
                    modifier = Modifier.widthIn(min = 200.dp)
                )
            }
        }
        BlockMenu(onRemove = { actions.onRemove(block) }, tint = c.toolIcon)
    }
}

/**
 * A light, language-blind colouring: words most languages reserve, quoted text, numbers and
 * comments. It only colours; the text itself is never touched (identity offsets).
 */
private class CodeHighlight(val keyword: Color, val text: Color, val number: Color, val comment: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val source = text.text
        val styled = buildAnnotatedString {
            append(source)
            fun paint(regex: Regex, style: SpanStyle) =
                regex.findAll(source).forEach { addStyle(style, it.range.first, it.range.last + 1) }
            paint(NUMBER, SpanStyle(color = number))
            paint(KEYWORD, SpanStyle(color = keyword))
            paint(STRING, SpanStyle(color = this@CodeHighlight.text))
            // Sage and italic: readable on the dark card, still clearly not code.
            paint(COMMENT, SpanStyle(color = comment, fontStyle = FontStyle.Italic))
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }

    companion object {
        private val KEYWORD = Regex(
            "\\b(fun|val|var|let|const|def|class|object|interface|return|if|else|when|for|while|do|in|is|as|" +
                "import|package|from|public|private|protected|internal|static|void|int|long|float|double|boolean|bool|" +
                "string|true|false|null|nil|None|True|False|new|this|self|try|catch|finally|throw|async|await|function|struct|enum)\\b"
        )
        private val STRING = Regex("\"[^\"\\n]*\"|'[^'\\n]*'")
        private val NUMBER = Regex("\\b\\d+(\\.\\d+)?\\b")
        private val COMMENT = Regex("//[^\\n]*|#[^\\n]*|/\\*[\\s\\S]*?\\*/")
    }

    override fun equals(other: Any?) = other is CodeHighlight && other.keyword == keyword && other.text == text
    override fun hashCode() = keyword.hashCode() * 31 + text.hashCode()
}

// ── Link card ───────────────────────────────────────────────────────────────

/** A web page as a card: its title on top, its preview picture under it. Tap opens the page. */
@Composable
private fun LinkCardBlock(block: NoteBlock.LinkCard, actions: InsertActions) {
    val c = OrigamiAccents.colors
    val context = LocalContext.current
    val file = block.image?.let { File(actions.linkPreviewDir, it) }
    val picture by produceState<Bitmap?>(null, file) {
        value = file?.takeIf { it.exists() }?.let { MediaFiles.image(context, Uri.fromFile(it), 1200) }
    }
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .background(c.surfaceVariant, shape)
            .border(1.5.dp, c.line, shape)
            .clip(shape)
            .clickable { actions.onOpenUrl(block.url) }
    ) {
        Column {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 40.dp, top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        block.title.ifBlank { LinkPreviews.hostOf(block.url) }, style = OxygenType.title, color = c.ink,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    Text(LinkPreviews.hostOf(block.url), style = OxygenType.caption, color = c.inkMuted, maxLines = 1)
                }
                if (actions.isFetching(block.id)) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = c.accentInk, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(18.dp))
                }
            }
            picture?.let { bmp ->
                Image(
                    bmp.asImageBitmap(), contentDescription = block.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 6.dp, bottom = 6.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .aspectRatio((bmp.width.toFloat() / bmp.height).coerceIn(1f, 2.2f))
                )
            }
        }
        BlockMenu(onRemove = { actions.onRemove(block) })
    }
}

// ── Photo ───────────────────────────────────────────────────────────────────

@Composable
private fun ImageBlock(block: NoteBlock.Media, actions: InsertActions) {
    val context = LocalContext.current
    val uri = remember(block.uri) { Uri.parse(block.uri) }
    val state by produceState<MediaLoad<Bitmap>>(MediaLoad.Loading, uri) {
        value = MediaFiles.image(context, uri, 1600)?.let { MediaLoad.Ready(it) } ?: MediaLoad.Missing
    }
    Box(Modifier.fillMaxWidth()) {
        when (val s = state) {
            is MediaLoad.Ready -> Image(
                s.value.asImageBitmap(), contentDescription = block.name,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { openExternally(context, uri, "image/*") }
            )
            MediaLoad.Loading -> MediaPlaceholder(Icons.Default.Image, block.name, loading = true)
            MediaLoad.Missing -> MediaPlaceholder(Icons.Default.BrokenImage, "${block.name.ifBlank { "Photo" }} is no longer there")
        }
        BlockMenu(onRemove = { actions.onRemove(block) }, onOpen = { openExternally(context, uri, "image/*") }, onSave = rememberSaveCopy(block))
    }
}

// ── Video ───────────────────────────────────────────────────────────────────

/** A frame of the video with a play button; tapped, it plays right here with the system's controls. */
@Composable
private fun VideoBlock(block: NoteBlock.Media, actions: InsertActions) {
    val c = OrigamiAccents.colors
    val context = LocalContext.current
    val uri = remember(block.uri) { Uri.parse(block.uri) }
    val state by produceState<MediaLoad<Pair<Bitmap, Long>>>(MediaLoad.Loading, uri) {
        value = MediaFiles.videoFrame(context, uri)?.let { MediaLoad.Ready(it) } ?: MediaLoad.Missing
    }
    var playing by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        when (val s = state) {
            is MediaLoad.Ready -> {
                val (frame, length) = s.value
                val ratio = (frame.width.toFloat() / frame.height).coerceIn(0.5f, 2.4f)
                Box(Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(16.dp)).background(Color.Black)) {
                    if (playing) {
                        InlineVideo(uri, onEnd = { playing = false })
                    } else {
                        Image(frame.asImageBitmap(), contentDescription = block.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        Box(
                            Modifier.align(Alignment.Center).size(56.dp).background(c.accent, CircleShape).clickable { playing = true },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = c.onAccent, modifier = Modifier.size(30.dp)) }
                        if (length > 0) {
                            Text(
                                MediaFiles.clock(length), style = OxygenType.caption, color = Color.White,
                                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
            MediaLoad.Loading -> MediaPlaceholder(Icons.Default.Movie, block.name, loading = true)
            MediaLoad.Missing -> MediaPlaceholder(Icons.Default.BrokenImage, "${block.name.ifBlank { "Video" }} is no longer there")
        }
        BlockMenu(onRemove = { actions.onRemove(block) }, tint = Color.White, onOpen = { openExternally(context, uri, "video/*") }, onSave = rememberSaveCopy(block))
    }
}

/**
 * The video playing in place. A TextureView, not a VideoView: a VideoView is a SurfaceView, drawn
 * under the window, and the editor's own background hides it. Tap pauses and resumes; the line
 * along the bottom is how far it has played.
 */
@Composable
private fun InlineVideo(uri: Uri, onEnd: () -> Unit) {
    val c = OrigamiAccents.colors
    val context = LocalContext.current
    val player = remember { MediaPlayer() }
    var progress by remember { mutableFloatStateOf(0f) }
    var paused by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    // Asked for its position before it is prepared, a MediaPlayer errs — and an unhandled error
    // ends playback. So the position is read only once it is ready.
    var prepared by remember { mutableStateOf(false) }
    DisposableEffect(player) { onDispose { runCatching { player.stop() }; player.release() } }
    LaunchedEffect(prepared) {
        while (prepared) {
            runCatching { if (player.duration > 0) progress = player.currentPosition.toFloat() / player.duration }
            delay(100)
        }
    }
    Box(Modifier.fillMaxSize().clickable {
        if (prepared) runCatching { if (player.isPlaying) { player.pause(); paused = true } else { MediaFiles.playAt(player, speed); paused = false } }
    }) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(texture: SurfaceTexture, w: Int, h: Int) {
                            runCatching {
                                player.setSurface(Surface(texture))
                                player.setDataSource(context, uri)
                                player.setOnCompletionListener { onEnd() }
                                player.setOnErrorListener { _, _, _ -> onEnd(); true }
                                player.setOnPreparedListener { prepared = true; MediaFiles.playAt(it, speed) }
                                player.prepareAsync()
                            }.onFailure { onEnd() }
                        }
                        override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, w: Int, h: Int) = Unit
                        override fun onSurfaceTextureDestroyed(texture: SurfaceTexture) = true
                        override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        if (paused) {
            Box(
                Modifier.align(Alignment.Center).size(56.dp).background(c.accent, CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.PlayArrow, contentDescription = "Resume", tint = c.onAccent, modifier = Modifier.size(30.dp)) }
        }
        Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth(progress.coerceIn(0f, 1f)).height(3.dp).background(c.accent)
        )
        SpeedChip(
            speed = speed,
            onDark = true,
            onClick = {
                speed = MediaFiles.nextSpeed(speed)
                // A paused video keeps the new speed for when it resumes.
                if (prepared && !paused) runCatching { MediaFiles.playAt(player, speed) }
            },
            modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
        )
    }
}

/**
 * The playback speed, tapped to step 1× → 1.5× → 2× (B38). On a sound card it is a quiet chip;
 * over a video, white on a dark scrim like the video's length label.
 */
@Composable
private fun SpeedChip(speed: Float, onDark: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = OrigamiAccents.colors
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier
            .clip(shape)
            .background(if (onDark) Color.Black.copy(alpha = 0.5f) else c.surface)
            .clickable(onClickLabel = "Change speed", onClick = onClick)
            .heightIn(min = 28.dp)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            MediaFiles.speedLabel(speed),
            style = OxygenType.label,
            fontWeight = FontWeight.Bold,
            color = if (onDark) Color.White else c.accentInk
        )
    }
}

// ── Sound ───────────────────────────────────────────────────────────────────

/** A sound: play / pause, where it is, how long it is. */
@Composable
private fun AudioBlock(block: NoteBlock.Media, actions: InsertActions) {
    val c = OrigamiAccents.colors
    val context = LocalContext.current
    val uri = remember(block.uri) { Uri.parse(block.uri) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember { mutableStateOf(false) }
    var missing by remember { mutableStateOf(false) }
    var length by remember { mutableStateOf(0) }
    var position by remember { mutableFloatStateOf(0f) }
    var speed by remember { mutableFloatStateOf(1f) }

    fun ensurePlayer(): MediaPlayer? = player ?: runCatching {
        MediaPlayer().apply {
            setDataSource(context, uri)
            prepare()
            setOnCompletionListener { playing = false; position = 0f; seekTo(0) }
        }
    }.onFailure { missing = true }.getOrNull()?.also { player = it; length = it.duration }

    // The length shows before the first play.
    LaunchedEffect(uri) { ensurePlayer() }
    DisposableEffect(uri) { onDispose { player?.release(); player = null } }
    LaunchedEffect(playing) {
        while (playing) {
            player?.let { position = it.currentPosition.toFloat() }
            delay(200)
        }
    }

    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.fillMaxWidth().background(c.surfaceVariant, shape).border(1.5.dp, c.line, shape)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(start = 12.dp, end = 40.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(48.dp).background(if (missing) c.line else c.accent, CircleShape).clickable(enabled = !missing) {
                    val p = ensurePlayer() ?: return@clickable
                    if (playing) { p.pause(); playing = false } else { MediaFiles.playAt(p, speed); playing = true }
                },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (playing) "Pause" else "Play", tint = c.onAccent, modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (missing) "${block.name.ifBlank { "Sound" }} is no longer there" else block.name.ifBlank { "Sound" },
                    style = OxygenType.label, color = if (missing) c.inkMuted else c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Slider(
                    value = position,
                    onValueChange = { position = it },
                    onValueChangeFinished = { player?.seekTo(position.toInt()) },
                    valueRange = 0f..length.coerceAtLeast(1).toFloat(),
                    enabled = !missing,
                    colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.line),
                    modifier = Modifier.height(28.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${MediaFiles.clock(position.toLong())} / ${MediaFiles.clock(length.toLong())}",
                        style = OxygenType.caption, color = c.inkMuted, modifier = Modifier.weight(1f)
                    )
                    if (!missing) SpeedChip(
                        speed = speed,
                        onDark = false,
                        onClick = {
                            speed = MediaFiles.nextSpeed(speed)
                            // Paused, it keeps the new speed for the next play.
                            if (playing) player?.let { p -> runCatching { MediaFiles.playAt(p, speed) } }
                        }
                    )
                }
            }
        }
        BlockMenu(onRemove = { actions.onRemove(block) }, onSave = rememberSaveCopy(block))
    }
}

/** Saves a photo, video or sound out of the note, wherever the user says — the way out for a recording (B38). */
@Composable
private fun rememberSaveCopy(block: NoteBlock.Media): () -> Unit {
    val app = LocalContext.current.applicationContext
    val uri = Uri.parse(block.uri)
    val launcher = rememberLauncherForActivityResult(CreateFile()) { target ->
        if (target != null) containerOf(app).appScope.launchReported(app, "save the file") {
            val data = DeviceFiles.open(app, uri) ?: error("${block.name} is gone")
            data.use { CreateFile.write(app, target) { out -> it.copyTo(out) } }
            "Saved"
        }
    }
    return {
        val type = DeviceFiles.typeOf(app, uri, block.name).ifBlank { CreateFile.BYTES }
        launcher.launch(CreateFile.Request(DeviceFiles.nameWithExtension(app, uri, block.name), type))
    }
}

// ── Loading and missing ─────────────────────────────────────────────────────

internal sealed interface MediaLoad<out T> {
    data object Loading : MediaLoad<Nothing>
    data object Missing : MediaLoad<Nothing>
    data class Ready<T>(val value: T) : MediaLoad<T>
}

@Composable
private fun MediaPlaceholder(icon: ImageVector, label: String, loading: Boolean = false) {
    val c = OrigamiAccents.colors
    Row(
        Modifier
            .fillMaxWidth()
            .height(96.dp)
            .background(c.surfaceVariant, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = c.accentInk, strokeWidth = 2.dp)
        else Icon(icon, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(26.dp))
        Text(label, style = OxygenType.body, color = c.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private fun openExternally(context: android.content.Context, uri: Uri, type: String) {
    runCatching {
        // The app's own files are lent to the other app through the provider; a bare path is refused.
        val shared = if (uri.scheme == "file") FileProvider.getUriForFile(context, "${context.packageName}.files", File(uri.path!!)) else uri
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(shared, type)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
