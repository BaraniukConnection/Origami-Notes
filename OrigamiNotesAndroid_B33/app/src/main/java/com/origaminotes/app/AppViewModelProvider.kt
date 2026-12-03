package com.origaminotes.app

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.origaminotes.app.feature.editor.EditorViewModel
import com.origaminotes.app.feature.home.HomeViewModel
import com.origaminotes.app.feature.settings.SettingsViewModel
import com.origaminotes.core.data.AppContainer

/**
 * Builds every ViewModel from the [AppContainer]. A new screen registers its ViewModel here and
 * asks for it with `viewModel(factory = AppViewModelProvider.Factory)`.
 */
object AppViewModelProvider {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer { container().run { AppViewModel(notes, settings, appScope) } }
        initializer { container().run { HomeViewModel(notes, settings, appScope) } }
        initializer { container().run { EditorViewModel(createSavedStateHandle(), notes, settings, appScope) } }
        initializer { container().run { SettingsViewModel(notes, settings, appScope) } }
    }

    private fun CreationExtras.container(): AppContainer =
        (this[APPLICATION_KEY] as OrigamiNotesApplication).container
}
