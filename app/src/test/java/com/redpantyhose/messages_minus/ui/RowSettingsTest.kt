package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import com.redpantyhose.messages_minus.data.SwipeAction

class RowSettingsTest {
    private val settings = RowSettings(
        showPins = true, swipeEnabled = true, swipeLeftAction = SwipeAction.BLOCK, swipeRightAction = SwipeAction.PIN
    )

    @Test
    fun aGroupCannotBeSwipedToSpam() {
        assertEquals(SwipeAction.OFF, settings.forChat(isGroup = true).swipeLeftAction)
        assertEquals(SwipeAction.PIN, settings.forChat(isGroup = true).swipeRightAction)
        assertEquals(settings, settings.forChat(isGroup = false))
    }
}
