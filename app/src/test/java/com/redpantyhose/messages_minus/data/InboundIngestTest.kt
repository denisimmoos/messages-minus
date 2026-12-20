package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InboundIngestTest {

    @Test
    fun aNormalMessageDoesNotReuseATrashedThread() {
        assertFalse(InboundIngest.mayReuseTrashedConversation(InboundKind.NORMAL))
    }

    @Test
    fun aBlockedNumberMayUseTheTrashedThread() {
        assertTrue(InboundIngest.mayReuseTrashedConversation(InboundKind.BLOCKED_NUMBER))
    }

    @Test
    fun aMarkedSenderIsBlockedAndOurOwnMessagesNeverAre() {
        assertEquals(InboundKind.BLOCKED_NUMBER, InboundIngest.classify(addressBlocked = true))
        assertEquals(InboundKind.NORMAL, InboundIngest.classify(addressBlocked = true, isMe = true))
        assertEquals(InboundKind.NORMAL, InboundIngest.classify(addressBlocked = false))
    }
}
