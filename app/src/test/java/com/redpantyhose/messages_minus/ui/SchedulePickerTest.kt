package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** One standard picker for new and moved schedules, and no suggested replies. */
class SchedulePickerTest {

    private val app: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app") }
            .firstOrNull { File(it, "src").isDirectory }
            ?: error("app/src not found")
    }

    private fun ui(name: String) =
        File(app, "src/main/java/com/redpantyhose/messages_minus/ui/$name").readText()

    @Test
    fun bothPlacesUseTheSamePicker() {
        for (screen in listOf("ChatScreen.kt", "ScheduledMessagesScreen.kt")) {
            val code = ui(screen)
            assertEquals(screen, 1, Regex("""\bSchedulePicker\(""").findAll(code).count())
            assertFalse("$screen draws its own picker", code.contains("TimePicker("))
        }
    }

    @Test
    fun thePickerIsAndroidsOwnAndRefusesPastDays() {
        val picker = ui("SchedulePicker.kt")
        assertTrue(picker.contains("DatePickerDialog("))
        assertTrue(picker.contains("TimePickerDialog("))
        assertTrue(picker.contains("isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= firstDay"))
    }

    @Test
    fun aPassedTimeCannotBeConfirmed() {
        val picker = ui("SchedulePicker.kt")
        assertTrue(picker.contains("onClick = { chosen?.let(onSchedule) }, enabled = chosen != null"))
        assertTrue(picker.contains("R.string.chat_schedule_past"))
    }

    @Test
    fun suggestedRepliesAreGone() {
        assertEquals(
            listOf("suggested_replies_enabled"),
            SettingsStore.staleKeys(setOf("suggested_replies_enabled", "theme_mode"))
        )
        val res = File(app, "src/main/res").walk().filter { it.name.startsWith("strings_") }
        assertTrue(res.none { it.readText().contains(Regex("name=\"(suggestion_|settings_suggested_)")) })
    }
}
