package com.redpantyhose.messages_minus.data

import android.database.sqlite.SQLiteDatabase
import java.io.File

/**
 * Which build's schema a backup file was written with.
 *
 * The schema only ever moves forward, so a backup can be *older* than the app
 * (SQLite upgrades it in place) or *newer* (this build cannot open it at all).
 * Restoring a newer file by swapping it in left the live database unopenable —
 * SQLiteOpenHelper answers with "Can't downgrade database from version 36 to
 * 35" and the app opens on an empty database the next time. The import reads
 * this first: a same or somewhat older file is used directly, a newer or very
 * old one goes through the row-wise merge, which knows only the columns it was
 * written against.
 */
object BackupSchema {

    enum class Relation {
        /** Written by an older build; SQLite will run the upgrade ladder. */
        OLDER,

        /** Same schema version as this build. */
        SAME,

        /** Written by a newer build; never opened in place. */
        NEWER,

        /** No version recorded (not a database this app wrote). */
        UNKNOWN
    }

    /** `backupVersion` is the file's `user_version`, or null when unreadable. */
    fun relation(backupVersion: Int?, appVersion: Int): Relation = when {
        backupVersion == null || backupVersion <= 0 -> Relation.UNKNOWN
        backupVersion < appVersion -> Relation.OLDER
        backupVersion > appVersion -> Relation.NEWER
        else -> Relation.SAME
    }

    /**
     * The upgrade step below this version rebuilds the conversations table, and
     * dropping the old one takes every message with it. An older file is merged
     * row by row instead.
     */
    private const val OLDEST_UPGRADABLE = 26

    /** Whether the file can become the live database, upgraded if it is older. */
    fun importsDirectly(backupVersion: Int, appVersion: Int): Boolean =
        backupVersion in OLDEST_UPGRADABLE..appVersion

    /** Whether the file is a message database at all, not just any SQLite file. */
    fun isBackup(relation: Relation, tables: Set<String>): Boolean =
        relation != Relation.UNKNOWN && tables.containsAll(listOf("conversations", "messages"))

    fun tables(file: File): Set<String> = runCatching {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c ->
                buildSet { while (c.moveToNext()) add(c.getString(0)) }
            }
        }
    }.getOrDefault(emptySet())

    /** SQLite's own check for a damaged file. */
    fun isIntact(file: File): Boolean = runCatching {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("PRAGMA quick_check(1)", null).use { it.moveToFirst() && it.getString(0) == "ok" }
        }
    }.getOrDefault(false)

    /**
     * The file's `user_version`, or null when it cannot be read.
     *
     * Read-only: this must never create, migrate or otherwise touch the file.
     */
    fun read(file: File): Int? = runCatching {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
            .use { it.version }
    }.getOrNull()
}
