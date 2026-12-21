package com.redpantyhose.messages_minus.data

/**
 * Several messages, or a whole chat, as one shareable text (#33): oldest
 * first, each message headed by who sent it and when.
 */
object ChatTranscript {
    /** Above this, a share goes out as a .txt file: Android caps the text one share can carry. */
    const val MAX_TEXT_CHARS = 100_000

    data class Entry(val sender: String, val timestamp: Long, val body: String)

    fun format(entries: List<Entry>, formatTime: (Long) -> String): String =
        entries
            .filter { it.body.isNotBlank() }
            .sortedBy { it.timestamp }
            .joinToString("\n\n") { "${it.sender} · ${formatTime(it.timestamp)}\n${it.body.trim()}" }

    fun fitsAsText(text: String): Boolean = text.length <= MAX_TEXT_CHARS

    /** A file name for the .txt share: the chat's name without characters file systems refuse. */
    fun fileName(chatName: String): String {
        val safe = chatName.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "").trim().take(60)
        return (safe.ifBlank { "chat" }) + ".txt"
    }
}
