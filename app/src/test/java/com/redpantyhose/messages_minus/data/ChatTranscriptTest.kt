package com.redpantyhose.messages_minus.data

import com.redpantyhose.messages_minus.data.ChatTranscript.Entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatTranscriptTest {

    private val time: (Long) -> String = { "t$it" }

    @Test
    fun everyMessageShowsSenderAndTimeOldestFirst() {
        val text = ChatTranscript.format(
            listOf(
                Entry("You", 20, "Yes, 19:30"),
                Entry("Priya Raman", 10, "Dinner on Friday?\n")
            ),
            time
        )
        assertEquals("Priya Raman · t10\nDinner on Friday?\n\nYou · t20\nYes, 19:30", text)
    }

    @Test
    fun receivedMessagesCarryTheSendersNumber() {
        val text = ChatTranscript.format(
            listOf(
                Entry("Priya Raman", 10, "Dinner?", number = "+1 555 0101"),
                Entry("You", 20, "Yes")
            ),
            time
        )
        assertEquals("Priya Raman (+1 555 0101) · t10\nDinner?\n\nYou · t20\nYes", text)
    }

    @Test
    fun anUnknownSenderIsNamedByTheNumberOnce() {
        assertEquals("+1 555 0101", ChatTranscript.senderLabel("+1 555 0101", "+1 555 0101"))
        assertEquals("+1 555 0101", ChatTranscript.senderLabel("+15550101", "+1 555 0101"))
        assertEquals("HDFCBK", ChatTranscript.senderLabel("HDFCBK", "HDFCBK"))
        assertEquals("+1 555 0101", ChatTranscript.senderLabel("", "+1 555 0101"))
        assertEquals("You", ChatTranscript.senderLabel("You", null))
        assertEquals(
            "Priya Raman (+15550101)",
            ChatTranscript.senderLabel("\u2068Priya Raman\u2069", "\u200E+15550101")
        )
    }

    @Test
    fun messagesWithoutTextAreLeftOut() {
        val text = ChatTranscript.format(listOf(Entry("A", 1, " "), Entry("B", 2, "hi")), time)
        assertEquals("B · t2\nhi", text)
        assertEquals("", ChatTranscript.format(emptyList(), time))
    }

    @Test
    fun longChatsGoOutAsAFile() {
        assertTrue(ChatTranscript.fitsAsText("x".repeat(ChatTranscript.MAX_TEXT_CHARS)))
        assertFalse(ChatTranscript.fitsAsText("x".repeat(ChatTranscript.MAX_TEXT_CHARS + 1)))
    }

    @Test
    fun fileNameDropsCharactersFileSystemsRefuse() {
        assertEquals("Priya Raman.txt", ChatTranscript.fileName("Priya Raman"))
        assertEquals("ab.txt", ChatTranscript.fileName("a/b:"))
        assertEquals("chat.txt", ChatTranscript.fileName("  "))
        assertEquals(64, ChatTranscript.fileName("x".repeat(200)).length)
    }

    @Test
    fun anUnknownSenderShownInNationalFormIsNamedOnce() {
        // The chat paints "+15550109" as "555-0109"; that is not a name.
        assertEquals("+15550109", ChatTranscript.senderLabel("555-0109", "+15550109"))
        assertEquals("+41791234567", ChatTranscript.senderLabel("079 123 45 67", "+41791234567"))
        // A different number or a real name still shows both.
        assertEquals("555-0110 (+15550109)", ChatTranscript.senderLabel("555-0110", "+15550109"))
        assertEquals("Bank 24 (+15550109)", ChatTranscript.senderLabel("Bank 24", "+15550109"))
    }

    @Test
    fun theTextCapLeavesRoomInOneBinderTransaction() {
        // Two copies (extra + ClipData), two bytes a char, under a quarter MB.
        assertTrue(ChatTranscript.MAX_TEXT_CHARS * 2 * 2 <= 256 * 1024)
    }
}
