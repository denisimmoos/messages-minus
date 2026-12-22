package com.redpantyhose.messages_minus.data

import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.IOException

/** Copies of the live database that hold everything written so far. */
internal object DatabaseFiles {

    private const val FOLD_ATTEMPTS = 3

    /**
     * Folds the write-ahead log into the main file. The pragma only runs once
     * its row is read, and that row says whether a busy connection held some
     * of the log back.
     */
    fun foldJournal(database: SQLiteDatabase): Boolean =
        database.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use {
            it.moveToFirst() && isFolded(it.getInt(0), it.getInt(1), it.getInt(2))
        }

    fun isFolded(busy: Int, logPages: Int, foldedPages: Int): Boolean =
        busy == 0 && logPages == foldedPages

    /** Copies the main file while a transaction keeps every writer out. */
    fun copy(database: SQLiteDatabase, target: File) {
        if ((1..FOLD_ATTEMPTS).none { foldJournal(database) }) throw IOException("The message database is busy")
        database.beginTransactionNonExclusive()
        try {
            File(database.path).copyTo(target, overwrite = true)
        } finally {
            database.endTransaction()
        }
    }
}
