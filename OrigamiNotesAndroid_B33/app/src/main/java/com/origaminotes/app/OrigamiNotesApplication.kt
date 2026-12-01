package com.origaminotes.app

import android.app.Application
import com.origaminotes.app.widget.refreshWidgets
import com.origaminotes.core.data.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class OrigamiNotesApplication : Application() {

    /**
     * Scope for work that must finish even though the screen that started it is gone.
     *
     * Saving a note and redrawing the widgets are exactly that: they are started from a screen,
     * and the user's next move is to leave it — which tears a screen's own scope down mid-write.
     */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this, appScope) {
            // Launched, not awaited: a note write has no reason to block on a redraw.
            appScope.launch { refreshWidgets(this@OrigamiNotesApplication) }
        }
    }
}
