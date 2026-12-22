package com.redpantyhose.messages_minus.sms

import com.redpantyhose.messages_minus.R
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationHistoryTest {

    private fun line(text: String, t: Long = 0L, me: Boolean = false) =
        NotificationLine(text, t, me)

    @Test
    fun keepsOnlyTheNewestLines() {
        val many = (1..9).map { line("m$it", it.toLong()) }
        val kept = NotificationHistory.window(many)
        assertEquals(NotificationHistory.MAX_LINES, kept.size)
        assertEquals(listOf("m5", "m6", "m7", "m8", "m9"), kept.map { it.text })
    }

    @Test
    fun staysOldestFirst() {
        val out = NotificationHistory.window((1..3).map { line("m$it", it.toLong()) })
        assertEquals(listOf("m1", "m2", "m3"), out.map { it.text })
        assertEquals(listOf(1L, 2L, 3L), out.map { it.timestamp })
    }

    @Test
    fun dropsBlankLines() {
        val out = NotificationHistory.window(listOf(line(""), line("real"), line("   ")))
        assertEquals(listOf("real"), out.map { it.text })
    }

    @Test
    fun keepsAVoiceNoteLineWithBlankText() {
        // A voice-only MMS is blank in the body column too; the caller gives it
        // a label, so the line has to survive the blank-text filter.
        val note = NotificationLine("", 2L, false, isAudio = true)
        val out = NotificationHistory.window(listOf(line(""), note, line("   ")))
        assertEquals(listOf(note), out)
    }

    @Test
    fun keepsAPictureLineWithBlankText() {
        // A picture-only MMS has a blank body. Dropping it left the whole
        // notification empty (issue #328).
        val picture = NotificationLine("", 2L, false, isImage = true, imageUri = "content://mms/part/7")
        val out = NotificationHistory.window(listOf(line(""), picture, line("   ")))
        assertEquals(listOf(picture), out)
    }

    @Test
    fun keepsAttachmentLinesWithBlankTextAndNamesThem() {
        val clip = NotificationLine("", 1L, false, isVideo = true)
        val card = NotificationLine("", 2L, false, isContact = true)
        assertEquals(listOf(clip, card), NotificationHistory.window(listOf(clip, line(""), card)))
        assertEquals(R.string.chat_media_video, clip.mediaLabel)
        assertEquals(R.string.notif_contact, card.mediaLabel)
        assertNull(line("text").mediaLabel)
    }

    @Test
    fun aGroupLineCarriesItsOwnSender() {
        val ann = NotificationLine("hi", 1L, false, address = "+15550000001")
        val bob = "+15550000002"
        assertEquals("+15550000001", NotificationHistory.senderOf(ann, bob, group = true))
        assertNull("an unknown sender is not the latest one", NotificationHistory.senderOf(line("old"), bob, group = true))
        assertEquals(bob, NotificationHistory.senderOf(ann, bob, group = false))
    }

    @Test
    fun aGroupIsTitledWithItsNameAndPrivacyStaysGeneric() {
        val main = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus") }
            .first { it.isDirectory }
        val poster = File(main, "sms/SmsSupport.kt").readText()
        assertTrue(poster.contains("if (privacyMode) context.getString(R.string.notif_title_private) else groupName ?: senderName"))
        assertTrue(poster.contains(".setConversationTitle(if (privacyMode) effectiveName else groupName ?: effectiveName)"))
        assertTrue(poster.contains("val group = !privacyMode && groupName != null"))
        assertTrue(poster.contains("groupName ?: senderName\n            )"))
        assertTrue(poster.contains("val history = if (privacyMode) emptyList()"))
        val shortcut = File(main, "sms/ConversationShortcut.kt").readText()
        assertTrue(shortcut.contains("putExtra(WidgetIntents.EXTRA_OPEN_CONVERSATION_ID, conversationId)"))
        val repository = File(main, "data/Repository.kt").readText()
        assertTrue(repository.contains("SELECT body,timestamp,media_type,media_uri,address FROM messages"))
    }

    @Test
    fun aSingleMessageIsPassedThrough() {
        val out = NotificationHistory.window(listOf(line("only")))
        assertEquals(1, out.size)
        assertEquals("only", out.first().text)
    }

    @Test
    fun handlesNoMessages() {
        assertTrue(NotificationHistory.window(emptyList()).isEmpty())
    }

    @Test
    fun takeCountIsBoundedByWhatIsUnread() {
        assertEquals(2, NotificationHistory.takeCount(unread = 2, maxLines = 5))
        assertEquals(3, NotificationHistory.takeCount(unread = 3, maxLines = 5))
    }

    @Test
    fun takeCountNeverExceedsTheCap() {
        assertEquals(5, NotificationHistory.takeCount(unread = 40, maxLines = 5))
        assertEquals(5, NotificationHistory.takeCount(unread = 5, maxLines = 5))
    }

    @Test
    fun takeCountAlwaysCarriesTheMessageThatTriggeredThePost() {
        // unread can already be 0 if the chat is on screen, but the notification
        // still has to show the line that caused it.
        assertEquals(1, NotificationHistory.takeCount(unread = 0, maxLines = 5))
        assertEquals(1, NotificationHistory.takeCount(unread = -1, maxLines = 5))
    }

    @Test
    fun summaryCountsUpFromTwo() {
        assertEquals("A", NotificationHistory.summary(1, "A"))
        assertEquals("3 new messages", NotificationHistory.summary(3, "A"))
        assertEquals("A", NotificationHistory.summary(0, "A"))
    }
}
