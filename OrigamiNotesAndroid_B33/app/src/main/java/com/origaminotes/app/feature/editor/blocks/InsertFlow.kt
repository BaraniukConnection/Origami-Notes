package com.origaminotes.app.feature.editor.blocks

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

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val kind = pendingKind
        pendingKind = null
        if (uri != null && kind != null) {
            MediaFiles.keepAccess(context, uri)
            deliver(NoteBlock.Media(kind = kind, uri = uri.toString(), name = MediaFiles.displayName(context, uri)))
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
                deliver(NoteBlock.Media(kind = MediaKind.AUDIO, uri = uri, name = name))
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
