package com.redpantyhose.messages_minus.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList

/**
 * What waits in each chat's composer, and the photo a camera was asked for.
 *
 * It belongs to the app, not to the chat screen or the activity: turning the
 * phone, contact details and the app lock throw the screen away, and Back from
 * the list ends the activity. Main thread only.
 */
internal class PendingAttachments<T : Any>(
    private val write: (T) -> String,
    private val read: (String) -> T
) {
    private val waiting = HashMap<Long, SnapshotStateList<T>>()
    private val captures = HashMap<Long, T>()
    private val sends = HashMap<Long, SingleFlight>()
    private var used = false

    fun of(chatId: Long): SnapshotStateList<T> {
        used = true
        return waiting.getOrPut(chatId) { mutableStateListOf() }
    }

    fun waitsIn(chatId: Long): Boolean = waiting[chatId]?.isNotEmpty() == true

    /** Empties every chat, in place because a screen may hold its list, and returns what waited. */
    fun clear(): List<T> {
        val dropped = waiting.values.flatten() + captures.values
        waiting.values.forEach { it.clear() }
        captures.clear()
        return dropped
    }

    /** Guards the send of this chat's attachments, also across a rebuilt screen. */
    fun sendOf(chatId: Long): SingleFlight = sends.getOrPut(chatId) { SingleFlight() }

    fun awaitCapture(chatId: Long, file: T) {
        used = true
        captures[chatId] = file
    }

    fun takeCapture(chatId: Long): T? = captures.remove(chatId)

    /** For a killed app; [restore] reads it back. */
    fun save(): ArrayList<String> {
        val lines = ArrayList<String>()
        waiting.forEach { (chat, items) -> items.forEach { lines += "$WAITING $chat ${write(it)}" } }
        captures.forEach { (chat, file) -> lines += "$CAPTURE $chat ${write(file)}" }
        return lines
    }

    /** Does nothing once in use: a rebuilt activity saved an older state than this holds. */
    fun restore(lines: List<String>) {
        if (used) return
        lines.forEach { line ->
            val (kind, chat, item) = line.split(' ', limit = 3).takeIf { it.size == 3 } ?: return@forEach
            val chatId = chat.toLongOrNull() ?: return@forEach
            if (kind == CAPTURE) awaitCapture(chatId, read(item)) else of(chatId).add(read(item))
        }
    }

    private companion object {
        const val WAITING = "waiting"
        const val CAPTURE = "capture"
    }
}
