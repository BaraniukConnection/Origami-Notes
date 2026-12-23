package com.origaminotes.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.DarkStyle
import com.origaminotes.core.model.MediaMode
import com.origaminotes.core.model.NoteSortMode
import com.origaminotes.core.model.NoteType
import com.origaminotes.core.model.TaskLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The one preferences file. Only [SettingsRepository] may hold it: DataStore allows one owner per file. */
internal val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Everything the user can set, as one value. */
data class AppSettings(
    /** Light until the user picks otherwise: the design system's primary theme. */
    val darkTheme: Boolean = false,
    /** The dark theme's grounds. Kept while the light theme is on, so switching back restores it. */
    val darkStyle: DarkStyle = DarkStyle.DEFAULT,
    val sortMode: NoteSortMode = NoteSortMode.DEFAULT,
    /** Whether tapping a link asks for confirmation first. */
    val confirmLinkOpen: Boolean = true,
    val completedTaskPlacement: CompletedPlacement = CompletedPlacement.DEFAULT,
    val completedListPlacement: CompletedPlacement = CompletedPlacement.DEFAULT,
    /** How many items a list or task card previews on the Dashboard. Pinned notes follow their size. */
    val listPreviewItems: Int = DEFAULT_LIST_PREVIEW_ITEMS,
    /** Whether media put in a note is copied or moved to [mediaFolder]. */
    val mediaMode: MediaMode = MediaMode.KEEP,
    /** The OrigamiNotes folder, chosen by the user: a document address. Set whenever [mediaMode] needs it. */
    val mediaFolder: String? = null,
    /**
     * The app version whose what's-new screen has already been dismissed. A version rather than a
     * flag, so a new release shows the screen once again without a new preference each time.
     */
    val whatsNewSeenVersion: String? = null,
    /**
     * False until the stored values have been read. The defaults above are what is drawn until
     * then; anything that must not act on a default — the what's-new screen — waits for this.
     */
    val loaded: Boolean = false
) {
    /**
     * Where finished items go in a note of [type]. Two settings, not one: a Task board and a
     * shopping list are ticked off for different reasons.
     */
    fun completedPlacementFor(type: NoteType): CompletedPlacement =
        if (type.taskLayout == TaskLayout.CHECKLIST) completedListPlacement else completedTaskPlacement

    companion object {
        const val MAX_LIST_PREVIEW_ITEMS = 4
        const val DEFAULT_LIST_PREVIEW_ITEMS = 2
    }
}

/** Reads and writes [AppSettings]. The key strings live here and nowhere else. */
class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
    scope: CoroutineScope
) {
    /**
     * Shared by every screen, so a screen opened later starts from the real values instead of
     * flashing the defaults. Starts reading on first use and then stays warm for the process.
     */
    val settings: StateFlow<AppSettings> = dataStore.data
        .map { it.toSettings() }
        .stateIn(scope, SharingStarted.Lazily, AppSettings())

    /** The stored values, read now — for callers that cannot wait on [settings], such as widgets. */
    suspend fun current(): AppSettings = dataStore.data.first().toSettings()

    suspend fun setDarkTheme(dark: Boolean) = set(DARK_THEME, dark)
    suspend fun setDarkStyle(style: DarkStyle) = set(DARK_STYLE, style.name)
    suspend fun setSortMode(mode: NoteSortMode) = set(SORT_MODE, mode.name)
    suspend fun setConfirmLinkOpen(confirm: Boolean) = set(CONFIRM_LINKS, confirm)
    suspend fun setCompletedTaskPlacement(placement: CompletedPlacement) = set(COMPLETED_TASKS, placement.name)
    suspend fun setCompletedListPlacement(placement: CompletedPlacement) = set(COMPLETED_LIST, placement.name)
    suspend fun setListPreviewItems(count: Int) =
        set(LIST_PREVIEW_ITEMS, count.coerceIn(1, AppSettings.MAX_LIST_PREVIEW_ITEMS))
    suspend fun setMediaMode(mode: MediaMode) = set(MEDIA_MODE, mode.name)
    suspend fun setMediaFolder(folder: String) = set(MEDIA_FOLDER, folder)
    suspend fun markWhatsNewSeen(version: String) = set(WHATS_NEW_SEEN, version)

    /** One-off repair of the plain-text mirrors; see `PlainMirrorRepair` in the app. */
    suspend fun isPlainMirrorRepaired(): Boolean = dataStore.data.first()[PLAIN_MIRROR_REPAIRED] == true
    suspend fun markPlainMirrorRepaired() = set(PLAIN_MIRROR_REPAIRED, true)

    /** One-off rewrite of entity-encoded block HTML to UTF-8; see `StoredHtmlRepair`. */
    suspend fun isBlockHtmlRepaired(): Boolean = dataStore.data.first()[BLOCK_HTML_REPAIRED] == true
    suspend fun markBlockHtmlRepaired() = set(BLOCK_HTML_REPAIRED, true)

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private fun Preferences.toSettings() = AppSettings(
        darkTheme = this[DARK_THEME] ?: false,
        darkStyle = DarkStyle.fromName(this[DARK_STYLE]),
        // fromName tolerates unknown/absent stored values, so a renamed entry can't crash startup.
        sortMode = NoteSortMode.fromName(this[SORT_MODE]),
        confirmLinkOpen = this[CONFIRM_LINKS] ?: true,
        completedTaskPlacement = CompletedPlacement.fromName(this[COMPLETED_TASKS]),
        completedListPlacement = CompletedPlacement.fromName(this[COMPLETED_LIST]),
        listPreviewItems = (this[LIST_PREVIEW_ITEMS] ?: AppSettings.DEFAULT_LIST_PREVIEW_ITEMS)
            .coerceIn(1, AppSettings.MAX_LIST_PREVIEW_ITEMS),
        mediaMode = MediaMode.fromName(this[MEDIA_MODE]),
        mediaFolder = this[MEDIA_FOLDER],
        whatsNewSeenVersion = this[WHATS_NEW_SEEN],
        loaded = true
    )

    // Stored names: changing one silently resets that setting for every user.
    private companion object {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DARK_STYLE = stringPreferencesKey("dark_style")
        val SORT_MODE = stringPreferencesKey("note_sort_mode")
        val CONFIRM_LINKS = booleanPreferencesKey("confirm_link_open")
        val COMPLETED_TASKS = stringPreferencesKey("completed_task_placement")
        val COMPLETED_LIST = stringPreferencesKey("completed_list_placement")
        val LIST_PREVIEW_ITEMS = intPreferencesKey("list_preview_items")
        val MEDIA_MODE = stringPreferencesKey("media_mode")
        val MEDIA_FOLDER = stringPreferencesKey("media_folder")
        val WHATS_NEW_SEEN = stringPreferencesKey("whats_new_seen_version")
        val PLAIN_MIRROR_REPAIRED = booleanPreferencesKey("plain_mirror_repaired_v2")
        val BLOCK_HTML_REPAIRED = booleanPreferencesKey("block_html_utf8_repaired_v1")
    }
}
