package com.redpantyhose.messages_minus.data

/** #16: delayed sending is one choice, Off or a few seconds with Undo. */
object DelayedSending {
    const val OFF = 0
    val CHOICES = listOf(OFF, 3, 5, 10)

    /** Older installs could store 1 s or 30 s: they map to the nearest choice that is left. */
    fun seconds(stored: Int): Int = when {
        stored <= 3 -> 3
        stored <= 5 -> 5
        else -> 10
    }

    fun choice(enabled: Boolean, stored: Int): Int = if (enabled) seconds(stored) else OFF
}
