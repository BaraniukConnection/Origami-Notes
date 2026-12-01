package com.origaminotes.core.data

import android.content.Context
import com.origaminotes.core.data.db.AppDatabase
import kotlinx.coroutines.CoroutineScope

/**
 * The app's long-lived objects, built once by the Application and handed to whoever needs them.
 *
 * [onDataChanged] is supplied from above rather than imported here, so the data layer stays
 * unaware of widgets.
 */
class AppContainer(
    context: Context,
    /** Outlives every screen: writes started on it finish even after the screen is gone. */
    val appScope: CoroutineScope,
    onDataChanged: suspend () -> Unit = {}
) {
    private val appContext = context.applicationContext

    val notes: NotesRepository by lazy {
        val database = AppDatabase.getDatabase(appContext)
        NotesRepository(database, database.noteDao(), database.folderDao(), onDataChanged)
    }

    val settings: SettingsRepository by lazy {
        SettingsRepository(appContext.settingsDataStore, appScope)
    }
}
