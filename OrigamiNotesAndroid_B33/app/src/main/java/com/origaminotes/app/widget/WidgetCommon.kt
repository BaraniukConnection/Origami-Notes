package com.origaminotes.app.widget

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.material3.ColorProviders
import com.origaminotes.app.ui.theme.DarkColorScheme
import com.origaminotes.app.ui.theme.LightColorScheme
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.origaminotes.app.MainActivity
import com.origaminotes.app.OrigamiNotesApplication
import com.origaminotes.core.data.AppContainer

private const val TAG = "OrigamiWidgets"

/** Extra carried by a widget tap so the app opens straight on the note that was tapped. */
private const val EXTRA_NOTE_ID = "com.origaminotes.app.extra.NOTE_ID"

/**
 * Widgets run outside the Compose UI, so they cannot see a ViewModel. They reach the same
 * repositories the app uses, straight from the application.
 */
internal fun containerOf(context: Context): AppContainer =
    (context.applicationContext as OrigamiNotesApplication).container

/** Intent that opens [noteId], or the note list when null. */
fun openAppIntent(context: Context, noteId: Long? = null): Intent =
    Intent(context, MainActivity::class.java).apply {
        // A distinct action per target: without it the system reuses one PendingIntent for every
        // row and every note would open whichever was created first.
        action = if (noteId != null) "open_note_$noteId" else "open_app"
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (noteId != null) putExtra(EXTRA_NOTE_ID, noteId)
    }

/** The note a widget tap asked for, if this intent came from one. */
fun Intent.noteIdToOpen(): Long? = getLongExtra(EXTRA_NOTE_ID, -1L).takeIf { it > 0L }

/**
 * Redraws every widget. Called after any note write, because a widget cannot observe a Flow —
 * it is only composed when the system asks it to update.
 *
 * Must run on the application scope: cancel it halfway and the widget silently keeps stale
 * content until the next write.
 */
suspend fun refreshWidgets(context: Context) {
    val started = SystemClock.elapsedRealtime()
    TasksWidget().updateAll(context)
    OneNoteWidget().updateAll(context)
    OneFolderWidget().updateAll(context)
    Log.d(TAG, "refresh took ${SystemClock.elapsedRealtime() - started}ms")
}

/** The rounded panel every widget is drawn on. */
@Composable
internal fun WidgetSurface(content: @Composable () -> Unit) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.background)
            .cornerRadius(16.dp)
            .padding(10.dp)
    ) { content() }
}

/** A widget's title, in the accent. */
@Composable
internal fun WidgetHeading(text: String, modifier: GlanceModifier = GlanceModifier) {
    Text(
        text = text,
        style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold),
        maxLines = 1,
        modifier = modifier
    )
}

/** One line of muted text: nothing picked, nothing in it, nothing to do. */
@Composable
internal fun Hint(message: String) {
    Text(
        text = message,
        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp)
    )
}

/**
 * Widgets draw in Vision DesignSystem colours, light or dark as the launcher is — not in Glance's
 * own defaults. The same schemes the app is drawn in.
 */
internal val OxygenWidgetColors = ColorProviders(light = LightColorScheme, dark = DarkColorScheme)
