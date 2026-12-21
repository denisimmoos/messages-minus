package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ScheduledRowVisibilityTest {

    private val settings = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/ui/SettingsScreen.kt") }
        .firstOrNull { it.isFile }
        ?.readText()
        ?: error("SettingsScreen.kt not found")

    @Test
    fun theScheduledRowIsAlwaysShown() {
        val row = settings.indexOf("title = stringResource(R.string.settings_scheduled_title)")
        assertTrue("Settings has no scheduled row", row >= 0)
        val before = settings.substring(maxOf(0, row - 300), row)
        assertFalse("the scheduled row must not hide when nothing is scheduled", before.contains("isNotEmpty()"))
    }

    @Test
    fun anEmptyListSaysSoInTheSubtitle() {
        assertTrue(
            "the subtitle must say there is nothing scheduled",
            Regex("""scheduledAll\.isEmpty\(\)\) stringResource\(R\.string\.settings_scheduled_none\)""")
                .containsMatchIn(settings)
        )
        assertTrue(settings.contains("subtitle = scheduledSubtitle"))
    }

    @Test
    fun theCountComesFromTheLiveScheduledMessagesFlow() {
        assertTrue(settings.contains("remember(vm) { vm.scheduledMessages() }.collectAsState"))
    }
}
