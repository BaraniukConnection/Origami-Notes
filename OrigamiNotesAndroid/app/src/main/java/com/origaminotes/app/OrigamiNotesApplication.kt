package com.origaminotes.app

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.origaminotes.app.data.AppContainer
import com.origaminotes.app.data.AppDataContainer
import com.origaminotes.app.widget.refreshWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

val Application.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class OrigamiNotesApplication : Application() {
    lateinit var container: AppContainer

    /**
     * Scope for work that must finish even though the screen that started it is gone.
     *
     * Widget redraws are exactly that: they were started from a composition or a ViewModel, and
     * the user's next move is to leave the app and look at the home screen — which tears those
     * scopes down mid-update, so the widget kept showing the old note until some later write
     * happened to redraw it.
     */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppDataContainer(this) {
            // Launched, not awaited: a note write has no reason to block on a redraw.
            appScope.launch { refreshWidgets(this@OrigamiNotesApplication) }
        }
    }
}
