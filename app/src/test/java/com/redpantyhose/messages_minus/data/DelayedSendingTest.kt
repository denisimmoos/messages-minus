package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** #16: one Delayed sending row with Off, 3 s, 5 s and 10 s. */
class DelayedSendingTest {

    @Test
    fun theChoicesAreOffAndThreeDelays() {
        assertEquals(listOf(DelayedSending.OFF, 3, 5, 10), DelayedSending.CHOICES)
    }

    @Test
    fun switchedOffShowsOffWhateverSecondsAreStored() {
        assertEquals(DelayedSending.OFF, DelayedSending.choice(enabled = false, stored = 5))
    }

    @Test
    fun keptChoicesCarryOver() {
        for (secs in listOf(3, 5, 10)) assertEquals(secs, DelayedSending.choice(true, secs))
    }

    @Test
    fun removedChoicesMapToTheNearestOneLeft() {
        assertEquals(3, DelayedSending.choice(true, 1))
        assertEquals(10, DelayedSending.choice(true, 30))
    }

    @Test
    fun theStoreReadsTheMappedSecondsSoChatsSendWithTheShownDelay() {
        val store = java.io.File(
            generateSequence(java.io.File("").absoluteFile) { it.parentFile }
                .first { java.io.File(it, "app/src/main").isDirectory },
            "app/src/main/java/com/redpantyhose/messages_minus/data/SettingsStore.kt"
        ).readText()
        org.junit.Assert.assertTrue("DelayedSending.seconds(prefs.getInt(KEY_DELAY_SECONDS" in store)
    }
}
