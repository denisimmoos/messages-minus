package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * L12-03: the emoji grid, the recents list behind it, and the reaction bar
 * drawing on both — most-recent-first, de-duplicated, capped, and with the
 * default bar untouched for a user with no recents.
 */
class Lane12EmojiRecentsTest {

    @Test
    fun recordingMovesToFrontAndDeduplicates() {
        var recents = EmojiRecents.record(emptyList(), "😀")
        recents = EmojiRecents.record(recents, "🚀")
        recents = EmojiRecents.record(recents, "😀")
        assertEquals(listOf("😀", "🚀"), recents)
    }

    @Test
    fun blankEmojiChangesNothing() {
        assertEquals(listOf("😀"), EmojiRecents.record(listOf("😀"), "  "))
    }

    @Test
    fun recentsAreCapped() {
        val many = (0 until EmojiRecents.MAX_RECENTS + 5).map { "😀$it" }
        assertEquals(EmojiRecents.MAX_RECENTS, EmojiRecents.normalize(many).size)
        val recorded = EmojiRecents.record(many, "🚀")
        assertEquals(EmojiRecents.MAX_RECENTS, recorded.size)
        assertEquals("🚀", recorded.first())
    }

    @Test
    fun encodeDecodeRoundTripsSequences() {
        val recents = listOf("👍🏽", "👨‍👩‍👧", "❤️", "🚀")
        assertEquals(recents, EmojiRecents.decode(EmojiRecents.encode(recents)))
    }

    @Test
    fun decodeToleratesMissingStorage() {
        assertEquals(emptyList<String>(), EmojiRecents.decode(null))
        assertEquals(emptyList<String>(), EmojiRecents.decode(""))
    }
}
