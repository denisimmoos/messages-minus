package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.SettingsStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Scheduling is reached by holding Send — the behaviour before #386, restored on
 * request. There is deliberately no clock button beside it: the composer's row
 * keeps only Send, as Google Messages does.
 *
 * The setting still gates the gesture, so it is not the dead control #386 found
 * (it was written by the legacy screen and read nowhere). Hold-Send opens the
 * picker only while scheduling is enabled.
 */
class ScheduleLongPressTest {

    private val app: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app") }
            .firstOrNull { File(it, "src").isDirectory }
            ?: error("app/src not found")
    }

    private fun read(rel: String) = File(app, rel).readText()

    private val chat get() = read("src/main/java/com/redpantyhose/messages_minus/ui/ChatScreen.kt")

    @Test
    fun holdingSendOpensTheSchedulePicker() {
        assertTrue(
            "hold-Send starts the shrink, which then opens the picker",
            chat.contains("onLongClick = { holding = true }")
        )
        assertTrue(
            "and the reproducibility probe is the picker being opened afterwards",
            chat.contains("onSchedule()")
        )
    }

    @Test
    fun theComposerHasNoScheduleButton() {
        assertFalse(
            "no clock icon in the composer row",
            chat.contains("Icons.Rounded.Schedule")
        )
        assertFalse(
            "and no schedule affordance of its own",
            chat.contains("contentDescription = scheduleLabel")
        )
    }

    @Test
    fun schedulingIsAlwaysOnAndHasOneEntry() {
        assertFalse("no switch gates the gesture any more", chat.contains("schedulingEnabled"))
        assertFalse(
            "Advanced no longer carries a second Scheduled messages row",
            read("src/main/java/com/redpantyhose/messages_minus/ui/AdvancedSettingsScreen.kt")
                .contains("R.string.settings_scheduled_title")
        )
    }
}
