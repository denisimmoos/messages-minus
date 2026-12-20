package com.redpantyhose.messages_minus.data

/**
 * Recently used emoji for the composer: most-recent-first, de-duplicated,
 * capped, and encoded as one string a preference can hold. The separator
 * is a control character no emoji contains, so ZWJ sequences and skin-tone
 * modifiers survive the round trip intact.
 */
object EmojiRecents {

    const val MAX_RECENTS = 24

    private const val SEPARATOR = "\u0001"

    fun normalize(recents: List<String>): List<String> =
        recents.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_RECENTS)

    /** [emoji] at the front, its earlier occurrences gone. */
    fun record(recents: List<String>, emoji: String): List<String> {
        val clean = emoji.trim()
        if (clean.isEmpty()) return normalize(recents)
        return normalize(listOf(clean) + recents)
    }

    fun encode(recents: List<String>): String = normalize(recents).joinToString(SEPARATOR)

    fun decode(stored: String?): List<String> =
        stored?.split(SEPARATOR)?.let(::normalize) ?: emptyList()
}
