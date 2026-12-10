package com.origaminotes.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.origaminotes.app.feature.whatsnew.WhatsNewScreen
import com.origaminotes.app.navigation.AppNavHost
import com.origaminotes.app.ui.common.DialogHost
import com.origaminotes.app.ui.common.SelectFolderDialog
import com.origaminotes.app.ui.common.SelectNoteDialog
import com.origaminotes.app.ui.theme.OrigamiNotesTheme
import com.origaminotes.app.widget.WidgetPickKind
import com.origaminotes.app.widget.WidgetPickRequest
import com.origaminotes.app.widget.setWidgetTarget

/** The root of the UI: the theme, the what's-new gate, and under them the screens. */
@Composable
fun OrigamiNotesApp(
    /** Set when a widget tap asked for a specific note. */
    openNoteId: Long?,
    onOpenNoteHandled: () -> Unit,
    /** Set when a One-* widget needs its target chosen. */
    widgetPick: WidgetPickRequest?,
    onWidgetPickHandled: () -> Unit,
    viewModel: AppViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val settings by viewModel.settings.collectAsState()
    // Held here, above the what's-new gate: a note a widget asked for just before the gate came
    // up is still on the back stack when it is dismissed.
    val navController = rememberNavController()

    OrigamiNotesTheme(darkTheme = settings.darkTheme, darkStyle = settings.darkStyle) {
    // Every dialog of the app is drawn here, over the screens, so it can be glass over them.
    DialogHost {
        val appVersion = stringResource(R.string.app_version)
        // Not before the settings are read: the defaults say "never seen", and acting on that
        // would flash the screen on every cold start.
        if (settings.loaded && settings.whatsNewSeenVersion != appVersion) {
            // Covers everything while it is up, so the app is not usable behind it.
            WhatsNewScreen(onDismiss = { viewModel.markWhatsNewSeen(appVersion) })
        } else {
            // Rendered over whatever screen is showing: a widget tap can land at any moment, and
            // the picker is a decision about the widget, not about the current screen.
            if (widgetPick != null) WidgetTargetPicker(widgetPick, viewModel, onWidgetPickHandled)

            AppNavHost(navController, openNoteId = openNoteId, onOpenNoteHandled = onOpenNoteHandled)
        }
    }
    }
}

/** Chooses what the widget behind [request] shows: a note or a folder, by what it asked for. */
@Composable
private fun WidgetTargetPicker(request: WidgetPickRequest, viewModel: AppViewModel, onDone: () -> Unit) {
    val context = LocalContext.current
    fun commit(targetId: Long) {
        setWidgetTarget(context, request, targetId)
        onDone()
    }

    when (request.kind) {
        WidgetPickKind.NOTE -> {
            val notes by viewModel.allNotes.collectAsState()
            // Every note, whatever its kind — the widget renders whichever is picked.
            SelectNoteDialog(notes = notes, excludeNoteId = null, onSelect = { commit(it.id) }, onDismiss = onDone)
        }
        WidgetPickKind.FOLDER -> {
            val folders by viewModel.allFolders.collectAsState()
            SelectFolderDialog(
                folders = folders,
                title = "Folder for widget",
                onSelect = { commit(it.id) },
                onDismiss = onDone
            )
        }
    }
}
