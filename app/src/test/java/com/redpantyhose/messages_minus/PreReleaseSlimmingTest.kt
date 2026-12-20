package com.redpantyhose.messages_minus

import com.redpantyhose.messages_minus.data.CalendarSystem
import com.redpantyhose.messages_minus.data.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * What the pre-release cleanup took out and where the one moved feature went:
 * no starring, one Notifications entry, Mark as read in Select mode, no
 * calendar choice, no search operators and only the app's own backup to import.
 */
class PreReleaseSlimmingTest {

    private val code: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus") }
            .firstOrNull { it.isDirectory }
            ?: error("app sources not found")
    }

    private fun read(rel: String) = File(code, rel).readText()

    @Test
    fun messagesCanNoLongerBeStarred() {
        assertFalse(read("data/Models.kt").contains("val starred"))
        assertFalse(read("data/Repository.kt").contains("fun setStarred("))
        assertFalse(read("ui/ChatScreen.kt").contains("StarBadge"))
    }

    @Test
    fun notificationsHasOneEntryInMainSettings() {
        assertFalse(read("ui/AdvancedSettingsScreen.kt").contains("R.string.settings_notif_title"))
        val settings = read("ui/SettingsScreen.kt")
        assertTrue(settings.contains("onClick = onOpenNotifications"))
        assertTrue(read("MainActivity.kt").contains("onOpenNotifications = { navRoute = \"notif-settings\" }"))
    }

    @Test
    fun markAsReadLivesInSelectModeNotInSettings() {
        assertFalse(read("ui/SettingsScreen.kt").contains("settings_mark_read_title"))
        val bar = read("ui/ConversationSelectionBar.kt")
        assertTrue(bar.contains("onMarkRead: () -> Unit"))
        assertTrue(bar.contains("Icons.Rounded.MarkEmailRead"))
        val list = read("ui/ConversationsScreen.kt")
        assertTrue(list.contains("onMarkRead = { markReadSelection() }"))
        assertTrue(list.contains("vm.markReadMany(ids)"))
    }

    @Test
    fun theCalendarFollowsThePhoneLanguage() {
        assertFalse(File(code, "ui/CalendarPickerDialog.kt").exists())
        assertFalse(read("ui/InboxSettingsScreen.kt").contains("calendar"))
        assertEquals(CalendarSystem.PERSIAN, CalendarSystem.forLanguage(Locale("fa")))
        assertEquals(CalendarSystem.GREGORIAN, CalendarSystem.forLanguage(Locale.GERMAN))
        assertTrue("calendar_system" in SettingsStore.RETIRED_KEYS)
    }

    @Test
    fun searchHasNoHiddenOperators() {
        assertFalse(File(code, "data/SearchFilters.kt").exists())
        val search = read("ui/ConversationSearch.kt")
        assertFalse(search.contains("from:"))
        assertFalse(search.contains("SearchFilterChips"))
    }

    @Test
    fun onlyTheAppsOwnBackupCanBeImported() {
        assertFalse(File(code, "data/QuikBackup.kt").exists())
        assertFalse(File(code, "data/SmsIeReader.kt").exists())
        assertFalse(File(code, "data/SmsIeBackup.kt").exists())
        val settings = read("ui/SettingsScreen.kt")
        assertFalse(settings.contains("ImportSource"))
        assertFalse(read("MainActivity.kt").contains("fun importSmsIe("))
    }
}
