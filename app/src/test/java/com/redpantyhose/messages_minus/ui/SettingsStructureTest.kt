package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.R
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Settings is About, six headed groups, then Advanced, and search lists it in that order. */
class SettingsStructureTest {

    private val settings = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/ui/SettingsScreen.kt") }
        .firstOrNull { it.isFile }
        ?.readText()
        ?: error("SettingsScreen.kt not found")

    private val screen = settings.substring(
        settings.indexOf("SearchableSettingsCard(0) {"),
        settings.indexOf("if (themeDialog)")
    )

    private val expected = listOf(
        "row:settings_about_title",
        "header:settings_section_chats",
        "row:settings_inbox_title", "row:settings_scheduled_title",
        "row:settings_pin_sim_card", "row:settings_mark_read_title",
        "header:settings_notif_title",
        "row:settings_notif_title", "row:settings_bubbles_title",
        "header:settings_section_look",
        "row:settings_theme_title",
        "header:settings_section_privacy",
        "row:settings_applock_title", "row:settings_privacy_title",
        "header:settings_section_trash_spam",
        "row:settings_trash_title", "row:conversations_spam_blocked",
        "header:settings_section_backup",
        "row:settings_backup_title", "row:settings_import_title",
        "row:settings_advanced_title",
    )

    @Test
    fun theScreenIsGroupedUnderHeadings() {
        val found = Regex(
            """SettingsSectionHeader\(stringResource\(R\.string\.(\w+)\)\)|(?<![a-z])title = stringResource\(R\.string\.(\w+)\)"""
        ).findAll(screen).map { m ->
            if (m.groupValues[1].isNotEmpty()) "header:${m.groupValues[1]}" else "row:${m.groupValues[2]}"
        }.toList()
        assertEquals(expected, found)
    }

    @Test
    fun everyGroupOpensAndClosesItsCorners() {
        val positions = Regex(
            """SettingsSectionHeader\(|position = RowPosition\.(\w+)"""
        ).findAll(screen).map { it.groupValues[1].ifEmpty { "|" } }.joinToString(" ")
        assertEquals(
            "SINGLE | FIRST MIDDLE MIDDLE LAST | FIRST LAST | SINGLE | FIRST LAST | FIRST LAST | FIRST LAST SINGLE",
            positions
        )
    }

    @Test
    fun searchListsTheRowsInScreenOrder() {
        val names = R.string::class.java.fields.associate { it.getInt(null) to it.name }
        val searched = SettingsSearch.NEW_OPTIONS
            .filter { it.route == SettingsSearch.Route.SETTINGS }
            .map { "row:" + names.getValue(it.rowRes) }
        assertEquals(expected.filter { it.startsWith("row:") }, searched)
    }
}
