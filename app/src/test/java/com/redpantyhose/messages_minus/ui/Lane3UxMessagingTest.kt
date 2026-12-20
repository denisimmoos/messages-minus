package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.InboundIngest
import com.redpantyhose.messages_minus.data.InboundKind
import com.redpantyhose.messages_minus.data.MmsBlockRouting
import com.redpantyhose.messages_minus.data.NotificationActionExtras
import com.redpantyhose.messages_minus.data.ReactionFallback
import com.redpantyhose.messages_minus.data.SearchFilters
import com.redpantyhose.messages_minus.data.UnreadCountRestore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Lane3UxMessagingTest {

    // Draft autosave

    // Search groundwork

    @Test
    fun anyFilterCoversFromAndMessageFilters() {
        assertFalse(SearchFilters.parse("plain text").filters.hasAnyFilter)
        assertTrue(SearchFilters.parse("from:Campus cat").filters.hasAnyFilter)
        assertTrue(SearchFilters.parse("has:attachment cat").filters.hasAnyFilter)
        assertTrue(SearchFilters.parse("cat").filters.plainText == "cat")
    }

    // Notification extras, mute, unread restore

    @Test
    fun notificationExtrasPreferExactConversationAndSubscription() {
        assertEquals("conversation_id", NotificationActionExtras.EXTRA_CONVERSATION_ID)
        assertEquals("subscription_id", NotificationActionExtras.EXTRA_SUBSCRIPTION_ID)
        assertEquals(7L, NotificationActionExtras.resolveConversationId(7L, 3L))
        assertEquals(3L, NotificationActionExtras.resolveConversationId(-1L, 3L))
        assertNull(NotificationActionExtras.resolveConversationId(-1L, null))
        assertEquals(2, NotificationActionExtras.resolveSubId(2, 1))
        assertEquals(1, NotificationActionExtras.resolveSubId(-1, 1))
    }

    @Test
    fun markUnreadRestoresThePreviousCount() {
        assertEquals(5, UnreadCountRestore.restoredCount(5))
        assertEquals(1, UnreadCountRestore.restoredCount(0))
        assertEquals(1, UnreadCountRestore.restoredCount(-3))
    }

    // Reaction fallback parsing and matching

    @Test
    fun reactionParseStripsOuterQuotes() {
        assertEquals(
            ReactionFallback.Parsed("👍", "hello world", true),
            ReactionFallback.parse("Reacted 👍 to \u201Chello world\u201D")
        )
        assertEquals(
            ReactionFallback.Parsed("❤️", "hi there", false),
            ReactionFallback.parse("Removed ❤️ from \"hi there\"")
        )
        assertEquals("hello world", ReactionFallback.normalizedSnippet(" \u201C hello  world \u201D "))
    }

    @Test
    fun reactionParseReadsIosWordedTapbacks() {
        assertEquals(
            ReactionFallback.Parsed("❤️", "Dune", true),
            ReactionFallback.parse("Loved \u201CDune\u201D")
        )
        assertEquals(
            ReactionFallback.Parsed("👍", "Dune", true),
            ReactionFallback.parse("Liked \u201CDune\u201D")
        )
        assertEquals(
            ReactionFallback.Parsed("😂", "Dune", true),
            ReactionFallback.parse("Laughed at \u201CDune\u201D")
        )
        assertEquals(
            ReactionFallback.Parsed("❓", "Dune", false),
            ReactionFallback.parse("Removed a question mark from \u201CDune\u201D")
        )
        assertEquals(
            ReactionFallback.Parsed("👎", "Dune", false),
            ReactionFallback.parse("Removed a dislike from \u201CDune\u201D")
        )
    }

    @Test
    fun reactionParseDoesNotEatOrdinarySentences() {
        assertNull(ReactionFallback.parse("Loved \"Dune\" the movie"))
        assertNull(ReactionFallback.parse("Removed you from the group"))
        assertNull(ReactionFallback.parse("Reacted to the news"))
        assertNull(ReactionFallback.parse("just a normal message"))
    }

    @Test
    fun reactionMatchIsPrefixAfterNormalisation() {
        assertTrue(ReactionFallback.matchesBody("hello   world again", "\u201Chello world\u201D"))
        assertTrue(ReactionFallback.matchesBody("Hello world", "hello"))
        assertFalse(ReactionFallback.matchesBody("say hello world", "hello"))
        assertFalse(ReactionFallback.matchesBody("hello", ""))
    }

    // MMS and general ingest classification

    @Test
    fun classifyBlocksAMarkedNumberAndNeverOwn() {
        assertEquals(InboundKind.BLOCKED_NUMBER, InboundIngest.classify(true))
        assertEquals(InboundKind.NORMAL, InboundIngest.classify(false))
        assertEquals(InboundKind.NORMAL, InboundIngest.classify(true, isMe = true))
    }

    @Test
    fun mmsRoutingMirrorsSmsAndOnlyDeliveredNotifies() {
        assertEquals(MmsBlockRouting.Decision.BLOCKED_NUMBER, MmsBlockRouting.decide(false, true))
        assertEquals(MmsBlockRouting.Decision.DELIVER, MmsBlockRouting.decide(true, true))
        assertEquals(MmsBlockRouting.Decision.DELIVER, MmsBlockRouting.decide(false, false))
        assertFalse(MmsBlockRouting.shouldNotify(MmsBlockRouting.Decision.BLOCKED_NUMBER))
        assertFalse(MmsBlockRouting.shouldCountUnread(MmsBlockRouting.Decision.BLOCKED_NUMBER))
        assertTrue(MmsBlockRouting.shouldNotify(MmsBlockRouting.Decision.DELIVER))
    }

    // OTP tap-copy

    // Scheduled re-arm after reboot

    @Test
    fun scheduledBodyEditIsWiredThroughTheScreenCallback() {
        val main = generateSequence(java.io.File("").absoluteFile) { it.parentFile }
            .map { java.io.File(it, "app/src/main") }
            .firstOrNull { java.io.File(it, "java").isDirectory }
            ?: error("app/src/main not found")
        val source = java.io.File(
            main, "java/com/redpantyhose/messages_minus/ui/ScheduledMessagesScreen.kt"
        ).readText()
        assertTrue(source.contains("onEditScheduledBody"))
        assertTrue(source.contains("onEditBody"))
        assertTrue(source.contains("settings_scheduled_edit_body"))
        assertTrue(source.contains("trimmed != sm.body.trim()"))
        // No standalone dialog composable: it would need its own preview, and
        // the screen is the exempt, ViewModel-taking surface.
        assertFalse(source.contains("fun ScheduledBodyEditDialog("))
    }
}
