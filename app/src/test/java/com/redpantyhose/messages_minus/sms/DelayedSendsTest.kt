package com.redpantyhose.messages_minus.sms

import org.junit.Assert.assertEquals
import org.junit.Test

class DelayedSendsTest {
    @Test
    fun textTypedDuringTheCountdownIsKept() {
        assertEquals("and more", DelayedSends.remainingDraft("Hello and more", "Hello"))
        assertEquals("", DelayedSends.remainingDraft("Hello", "Hello"))
        assertEquals("something else", DelayedSends.remainingDraft("something else", "Hello"))
    }
}
