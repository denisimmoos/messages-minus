package com.redpantyhose.messages_minus.sms

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** #36: the receive-sound switch is gone, so only the lock screen decides. */
class WakeOnLockTest {

    @Test
    fun wakesWhenLocked() {
        assertTrue(NotificationHelper.shouldWake(keyguardLocked = true))
    }

    @Test
    fun neverWakesOnAnUnlockedScreen() {
        assertFalse(NotificationHelper.shouldWake(keyguardLocked = false))
    }
}
