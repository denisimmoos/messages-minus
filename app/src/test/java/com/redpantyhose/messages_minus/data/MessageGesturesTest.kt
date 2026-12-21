package com.redpantyhose.messages_minus.data

import com.redpantyhose.messages_minus.data.MessageGestures.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageGesturesTest {

    private fun outcome(
        action: MessageGestureAction,
        selecting: Boolean = false,
        locked: Boolean = false,
        hidden: Boolean = false,
        hasText: Boolean = true,
        hasMedia: Boolean = false
    ) = MessageGestures.outcome(action, selecting, locked, hidden, hasText, hasMedia)

    @Test
    fun defaultsMatchTheInboxSwipeAndShareOnDoubleTap() {
        assertEquals(MessageGestureAction.ARCHIVE, MessageGestures.DEFAULT_SWIPE_LEFT)
        assertEquals(MessageGestureAction.TRASH, MessageGestures.DEFAULT_SWIPE_RIGHT)
        assertEquals(MessageGestureAction.SHARE, MessageGestures.DEFAULT_DOUBLE_TAP)
    }

    @Test
    fun storageValuesRoundTripAndUnknownFallsBack() {
        MessageGestureAction.entries.forEach {
            assertEquals(it, MessageGestureAction.fromStorage(it.storageValue, MessageGestureAction.OFF))
        }
        assertEquals(
            MessageGestureAction.SHARE,
            MessageGestureAction.fromStorage(99, MessageGestureAction.SHARE)
        )
        assertEquals(
            MessageGestureAction.entries.size,
            MessageGestureAction.entries.map { it.storageValue }.toSet().size
        )
    }

    @Test
    fun noneAndSelectingDoNothing() {
        assertEquals(Outcome.IGNORE, outcome(MessageGestureAction.OFF))
        MessageGestureAction.entries.forEach {
            assertEquals(Outcome.IGNORE, outcome(it, selecting = true))
        }
        assertFalse(MessageGestures.swipeEnabled(MessageGestureAction.OFF, selecting = false))
        assertFalse(MessageGestures.swipeEnabled(MessageGestureAction.TRASH, selecting = true))
        assertTrue(MessageGestures.swipeEnabled(MessageGestureAction.TRASH, selecting = false))
    }

    @Test
    fun lockedMessagesAreNeverTrashedOrArchived() {
        assertEquals(Outcome.LOCKED, outcome(MessageGestureAction.TRASH, locked = true))
        assertEquals(Outcome.LOCKED, outcome(MessageGestureAction.ARCHIVE, locked = true))
        // Even once unlocked for viewing: the lock protects it from removal.
        assertEquals(Outcome.LOCKED, outcome(MessageGestureAction.TRASH, locked = true, hidden = false))
        assertEquals(Outcome.RUN, outcome(MessageGestureAction.TRASH))
        assertEquals(Outcome.RUN, outcome(MessageGestureAction.ARCHIVE))
    }

    @Test
    fun hiddenTextIsNotCopiedSharedOrForwarded() {
        listOf(MessageGestureAction.COPY, MessageGestureAction.SHARE, MessageGestureAction.FORWARD).forEach {
            assertEquals(it.name, Outcome.LOCKED, outcome(it, locked = true, hidden = true))
        }
        assertEquals(Outcome.RUN, outcome(MessageGestureAction.COPY, locked = true, hidden = false))
        assertEquals(Outcome.RUN, outcome(MessageGestureAction.LOCK_UNLOCK, locked = true, hidden = true))
        assertEquals(Outcome.RUN, outcome(MessageGestureAction.DETAILS, locked = true, hidden = true))
    }

    @Test
    fun emptyMessagesSaySoInsteadOfDoingNothing() {
        assertEquals(Outcome.EMPTY, outcome(MessageGestureAction.COPY, hasText = false, hasMedia = true))
        assertEquals(Outcome.EMPTY, outcome(MessageGestureAction.SHARE, hasText = false, hasMedia = true))
        assertEquals(Outcome.RUN, outcome(MessageGestureAction.FORWARD, hasText = false, hasMedia = true))
        assertEquals(Outcome.EMPTY, outcome(MessageGestureAction.FORWARD, hasText = false, hasMedia = false))
    }
}
