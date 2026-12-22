package com.redpantyhose.messages_minus.data

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase

/** What [read] makes of the first row, or null when the query finds none. */
internal inline fun <T> SQLiteDatabase.firstRow(
    sql: String,
    vararg args: String,
    read: (Cursor) -> T
): T? = rawQuery(sql, args).use { c -> if (c.moveToFirst()) read(c) else null }

/** What [read] makes of every row, in the query's order. */
internal inline fun <T> SQLiteDatabase.allRows(
    sql: String,
    vararg args: String,
    read: (Cursor) -> T
): List<T> = rawQuery(sql, args).use { c -> buildList { while (c.moveToNext()) add(read(c)) } }

/** A `COUNT(*)`, or the number in the first row's first column; 0 without a row. */
internal fun SQLiteDatabase.count(sql: String, vararg args: String): Int =
    firstRow(sql, *args) { it.getInt(0) } ?: 0

/** The ids in the first column of every row. */
internal fun SQLiteDatabase.ids(sql: String, vararg args: String): List<Long> =
    allRows(sql, *args) { it.getLong(0) }

/** `?,?,?`: one placeholder for each of [size] values of an `IN (…)`. */
internal fun placeholders(size: Int): String = List(size) { "?" }.joinToString(",")

/** How many ids go into one `IN (…)`: SQLite before Android 11 takes at most 999. */
internal const val ID_CHUNK = 500

internal fun List<Long>.asArgs(): Array<String> = Array(size) { this[it].toString() }
