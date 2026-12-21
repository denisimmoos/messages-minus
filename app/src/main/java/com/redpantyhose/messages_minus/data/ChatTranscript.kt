package com.redpantyhose.messages_minus.data

/**
 * Messages as one shareable text (#33): oldest first, each headed by who
 * sent it, their phone number and when.
 */
object ChatTranscript {
    /**
     * Above this, a share goes out as a .txt file. One Binder transaction
     * carries about 1 MB, shared by the whole startActivity call, and the
     * chooser holds the text twice (extra and ClipData) at two bytes a char:
     * 40,000 chars stay well below it, 100,000 could crash the share.
     */
    const val MAX_TEXT_CHARS = 40_000

    /** [number] is the sender's address; null for your own messages. */
    data class Entry(val sender: String, val timestamp: Long, val body: String, val number: String? = null)

    /** "Name (number)", or just the number when no contact name is known. */
    fun senderLabel(sender: String, number: String?): String {
        val name = plain(sender)
        val n = plain(number.orEmpty())
        if (n.isEmpty()) return name
        if (name.isEmpty() || sameNumber(name, n)) return n
        return "$name ($n)"
    }

    /**
     * An unknown sender's display name is its number, often in national form
     * ("555-0101" for "+15550101"): the same number, so it is named once.
     */
    private fun sameNumber(name: String, number: String): Boolean {
        if (name.any { it.isLetter() }) return name == number
        // A national trunk prefix ("079…" for "+4179…") is not part of the number.
        val a = digits(name).trimStart('0')
        val b = digits(number).trimStart('0')
        return a == b || (minOf(a.length, b.length) >= 6 && (a.endsWith(b) || b.endsWith(a)))
    }

    /** Drops the direction marks the app wraps names and numbers in for display. */
    private fun plain(s: String) = s.replace(Regex("[\u200E\u200F\u202A-\u202E\u2066-\u2069]"), "").trim()

    private fun digits(s: String) = s.filter { it.isDigit() }.ifEmpty { s }

    fun format(entries: List<Entry>, formatTime: (Long) -> String): String =
        entries
            .filter { it.body.isNotBlank() }
            .sortedBy { it.timestamp }
            .joinToString("\n\n") { "${senderLabel(it.sender, it.number)} · ${formatTime(it.timestamp)}\n${it.body.trim()}" }

    fun fitsAsText(text: String): Boolean = text.length <= MAX_TEXT_CHARS

    /** A file name for the .txt share: the chat's name without characters file systems refuse. */
    fun fileName(chatName: String): String {
        val safe = chatName.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "").trim().take(60)
        return (safe.ifBlank { "chat" }) + ".txt"
    }
}
