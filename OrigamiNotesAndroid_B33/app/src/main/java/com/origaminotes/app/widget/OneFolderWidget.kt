package com.origaminotes.app.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle

/** The latest notes of one folder the user picks; tap one to open it. */
class OneFolderWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val repository = containerOf(context).notes
        val folderId = targetIdOf(context, id)
        val folder = folderId?.let { repository.getFolder(it) }
        val notes = if (folder == null) emptyList() else {
            repository.getNotes()
                .filter { it.folderId == folder.id }
                .sortedByDescending { it.modifiedAt }
                .take(12)
        }

        provideContent {
            GlanceTheme(colors = OxygenWidgetColors) {
                OneItemFrame(
                    heading = folder?.name ?: "One Folder",
                    appWidgetId = appWidgetId,
                    kind = WidgetPickKind.FOLDER,
                    hasTarget = folder != null,
                    emptyHint = "Tap to choose a folder"
                ) {
                    val context = LocalContext.current
                    if (notes.isEmpty()) {
                        Hint("Folder is empty")
                    } else {
                        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                            items(notes, itemId = { it.id }) { note ->
                                Column(
                                    modifier = GlanceModifier
                                        .fillMaxWidth()
                                        .background(GlanceTheme.colors.surfaceVariant)
                                        .cornerRadius(10.dp)
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                        .clickable(
                                            actionStartActivity(openAppIntent(context, note.id))
                                        )
                                ) {
                                    Text(
                                        text = note.title.ifBlank { "(Untitled)" },
                                        style = TextStyle(
                                            color = GlanceTheme.colors.onSurface,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        maxLines = 1
                                    )
                                    val snippet = note.content.replace('\n', ' ').trim()
                                    if (snippet.isNotEmpty()) {
                                        Text(
                                            text = snippet,
                                            style = TextStyle(
                                                color = GlanceTheme.colors.onSurfaceVariant,
                                                fontSize = 11.sp
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }
                                Spacer(GlanceModifier.height(6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

class OneFolderWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OneFolderWidget()
}
