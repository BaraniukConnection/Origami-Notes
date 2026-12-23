package com.origaminotes.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit migrations for AppDatabase.
 *
 * Versions 1 and 2 were development-only and their exact schemas were not
 * preserved. These migrations perform a clean recreation of both tables so
 * that old installs can upgrade without a crash. Data from pre-v3 installs
 * is not retained (same behaviour as the former fallbackToDestructiveMigration,
 * but explicit and auditable).
 *
 * ACCEPTED: Data loss on v1/v2 → v3 is intentional for development builds
 * where no real user data existed. No production users were on those versions.
 *
 * From version 3 onwards every migration MUST preserve existing data.
 * Use ALTER TABLE / temp-table copy pattern — never DROP the live table.
 */

private fun SupportSQLiteDatabase.recreateTables() {
    // Drop old tables (order matters: notes references folders)
    execSQL("DROP TABLE IF EXISTS `notes`")
    execSQL("DROP TABLE IF EXISTS `folders`")

    execSQL("""
        CREATE TABLE IF NOT EXISTS `folders` (
            `id`        INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `name`      TEXT    NOT NULL,
            `parentId`  INTEGER,
            `sortOrder` INTEGER NOT NULL DEFAULT 0,
            FOREIGN KEY(`parentId`) REFERENCES `folders`(`id`) ON DELETE CASCADE
        )
    """.trimIndent())
    execSQL("CREATE INDEX IF NOT EXISTS `index_folders_parentId` ON `folders` (`parentId`)")

    execSQL("""
        CREATE TABLE IF NOT EXISTS `notes` (
            `id`          INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `title`       TEXT    NOT NULL,
            `content`     TEXT    NOT NULL,
            `folderId`    INTEGER,
            `isPinned`    INTEGER NOT NULL DEFAULT 0,
            `isFullWidth` INTEGER NOT NULL DEFAULT 0,
            `createdAt`   INTEGER NOT NULL,
            `modifiedAt`  INTEGER NOT NULL,
            FOREIGN KEY(`folderId`) REFERENCES `folders`(`id`) ON DELETE SET NULL
        )
    """.trimIndent())
    execSQL("CREATE INDEX IF NOT EXISTS `index_notes_folderId` ON `notes` (`folderId`)")
}

/** v1 → v3: full recreation (v1 schema was not documented). */
val MIGRATION_1_3 = object : Migration(1, 3) {
    override fun migrate(db: SupportSQLiteDatabase) = db.recreateTables()
}

/** v2 → v3: full recreation (v2 schema was not documented). */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) = db.recreateTables()
}

/** v3 → v4: add sortOrder to notes; initialise from createdAt so existing order is preserved. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `notes` ADD COLUMN `sortOrder` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE `notes` SET `sortOrder` = `createdAt`")
    }
}

/**
 * v4 → v5: add lastOpenedAt to notes for the "Last Open" sort mode.
 * Seeded from modifiedAt — the closest thing to "when you last touched this note" that
 * pre-v5 installs recorded. A zero default would bunch every existing note together.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `notes` ADD COLUMN `lastOpenedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE `notes` SET `lastOpenedAt` = `modifiedAt`")
    }
}

/**
 * v5 → v6: add the block structure column.
 *
 * Left NULL on purpose — existing rows keep their plain `content`, and NoteBlocks.decode()
 * wraps that into a single text block on first open. No content is rewritten here, so a bad
 * conversion can't damage existing notes.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `notes` ADD COLUMN `blocks` TEXT")
    }
}

/** v6 → v7: add the note type. Every existing note is a text note. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `notes` ADD COLUMN `type` TEXT NOT NULL DEFAULT 'TEXT'")
    }
}

/**
 * v7 → v8: the time table stopped being a flag inside the blocks JSON and became the note's kind.
 * A task list that had it switched off was always a plain checklist, which is now its own type.
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            UPDATE `notes` SET `type` = 'LIST'
            WHERE `type` = 'TASK_LIST'
              AND `blocks` LIKE '%"timeTable":false%'
            """.trimIndent()
        )
    }
}

/**
 * v8 → v9: pinned notes get a size and an order of their own — Square, Wide, Tall or Full, arranged
 * by hand on the Dashboard instead of following the sort mode.
 */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `notes` ADD COLUMN `pinSize` TEXT NOT NULL DEFAULT 'SQUARE'")
        db.execSQL("ALTER TABLE `notes` ADD COLUMN `pinOrder` INTEGER NOT NULL DEFAULT 0")
        // The old "Full" width is the new Wide; everything else starts Square.
        db.execSQL("UPDATE `notes` SET `pinSize` = 'WIDE' WHERE `isFullWidth` = 1")
    }
}

/** v9 → v10: notes and folders get a stable id of their own, for `.oaf` archives (B38). */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for (table in listOf("notes", "folders")) {
            db.execSQL("ALTER TABLE `$table` ADD COLUMN `uid` TEXT NOT NULL DEFAULT ''")
            db.execSQL("UPDATE `$table` SET `uid` = $RANDOM_UUID")
        }
    }
}

/** A version 4 UUID, made by SQLite anew for every row. */
internal const val RANDOM_UUID =
    "lower(hex(randomblob(4)) || '-' || hex(randomblob(2)) || '-4' || substr(hex(randomblob(2)), 2) || '-' || " +
        "substr('89AB', 1 + (random() & 3), 1) || substr(hex(randomblob(2)), 2) || '-' || hex(randomblob(6)))"
