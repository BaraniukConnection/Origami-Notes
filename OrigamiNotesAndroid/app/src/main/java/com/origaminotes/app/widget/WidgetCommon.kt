package com.origaminotes.app.widget

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.updateAll
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.origaminotes.app.MainActivity
import com.origaminotes.app.OrigamiNotesApplication
import com.origaminotes.app.data.NotesRepository
import kotlinx.coroutines.CoroutineScope

private const val TAG = "OrigamiWidgets"

/** Extra carried by a widget tap so the app opens straight on the note that was tapped. */
const val EXTRA_NOTE_ID = "com.origaminotes.app.extra.NOTE_ID"

/**
 * Widgets run outside the Compose UI, so they cannot see the ViewModel. They read Room directly
 * through the same repository the app uses.
 */
fun repositoryOf(context: Context): NotesRepository =
    (context.applicationContext as OrigamiNotesApplication).container.notesRepository

/** Scope that outlives any screen; see [OrigamiNotesApplication.appScope]. */
fun appScopeOf(context: Context): CoroutineScope =
    (context.applicationContext as OrigamiNotesApplication).appScope

/** Intent that opens [noteId], or the note list when null. */
fun openAppIntent(context: Context, noteId: Long? = null): Intent =
    Intent(context, MainActivity::class.java).apply {
        // A distinct action per target: without it the system reuses one PendingIntent for every
        // row and every note would open whichever was created first.
        action = if (noteId != null) "open_note_$noteId" else "open_app"
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (noteId != null) putExtra(EXTRA_NOTE_ID, noteId)
    }

/**
 * Redraws every widget. Called after any note write, because a widget cannot observe a Flow —
 * it is only composed when the system asks it to update.
 *
 * Must be called from [appScopeOf]: cancel it halfway and the widget silently keeps stale content
 * until the next write.
 */
suspend fun refreshWidgets(context: Context) {
    val started = SystemClock.elapsedRealtime()
    TasksWidget().updateAll(context)
    OneNoteWidget().updateAll(context)
    OneFolderWidget().updateAll(context)
    Log.d(TAG, "refresh took ${SystemClock.elapsedRealtime() - started}ms")
}

/** One line of muted text: nothing picked, nothing in it, nothing to do. */
@Composable
internal fun Hint(message: String) {
    Text(
        text = message,
        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp)
    )
}
