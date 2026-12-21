package com.redpantyhose.messages_minus.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A notification is filed under Conversations only when it names a published
 * shortcut. The shortcut needs a conversation to key on and a sender that can
 * be replied to.
 */
class ConversationShortcutTest {

    @Test
    fun attachesOnlyWhenThereIsAConversationToKeyTheShortcutOn() {
        assertFalse(ConversationShortcut.shouldAttach(conversationId = null, replyable = true))
        assertTrue(ConversationShortcut.shouldAttach(conversationId = 7L, replyable = true))
    }

    @Test
    fun aSenderThatCannotBeRepliedToGetsNoShortcut() {
        assertFalse(ConversationShortcut.shouldAttach(conversationId = 7L, replyable = false))
    }

    @Test
    fun shortcutIdsAreStableAndPerConversation() {
        assertEquals(ConversationShortcut.shortcutId(7L), ConversationShortcut.shortcutId(7L))
        assertTrue(ConversationShortcut.shortcutId(7L) != ConversationShortcut.shortcutId(8L))
    }
}
