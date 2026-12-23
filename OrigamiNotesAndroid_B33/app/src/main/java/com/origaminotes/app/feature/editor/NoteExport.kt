package com.origaminotes.app.feature.editor

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import com.origaminotes.app.feature.editor.blocks.MediaFiles
import com.origaminotes.app.files.CreateFile
import com.origaminotes.app.ui.common.DialogCancelButton
import com.origaminotes.app.ui.common.DialogTitle
import com.origaminotes.app.ui.common.OxygenDialog
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.logic.NoteBlocks
import com.origaminotes.core.logic.NoteHtml
import com.origaminotes.core.logic.oaf.Oaf
import com.origaminotes.core.model.MediaKind
import com.origaminotes.core.model.Note
import com.origaminotes.core.model.NoteBlock
import com.origaminotes.core.model.NoteType
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

/** What a note can be saved as. */
enum class ExportFormat(val label: String, val detail: String) {
    OAF("Origami file", "Everything in it, to open in Origami Notes on any phone"),
    MARKDOWN("Markdown", "Plain text with formatting, for any editor"),
    PDF("PDF", "Opens the print screen: choose Save as PDF"),
    PNG("Picture", "A PNG of the whole canvas");

    companion object {
        fun of(type: NoteType) = if (type.holdsCanvas) listOf(OAF, PNG) else listOf(OAF, MARKDOWN, PDF)
    }
}

/** The Export dialog of the note on screen. Returns what opens it; [save] stores the note first. */
@Composable
fun rememberNoteExport(viewModel: EditorViewModel, save: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentSave by rememberUpdatedState(save)
    var asking by remember { mutableStateOf(false) }
    // Kept while the system's file picker is in front.
    var format by rememberSaveable { mutableStateOf(ExportFormat.OAF) }
    val createFile = rememberLauncherForActivityResult(CreateFile()) { uri ->
        if (uri != null) viewModel.exportTo(context.applicationContext, uri, format)
    }

    fun export(chosen: ExportFormat) {
        asking = false
        format = chosen
        currentSave()
        scope.launch {
            val note = viewModel.storedNote()
            if (note == null) {
                Toast.makeText(context, "Nothing to export yet", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val name = Oaf.safeName(note.title)
            when (chosen) {
                ExportFormat.OAF -> createFile.launch(CreateFile.Request(Oaf.fileName(note), CreateFile.BYTES))
                ExportFormat.MARKDOWN -> createFile.launch(CreateFile.Request("$name.md", "text/markdown"))
                ExportFormat.PNG -> createFile.launch(CreateFile.Request("$name.png", "image/png"))
                ExportFormat.PDF -> print(context, note)
            }
        }
    }

    if (asking) OxygenDialog(
        onDismissRequest = { asking = false },
        title = { DialogTitle("Export note") },
        text = {
            Column {
                ExportFormat.of(viewModel.noteType).forEach { option ->
                    Column(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { export(option) }.padding(vertical = 10.dp, horizontal = 8.dp)
                    ) {
                        Text(option.label, style = OxygenType.title, color = OrigamiAccents.colors.ink)
                        Text(option.detail, style = OxygenType.caption, color = OrigamiAccents.colors.inkMuted)
                    }
                }
            }
        },
        confirmButton = { DialogCancelButton { asking = false } }
    )
    return { asking = true }
}

/**
 * Hands the note to the system's print screen, which saves it as a PDF: pages, fonts and page size
 * are its work. The page runs no scripts and loads nothing from the network.
 */
private suspend fun print(context: Context, note: Note) {
    val blocks = NoteHtml.withoutNoteLinks(NoteBlocks.decode(note.blocks, note.content))
    val images = blocks.filterIsInstance<NoteBlock.Media>().filter { it.kind == MediaKind.IMAGE }.mapNotNull { b ->
        MediaFiles.image(context, Uri.parse(b.uri), 1200)?.let { b.id to dataAddress(it) }
    }.toMap()
    val html = NoteHtml.page(note.title, blocks, NoteType.of(note).showsTaskTime, images)
    val page = WebView(context)
    page.settings.blockNetworkLoads = true
    page.settings.allowFileAccess = false
    page.settings.allowContentAccess = false
    page.webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView, url: String?) {
            val name = Oaf.safeName(note.title)
            (context.getSystemService(Context.PRINT_SERVICE) as PrintManager)
                .print(name, view.createPrintDocumentAdapter(name), PrintAttributes.Builder().build())
            printing = null
        }
    }
    printing = page
    page.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
}

/** The page being laid out: nothing else holds on to it until the print screen does. */
@Suppress("StaticFieldLeak")
private var printing: WebView? = null

private fun dataAddress(picture: Bitmap): String {
    val bytes = ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
    return "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
}
