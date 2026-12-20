package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TrashReasonTest {

    @Test
    fun keysAreStable() {
        assertEquals("manual", TrashReason.MANUAL)
    }

    @Test
    fun conversationsDefaultToManual() {
        val convo = Conversation(
            id = 1L, address = "+15551230000", name = "n", snippet = "", timestamp = 0L,
            unreadCount = 0, isMe = false
        )
        assertEquals(TrashReason.MANUAL, convo.deletedReason)
    }
}
