package com.origaminotes.app.feature.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import com.origaminotes.app.ui.common.launchLogged
import com.origaminotes.core.data.AppSettings
import com.origaminotes.core.data.NotesRepository
import com.origaminotes.core.data.SettingsRepository
import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.DarkStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow

class SettingsViewModel(
    private val notes: NotesRepository,
    private val settingsRepository: SettingsRepository,
    /** Writes run here: a backup must not be cut short by leaving the screen. */
    private val appScope: CoroutineScope
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings

    fun setDarkTheme(dark: Boolean) = write("save the theme") { settingsRepository.setDarkTheme(dark) }

    fun setDarkStyle(style: DarkStyle) = write("save the dark style") { settingsRepository.setDarkStyle(style) }

    /** Links ask before opening again — the way back from "Don't ask again". */
    fun resetLinkConfirm() = write("save the link setting") { settingsRepository.setConfirmLinkOpen(true) }

    fun setCompletedTaskPlacement(placement: CompletedPlacement) =
        write("save the task placement") { settingsRepository.setCompletedTaskPlacement(placement) }

    fun setCompletedListPlacement(placement: CompletedPlacement) =
        write("save the list placement") { settingsRepository.setCompletedListPlacement(placement) }

    fun setListPreviewItems(count: Int) =
        write("save the preview size") { settingsRepository.setListPreviewItems(count) }

    fun exportTo(resolver: ContentResolver, uri: Uri) {
        appScope.launchLogged("export a backup", Dispatchers.IO) {
            val json = notes.exportBackup()
            resolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
        }
    }

    fun importFrom(resolver: ContentResolver, uri: Uri) {
        appScope.launchLogged("import a backup", Dispatchers.IO) {
            val json = resolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: return@launchLogged
            notes.importBackup(json)
        }
    }

    private fun write(what: String, block: suspend () -> Unit) {
        appScope.launchLogged(what) { block() }
    }
}
