package com.origaminotes.app.feature.editor.blocks

import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import com.origaminotes.core.model.MediaMode
import com.origaminotes.app.widget.containerOf
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.common.launchLogged
import com.origaminotes.app.ui.common.OxygenDialog
import com.origaminotes.app.ui.common.DialogTitle
import com.origaminotes.app.files.MediaFolder
import androidx.compose.ui.Modifier
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.fillMaxWidth
import android.widget.Toast
import android.net.Uri
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.origaminotes.app.feature.editor.WebLinkDialog
import com.origaminotes.core.logic.LinkPreviews
import com.origaminotes.core.model.MediaKind
import com.origaminotes.core.model.NoteBlock

/**
 * From a pick in the Insert menu to a finished block — the same for a note and for a whiteboard:
 * a quote, code or table at once; a link card after its address is typed; a photo, video or sound
 * after the system's file picker; a recording after the microphone is allowed and the recording
 * saved. [onBlock] gets the block, [onCancel] is told when the person backs out. Returns what to
 * call with the picked kind; the dialogs it needs are shown from here.
 */
@Composable
fun rememberInsertFlow(onBlock: (NoteBlock) -> Unit, onCancel: () -> Unit): (InsertKind) -> Unit {
    val context = LocalContext.current
    val deliver by rememberUpdatedState(onBlock)
    val cancel by rememberUpdatedState(onCancel)
    var linkDialog by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf(false) }
    var pendingKind by remember { mutableStateOf<MediaKind?>(null) }

    val scope = rememberCoroutineScope()
    var copying by remember { mutableStateOf(false) }

    /**
     * Hands over [block], first bringing its file to the OrigamiNotes folder if the user keeps
     * media there (B38). The original goes only once the note is stored with the copy (so a
     * crash or an undo before that leaves it alone), and never while another note points at it.
     */
    fun bring(block: NoteBlock.Media) {
        val container = containerOf(context)
        val app = context.applicationContext
        scope.launch {
            val settings = container.settings.current()
            val source = Uri.parse(block.uri)
            val folder = settings.mediaFolder?.takeIf { settings.mediaMode != MediaMode.KEEP }?.let(Uri::parse)
            if (folder == null || MediaFolder.contains(folder, source)) { deliver(block); return@launch }
            copying = true
            val copy = try { MediaFolder.copy(app, folder, source, block.name, block.kind) } finally { copying = false }
            if (copy == null) {
                Toast.makeText(app, "Couldn't copy to the OrigamiNotes folder. The note uses the original.", Toast.LENGTH_LONG).show()
                deliver(block)
                return@launch
            }
            deliver(block.copy(uri = copy.toString()))
            // A recording has no other home, so moving it is the only sense of either choice.
            if (settings.mediaMode == MediaMode.MOVE || source.scheme == "file") container.appScope.launchLogged("remove the moved original", Dispatchers.IO) {
                container.notes.awaitMediaStored(copy.toString())
                if (container.notes.isMediaUsed(block.uri)) return@launchLogged
                if (!MediaFolder.delete(app, source)) withContext(Dispatchers.Main) {
                    Toast.makeText(app, "Copied. The original could not be deleted from where it is.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    if (copying) OxygenDialog(
        onDismissRequest = {},
        title = { DialogTitle("Copying to OrigamiNotes") },
        text = { LinearProgressIndicator(Modifier.fillMaxWidth(), color = OrigamiAccents.ink, trackColor = OrigamiAccents.colors.line) },
        confirmButton = {}
    )

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val kind = pendingKind
        pendingKind = null
        if (uri != null && kind != null) {
            MediaFiles.keepAccess(context, uri)
            bring(NoteBlock.Media(kind = kind, uri = uri.toString(), name = MediaFiles.displayName(context, uri)))
        } else cancel()
    }
    val askMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) recorder = true else cancel()
    }

    if (linkDialog) {
        WebLinkDialog(
            title = "Link Card",
            confirmLabel = "Add Card",
            onConfirm = { url ->
                linkDialog = false
                deliver(NoteBlock.LinkCard(url = url, title = LinkPreviews.hostOf(url)))
            },
            onDismiss = { linkDialog = false; cancel() }
        )
    }
    if (recorder) {
        VoiceRecorderDialog(
            onSaved = { uri, name ->
                recorder = false
                bring(NoteBlock.Media(kind = MediaKind.AUDIO, uri = uri, name = name))
            },
            onDismiss = { recorder = false; cancel() }
        )
    }

    return { kind ->
        fun pick(media: MediaKind, type: String) {
            pendingKind = media
            pickFile.launch(arrayOf(type))
        }
        when (kind) {
            InsertKind.QUOTE -> deliver(NoteBlock.Quote())
            InsertKind.CODE -> deliver(NoteBlock.Code())
            InsertKind.TABLE -> deliver(NoteBlock.Table())
            InsertKind.LINK -> linkDialog = true
            InsertKind.PHOTO -> pick(MediaKind.IMAGE, "image/*")
            InsertKind.VIDEO -> pick(MediaKind.VIDEO, "video/*")
            InsertKind.SOUND -> pick(MediaKind.AUDIO, "audio/*")
            InsertKind.RECORD ->
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) recorder = true
                else askMicrophone.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}
