package com.origaminotes.app.feature.editor.blocks

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.common.ButtonVariant
import com.origaminotes.app.ui.common.DialogCancelButton
import com.origaminotes.app.ui.common.DialogTitle
import com.origaminotes.app.ui.common.OxygenButton
import com.origaminotes.app.ui.common.OxygenDialog
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Records a voice note while it is open. Save keeps it, Cancel throws it away. A recording has no
 * original elsewhere to point at, so it is the one kind of sound kept in the app's own folder.
 */
@Composable
fun VoiceRecorderDialog(onSaved: (uri: String, name: String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = OrigamiAccents.colors
    val started = remember { System.currentTimeMillis() }
    var elapsed by remember { mutableLongStateOf(0L) }
    var failed by remember { mutableStateOf(false) }
    val file = remember { File(File(context.filesDir, "recordings").apply { mkdirs() }, "voice-$started.m4a") }
    val recorder = remember { runCatching { startRecorder(context, file) }.onFailure { failed = true }.getOrNull() }
    var saved by remember { mutableStateOf(false) }

    DisposableEffect(recorder) {
        onDispose {
            if (!saved) {
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
                file.delete()
            }
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            elapsed = System.currentTimeMillis() - started
            delay(200)
        }
    }
    val pulse by rememberInfiniteTransition(label = "rec").animateFloat(
        1f, 0.25f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "recDot"
    )

    OxygenDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(if (failed) "Can't record" else "Recording") },
        text = {
            if (failed) Text("The microphone could not be started.", style = OxygenType.body)
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(14.dp).alpha(pulse).background(c.dangerInk, CircleShape))
                Text(MediaFiles.clock(elapsed), style = OxygenType.display, color = c.ink)
            }
        },
        confirmButton = {
            if (!failed) OxygenButton(
                text = "Save",
                variant = ButtonVariant.Primary,
                onClick = {
                    // Stopped here rather than on dispose, so the file is whole before it is used.
                    val ok = runCatching { recorder?.stop() }.isSuccess
                    recorder?.release()
                    saved = ok
                    if (ok) onSaved(Uri.fromFile(file).toString(), "Voice note, " + NAME_TIME.format(Date(started)))
                    else onDismiss()
                }
            )
        },
        dismissButton = { DialogCancelButton(onDismiss) }
    )
}

private val NAME_TIME = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())

@Suppress("DEPRECATION")
private fun startRecorder(context: Context, file: File): MediaRecorder =
    (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()).apply {
        setAudioSource(MediaRecorder.AudioSource.MIC)
        setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        setAudioEncodingBitRate(96_000)
        setAudioSamplingRate(44_100)
        setOutputFile(file.absolutePath)
        prepare()
        start()
    }
