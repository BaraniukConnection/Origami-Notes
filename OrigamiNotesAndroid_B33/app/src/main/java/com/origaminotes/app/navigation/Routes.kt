package com.origaminotes.app.navigation

import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.origaminotes.core.model.NoteType

/** Every destination of the app and how to address it. Screens never spell a route themselves. */
object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"

    const val ARG_NOTE_ID = "noteId"
    const val ARG_TYPE = "type"
    const val ARG_FOLDER_ID = "folderId"

    /** Stands for "no note" / "no folder": navigation arguments of type Long cannot be null. */
    const val NO_ID = -1L

    const val EDITOR = "editor?$ARG_NOTE_ID={$ARG_NOTE_ID}&$ARG_TYPE={$ARG_TYPE}&$ARG_FOLDER_ID={$ARG_FOLDER_ID}"

    val editorArguments = listOf(
        navArgument(ARG_NOTE_ID) { type = NavType.LongType; defaultValue = NO_ID },
        navArgument(ARG_TYPE) { type = NavType.StringType; defaultValue = NoteType.DEFAULT.name },
        navArgument(ARG_FOLDER_ID) { type = NavType.LongType; defaultValue = NO_ID }
    )

    /** The editor on an existing note. */
    fun editNote(noteId: Long) = "editor?$ARG_NOTE_ID=$noteId"

    /** The editor on a new note of [type], to be filed in [folderId] (`null` = Home). */
    fun newNote(type: NoteType, folderId: Long?) =
        "editor?$ARG_TYPE=${type.name}" + (folderId?.let { "&$ARG_FOLDER_ID=$it" } ?: "")
}
