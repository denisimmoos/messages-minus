package com.redpantyhose.messages_minus.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A picture refused because mobile data was off is tried again, and never sent twice. */
class DeferredMmsTest {
    @Test
    fun aWaitingMessageIsSentAndOneOnItsWayIsNot() {
        assertEquals(DeferredMms.Step.SEND, DeferredMms.step(DeferredMms.Entry(since = 0, waiting = true), now = 1_000))
        assertEquals(DeferredMms.Step.WAIT, DeferredMms.step(DeferredMms.Entry(since = 0, waiting = false), now = 1_000))
    }

    @Test
    fun afterADayItFails() {
        val entry = DeferredMms.Entry(since = 0, waiting = true)
        assertEquals(DeferredMms.Step.GIVE_UP, DeferredMms.step(entry, now = DeferredMms.GIVE_UP_AFTER_MS))
    }

    @Test
    fun aSecondRefusalKeepsTheDeadline() {
        val first = DeferredMms.deferred(previous = null, now = 100)
        assertEquals(DeferredMms.Entry(100, true), DeferredMms.deferred(first.copy(waiting = false), now = 9_000))
    }

    @Test
    fun anEntrySurvivesStorage() {
        val entry = DeferredMms.Entry(since = 123, waiting = false)
        assertEquals(entry, DeferredMms.Entry.decode(entry.encode()))
        assertNull(DeferredMms.Entry.decode("junk"))
    }
}
