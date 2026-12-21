package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.Conversation
import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationPreviewTest {

    private fun convo(
        snippet: String = "hello",
        isMe: Boolean = false,
        draft: String = ""
    ) = Conversation(
        id = 1, address = "+15550001", name = "A", snippet = snippet,
        timestamp = 1, unreadCount = 0, isMe = isMe, draft = draft
    )

    private fun text(
        c: Conversation,
        scheduled: String? = null
    ) = ConversationPreview.text(c, scheduled, "D: ", "S: ", "You: ")

    @Test
    fun draftWinsOverSnippet() {
        assertEquals("D: h", text(convo(draft = "h")))
    }

    @Test
    fun scheduledShowsWhenNoDraft() {
        assertEquals("S: trip", text(convo(), scheduled = "trip"))
    }

    @Test
    fun blankScheduledFallsThrough() {
        assertEquals("hello", text(convo(), scheduled = "  "))
    }

    @Test
    fun outgoingGetsYouPrefixOnly() {
        assertEquals("You: see you", text(convo(snippet = "see you", isMe = true)))
        assertEquals("see you", text(convo(snippet = "see you", isMe = false)))
    }

    @Test
    fun emptyOutgoingSnippetGetsNoPrefix() {
        assertEquals("", text(convo(snippet = "", isMe = true)))
    }

    @Test
    fun linksAreNeverStripped() {
        // #36: Hide links is gone; the preview shows the text as sent.
        assertEquals("check https://example.com", text(convo(snippet = "check https://example.com")))
        assertEquals("D: go https://example.com", text(convo(draft = "go https://example.com")))
    }

    @Test
    fun aDraftIsAlwaysShown() {
        // #13: drafts can no longer be turned off.
        assertEquals("D: half a sentence", text(convo(draft = "half a sentence")))
        assertEquals("D: half a sentence", text(convo(draft = "half a sentence"), scheduled = "trip"))
    }
}
