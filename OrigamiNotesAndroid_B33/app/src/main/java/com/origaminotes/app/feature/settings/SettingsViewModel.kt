package com.origaminotes.app.feature.settings

import java.io.File
import com.origaminotes.core.model.MediaMode
import com.origaminotes.core.logic.oaf.OafResult
import com.origaminotes.app.ui.common.launchReported
import com.origaminotes.app.files.MediaFolder
import com.origaminotes.app.files.DeviceFiles
import com.origaminotes.app.files.CreateFile
import com.origaminotes.app.R
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import com.origaminotes.app.ui.common.launchLogged
import com.origaminotes.core.data.AppSettings
import com.origaminotes.core.data.NotesRepository
import com.origaminotes.core.data.SettingsRepository
import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.DarkStyle
import kotlinx.coroutines.CoroutineScope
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

    /** What is running now — a backup with videos takes a while — or `null`. */
    var busy by mutableStateOf<String?>(null)
        private set

    fun exportTo(app: Context, uri: Uri) = working(app, "Exporting…", "export the notes") {
        var done = OafResult(0)
        CreateFile.write(app, uri) { out ->
            done = notes.exportAll(out, DeviceFiles(app, settingsRepository.current()), app.getString(R.string.app_version))
        }
        "Exported ${done.notes} notes" + if (done.missingMedia == 0) "" else ". ${done.missingMedia} file(s) could not be read"
    }

    /** Reads an `.oaf` archive, or a JSON backup from before B38. */
    fun importFrom(app: Context, uri: Uri) = working(app, "Importing…", "import this file") {
        // An archive is read out of order, which a stream from another app does not allow.
        val file = File.createTempFile("import", null, app.cacheDir)
        try {
            (app.contentResolver.openInputStream(uri) ?: error("$uri cannot be read")).use { data -> file.outputStream().use { data.copyTo(it) } }
            val isArchive = file.inputStream().use { it.read() == 'P'.code && it.read() == 'K'.code }
            val done = if (isArchive) notes.importArchive(file, DeviceFiles(app, settingsRepository.current())) else notes.importJson(file.readText())
            buildString {
                append("Imported ${done.notes} note(s)")
                if (done.folders > 0) append(" and ${done.folders} folder(s)")
                if (done.missingMedia > 0) append(". ${done.missingMedia} file(s) were not in it")
                if (done.newerVersion) append(". It was made by a newer version, so some content may not show")
            }
        } finally {
            file.delete()
        }
    }

    private fun working(app: Context, label: String, what: String, block: suspend () -> String) {
        if (busy != null) return
        busy = label
        appScope.launchReported(app, what) { block() }.invokeOnCompletion { busy = null }
    }

    fun setMediaMode(mode: MediaMode) = write("save the media setting") { settingsRepository.setMediaMode(mode) }

    /** The place picked for the OrigamiNotes folder; [mode] is what asked for one. */
    fun setMediaFolder(app: Context, tree: Uri, mode: MediaMode) = appScope.launchReported(app, "use this folder") {
        val folder = MediaFolder.choose(app, tree)
        settingsRepository.setMediaFolder(folder.toString())
        settingsRepository.setMediaMode(mode)
        "New media goes to ${MediaFolder.label(folder)}"
    }

    private fun write(what: String, block: suspend () -> Unit) {
        appScope.launchLogged(what) { block() }
    }
}
