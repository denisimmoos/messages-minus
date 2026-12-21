package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** #15: every chat setting is on one Chats page under three headings; Advanced keeps the rare ones. */
class ChatsPageTest {

    private fun source(name: String): String =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/$name") }
            .firstOrNull { it.isFile }
            ?.readText()
            ?: error("$name not found")

    private val chats by lazy { source("ui/InboxSettingsScreen.kt") }
    private val advanced by lazy { source("ui/AdvancedSettingsScreen.kt") }

    private fun layout(screen: String) = Regex(
        """SettingsSectionHeader\(stringResource\(R\.string\.(\w+)\)\)|(?<![a-z])title = stringResource\(R\.string\.(\w+)\)"""
    ).findAll(screen.substring(screen.indexOf("SearchableSettingsCard(0) {"))).map { m ->
        if (m.groupValues[1].isNotEmpty()) "header:${m.groupValues[1]}" else "row:${m.groupValues[2]}"
    }.toList()

    @Test
    fun theChatsPageIsGroupedUnderThreeHeadings() {
        assertEquals(
            listOf(
                "header:settings_chats_section_inbox",
                "row:settings_pinned_title", "row:settings_swipe_actions_title",
                "row:settings_unread_top_title", "row:settings_blocking_title",
                "header:settings_chats_section_in_chat",
                "row:copy_title",
                "row:message_gestures_title",
                "row:settings_link_behaviour_title", "row:settings_pinch_zoom_title",
                "row:settings_sim_indicator",
                "header:settings_chats_section_sending",
                "row:settings_delayed_title",
                "row:settings_delivery_reports_title",
            ),
            layout(chats).take(14)
        )
    }

    @Test
    fun linkBehaviourMovedFromAdvancedToChats() {
        assertFalse(advanced.contains("R.string.settings_link_behaviour_title"))
        assertTrue(chats.contains("onClick = onOpenLinks"))
        val main = source("MainActivity.kt")
        assertTrue(""""links" -> navRoute = "inbox"""" in main)
        val routes = SettingsSearch.NEW_OPTIONS
            .filter { it.rowRes == R.string.settings_link_behaviour_title && it.route != SettingsSearch.Route.LINKS }
            .map { it.route }
        assertEquals(listOf(SettingsSearch.Route.INBOX), routes)
    }

    @Test
    fun advancedKeepsOnlyTheRareOptions() {
        val rows = layout(advanced).filter { it.startsWith("row:") }
        assertEquals(
            listOf(
                "row:settings_accessibility_title", "row:accessibility_options_title",
                "row:settings_retention_title", "row:mms_check_title",
                "row:transfer_log_title", "row:diagnostics_title",
            ),
            rows.take(6)
        )
    }

    @Test
    fun searchFindsEveryChatsRowOnTheChatsPage() {
        val searched = SettingsSearch.NEW_OPTIONS
            .filter { it.route == SettingsSearch.Route.INBOX }
            .map { it.rowRes }
        for (row in listOf(
            R.string.settings_pinned_title, R.string.settings_unread_top_title,
            R.string.settings_blocking_title, R.string.settings_link_behaviour_title,
            R.string.settings_pinch_zoom_title, R.string.settings_sim_indicator,
            R.string.settings_delayed_title, R.string.settings_delivery_reports_title,
            R.string.copy_title, R.string.message_gestures_title,
        )) assertTrue("row $row is not searchable on the Chats page", row in searched)
    }
}
