package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.data.BackupFormat
import com.redpantyhose.messages_minus.data.SettingsStore
import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * #35 removed four things for good: the LEGACY backup, the Accessibility screen, three dead switches and settings search. These tests keep them from coming back.
 */
class Issue35RemovalsTest {

    private val root = LocaleCatalog.repoRoot()
    private val main = File(root, "app/src/main/java/com/redpantyhose/messages_minus")
    private fun src(path: String) = File(main, path).readText()
    private fun allMain() = main.walkTopDown().filter { it.extension == "kt" }.map { it.readText() }.joinToString("\n")

    // 1. The LEGACY (Keystore-bound) backup format.

    @Test
    fun aBackupIsPinRawOrUnknown() {
        assertEquals(listOf("PIN", "RAW", "UNKNOWN"), BackupFormat.entries.map { it.name })
    }

    @Test
    fun noKeystoreBackupKeyIsLeft() {
        val crypto = src("data/BackupCrypto.kt")
        assertFalse(crypto.contains("messages_backup_key"))
        assertFalse(crypto.contains("AndroidKeyStore"))
        assertFalse(Regex("""fun decrypt\(""").containsMatchIn(crypto))
    }

    @Test
    fun anUnknownFileIsRefusedWithoutDecrypting() {
        val repo = src("data/Repository.kt")
        assertTrue(repo.contains("BackupFormat.UNKNOWN -> decrypted = false"))
        assertTrue(repo.contains("else -> BackupFormat.UNKNOWN"))
        assertFalse(allMain().contains("BackupFormat.LEGACY"))
    }

    // 2. The Accessibility screen. Text follows Android's font size alone.

    private val a11yKeys = listOf(
        "a11y_enabled", "a11y_font_scale", "a11y_bold", "a11y_high_contrast",
        "a11y_reduce_motion", "a11y_large_touch"
    )

    @Test
    fun storedAccessibilityKeysAreDroppedOnUpgrade() {
        val stored = a11yKeys.toSet() + "theme_mode"
        assertEquals(a11yKeys.sorted(), SettingsStore.staleKeys(stored).sorted())
    }

    @Test
    fun theAccessibilityScreenAndItsOptionsAreGone() {
        assertFalse(File(main, "ui/AccessibilityScreen.kt").exists())
        assertFalse(File(main, "ui/theme/A11yOptions.kt").exists())
        val code = allMain()
        for (gone in listOf(
            "A11yOptions", "AccessibilityScreen", "LocalLargeTouchTargets", "HighContrastColors",
            "steppedBoldWeight", "a11yEnabled", "a11yFontScalePercent", "\"accessibility\""
        )) assertFalse("$gone is still in app/src/main", code.contains(gone))
        for (key in a11yKeys) assertFalse(src("data/SettingsStore.kt").contains("prefs.getBoolean(\"$key\"") )
    }

    @Test
    fun systemAccessibilityStillApplies() {
        val theme = src("ui/theme/Theme.kt")
        // Android's "Remove animations" still slows the app's own motion down.
        assertTrue(theme.contains("systemReduceMotion(LocalContext.current)"))
        assertTrue(theme.contains("LocalReduceMotion provides reduceMotion"))
        // No app-side density: the system font scale is the only text scale.
        assertFalse(theme.contains("LocalDensity provides"))
        // Screen-reader labels stay.
        assertTrue(allMain().contains("A11y.describe("))
    }

    @Test
    fun accessibilityStringsAreGoneFromEveryLocale() {
        val res = File(root, "app/src/main/res")
        val dirs = res.listFiles { f: File -> f.isDirectory && f.name.startsWith("values") }.orEmpty()
        for (dir in dirs) for (file in dir.listFiles().orEmpty()) {
            val xml = file.readText()
            for (name in listOf("settings_accessibility_title", "accessibility_options_title", "a11y_font_size_title")) {
                assertFalse("${dir.name}/${file.name} still has $name", xml.contains("name=\"$name\""))
            }
        }
    }

    // 3. Master switches nothing in the app could turn off.

    private val deadFlagKeys = listOf("notifications_enabled", "message_sounds_enabled", "blocking_enabled")

    @Test
    fun deadFlagKeysAreDroppedOnUpgrade() {
        val stored = deadFlagKeys.toSet() + setOf("delivery_reports_enabled", "theme_mode")
        assertEquals(deadFlagKeys.sorted(), SettingsStore.staleKeys(stored).sorted())
    }

    @Test
    fun noCodeTestsTheDeadFlags() {
        val code = allMain()
        for (gone in listOf("soundsEnabled", "notificationsEnabled", "blockingEnabled", "KEY_SOUNDS", "KEY_NOTIFICATIONS", "KEY_BLOCKING_ENABLED")) {
            assertFalse("$gone is still in app/src/main", Regex("""\b$gone\b""").containsMatchIn(code))
        }
        // Blocking is always offered. (#36 later removed the per-direction
        // sound switches too.)
        assertTrue(src("ui/ConversationsScreen.kt").contains("stringResource(R.string.spam_mark)"))
    }

    // 4. Settings search. It stored nothing, so no key needs retiring.

    @Test
    fun settingsSearchIsGone() {
        assertFalse(File(main, "ui/SettingsSearch.kt").exists())
        assertFalse(File(main, "ui/SettingsSearchJump.kt").exists())
        val code = allMain()
        for (gone in listOf(
            "SettingsSearch", "SearchableSettingsCard", "ProvideSettingsSearchJump",
            "LocalSettingsJump", "LocalSearchedSetting", "LocalSearchCardOffsets",
            "SettingsJump", "settingsJumpTarget", "onSearchNavigate"
        )) assertFalse("$gone is still in app/src/main", code.contains(gone))
        assertTrue(src("ui/AdvancedSettingsScreen.kt").contains("SettingsTopBar(stringResource(R.string.settings_advanced_title), onBack)"))
    }

    @Test
    fun settingsSearchStringsAreGoneFromEveryLocale() {
        val res = File(root, "app/src/main/res")
        val dirs = res.listFiles { f: File -> f.isDirectory && f.name.startsWith("values") }.orEmpty()
        for (dir in dirs) for (file in dir.listFiles().orEmpty()) {
            val xml = file.readText()
            for (name in listOf("settings_search_hint", "settings_search_none")) {
                assertFalse("${dir.name}/${file.name} still has $name", xml.contains("name=\"$name\""))
            }
        }
    }

    @Test
    fun theAdvancedSubtitleNoLongerNamesAccessibility() {
        File(root, "app/src/main/res").listFiles().orEmpty().filter { it.name.startsWith("values") }.forEach { dir ->
            val f = File(dir, "strings_settings.xml")
            if (!f.isFile) return@forEach
            val line = f.readLines().firstOrNull { it.contains("name=\"settings_advanced_subtitle\"") } ?: return@forEach
            listOf("Accessibility", "Bedienungshilfen", "Accesibilidad", "Accessibilité", "Acessibilidade", "Ułatwienia", "Спец.", "无障碍", "無障礙", "ユーザー補助", "접근성", "सुलभता", "تسهيلات", "دسترس").forEach {
                assertFalse("${dir.name}: $line", line.contains(it))
            }
        }
    }
}
