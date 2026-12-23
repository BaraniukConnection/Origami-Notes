package com.origaminotes.core.model

/** What happens to a photo, video or sound when it is put in a note (B38). */
enum class MediaMode(val label: String, val detail: String) {
    /** The note points at the file where it is. Nothing is copied. */
    KEEP("Keep", "Notes point at files where they are. Delete the original, and it is gone from the note too."),
    /** A copy goes to the OrigamiNotes folder; the original stays. */
    COPY("Copy", "A copy goes to your OrigamiNotes folder. The original stays where it is."),
    /** The file goes to the OrigamiNotes folder; the original is deleted once the copy is checked. */
    MOVE("Move", "The file goes to your OrigamiNotes folder. The original is deleted once the note is saved.");

    companion object {
        fun fromName(name: String?): MediaMode = entries.firstOrNull { it.name == name } ?: KEEP
    }
}
