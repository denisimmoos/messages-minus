package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.data.SettingsStore
import com.redpantyhose.messages_minus.data.SimSwitcher
import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * #36: the small switches are gone and each behaviour is fixed at what used to
 * be its default. Sounds play, Reply and Mark read always show, links are
 * highlighted and warn, pinning and MMS are always on, the inbox is newest
 * first, the SIM label shows only with two or more SIMs, and the theme is
 * System, Light or Dark.
 */
class Issue36SmallSettingsTest {

    private val root = LocaleCatalog.repoRoot()
    private val main = File(root, "app/src/main/java/com/redpantyhose/messages_minus")
    private val res = File(root, "app/src/main/res")

    private val retired = listOf(
        "send_sound_enabled", "receive_sound_enabled",
        "notif_action_reply", "notif_action_mark_read",
        "highlight_links", "hide_links", "link_open_warning_enabled",
        "pinned_enabled", "unread_at_top_enabled", "mms_enabled", "show_sim_indicator",
    )

    private fun allCode(dir: File): String =
        dir.walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }

    // 1. Retired keys

    @Test
    fun everyRemovedKeyIsRetired() {
        retired.forEach { assertTrue("$it is not in RETIRED_KEYS", it in SettingsStore.RETIRED_KEYS) }
    }

    @Test
    fun retiredKeysAreDroppedOnUpgradeAndTheRestIsKept() {
        // Restoring an old backup or upgrading an install that stored any of
        // these switches drops them; nothing else is touched.
        val stored = retired.toSet() + setOf("theme_mode", "suggested_replies_enabled", "delivery_reports_enabled")
        assertEquals(retired.sorted(), SettingsStore.staleKeys(stored).sorted())
    }

    // 2. Theme

    @Test
    fun onlySystemLightAndDarkRemain() {
        assertEquals(SettingsStore.THEME_SYSTEM, SettingsStore.themeFromStorage("system"))
        assertEquals(SettingsStore.THEME_LIGHT, SettingsStore.themeFromStorage("light"))
        assertEquals(SettingsStore.THEME_DARK, SettingsStore.themeFromStorage("dark"))
    }

    @Test
    fun oldThemesMapToTheirNearestSurvivor() {
        assertEquals(SettingsStore.THEME_DARK, SettingsStore.themeFromStorage("amoled"))
        assertEquals(SettingsStore.THEME_SYSTEM, SettingsStore.themeFromStorage("dynamic"))
        assertEquals(SettingsStore.THEME_SYSTEM, SettingsStore.themeFromStorage("dynamic_amoled"))
        assertEquals(SettingsStore.THEME_SYSTEM, SettingsStore.themeFromStorage(null))
        assertEquals(SettingsStore.THEME_SYSTEM, SettingsStore.themeFromStorage("nonsense"))
    }

    @Test
    fun thePickerOffersThreeThemes() {
        val settings = File(main, "ui/SettingsScreen.kt").readText()
        assertTrue(settings.contains("SettingsStore.THEME_SYSTEM to stringResource(R.string.settings_theme_system)"))
        assertTrue(settings.contains("SettingsStore.THEME_LIGHT to stringResource(R.string.settings_theme_light)"))
        assertTrue(settings.contains("SettingsStore.THEME_DARK to stringResource(R.string.settings_theme_dark)"))
        val theme = File(main, "ui/theme/Theme.kt").readText()
        assertFalse(theme.contains("AmoledColors"))
        assertFalse(theme.contains("dynamicDarkColorScheme"))
    }

    // 3. SIM label

    @Test
    fun theSimLabelShowsOnlyWithTwoOrMoreSims() {
        assertFalse(SimSwitcher.showsSimLabel(0))
        assertFalse(SimSwitcher.showsSimLabel(1))
        assertTrue(SimSwitcher.showsSimLabel(2))
        assertTrue(SimSwitcher.showsSimLabel(3))
    }

    @Test
    fun theChatFeedsTheLabelFromTheActiveSimList() {
        val chat = File(main, "ui/ChatScreen.kt").readText()
        assertTrue(chat.contains("SimSwitcher.showsSimLabel(sims.size)"))
        assertEquals(2, Regex("showSimIndicator = showSimLabel").findAll(chat).count())
    }

    // 4. Nothing of the removed settings is left

    @Test
    fun noRemovedSettingIsLeftInTheCode() {
        val code = allCode(main) + allCode(File(root, "app/src/debug/java"))
        listOf(
            "sendSoundEnabled", "receiveSoundEnabled", "notifActionReply", "notifActionMarkRead",
            "highlightLinks", "hideLinks", "linkOpenWarningEnabled", "pinnedEnabled",
            "unreadAtTopEnabled", "DEFAULTS_UNREAD_AT_TOP", "mmsEnabled = ", "setMmsEnabled",
            "showSimIndicator = vm.settings", "THEME_AMOLED", "THEME_DYNAMIC", "amoledBlackened",
            "dynamicSchemeOrNull", "LinkSettingsScreen", "hideUrls", "R.raw.silent",
            "KEY_SEND_SOUND", "KEY_RECEIVE_SOUND", "KEY_NOTIF_ACTION", "KEY_HIGHLIGHT_LINKS",
            "KEY_HIDE_LINKS", "KEY_LINK_WARNING", "KEY_PINNED_ENABLED", "KEY_UNREAD_AT_TOP",
            "KEY_MMS_ENABLED", "KEY_SHOW_SIM_INDICATOR",
        ).forEach { assertFalse("$it is still in the app", code.contains(it)) }
        assertFalse(File(main, "LinkText.kt").exists())
        assertFalse(File(res, "raw/silent.wav").exists())
    }

    @Test
    fun noRemovedRowIsLeftOnAnySettingsPage() {
        val pages = listOf("InboxSettingsScreen.kt", "AdvancedSubScreens.kt", "AdvancedSettingsScreen.kt", "SettingsScreen.kt")
            .joinToString("\n") { File(main, "ui/$it").readText() }
        listOf(
            "settings_send_sound_title", "settings_receive_sound_title",
            "settings_notif_action_reply_title", "settings_notif_action_mark_read_title",
            "settings_link_behaviour_title", "settings_pinned_title", "settings_unread_top_title",
            "settings_sim_indicator", "settings_mms_enabled", "settings_theme_amoled", "settings_theme_dynamic",
        ).forEach { assertFalse("$it is still on a settings page", pages.contains("R.string.$it")) }
    }

    @Test
    fun theirStringsAreGoneFromEveryLocale() {
        val gone = listOf(
            "settings_send_sound_title", "settings_receive_sound_title",
            "settings_notif_action_reply_title", "settings_notif_action_mark_read_subtitle",
            "settings_link_behaviour_footer", "settings_advanced_hide_links",
            "settings_pinned_title", "settings_unread_top_title", "settings_sim_indicator_desc",
            "settings_mms_enabled_summary", "chat_mms_disabled",
            "settings_theme_amoled", "settings_theme_dynamic", "settings_theme_dynamic_amoled",
        )
        val dirs = res.listFiles { f: File -> f.isDirectory && f.name.matches(Regex("values(-[a-z]{2}(-r[A-Z]{2})?)?")) }!!
        assertEquals(14, dirs.size)
        dirs.forEach { dir ->
            val xml = dir.listFiles()!!.filter { it.extension == "xml" }.joinToString("\n") { it.readText() }
            gone.forEach { assertFalse("${dir.name} still has $it", xml.contains("name=\"$it\"")) }
        }
    }

    // 5. The fixed behaviours

    @Test
    fun theFixedBehavioursAreWired() {
        val sms = File(main, "sms/SmsSupport.kt").readText()
        assertTrue("the send sound must always play", sms.contains("fun playSentSound("))
        val chat = File(main, "ui/ChatScreen.kt").readText()
        assertTrue("opening a link must always warn", chat.contains("LinkWarningDialog("))
        assertFalse("the attach button has no switch", chat.contains("attachEnabled"))
        val inbox = File(main, "ui/ConversationsScreen.kt").readText()
        assertTrue("pinning is always offered in the inbox", inbox.contains("showPins = true"))
        val activity = File(main, "MainActivity.kt").readText()
        assertFalse("media sends have no MMS switch", activity.contains("R.string.chat_mms_disabled"))
    }

    @Test
    fun theReadmeDescribesTheFixedBehaviours() {
        val readme = File(root, "README.md").readText()
        assertFalse(readme.contains("Switch Reply and Mark as read on or off"))
        assertTrue(readme.contains("Reply and Mark as read always show when there is room."))
        assertTrue(readme.contains("With two SIMs in the phone, each message shows which SIM it went through."))
        assertFalse(File(root, "AGENTS.md").readText().contains("Amoled"))
    }
}
