package com.redpantyhose.messages_minus.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Texts the pre-release review found wrong in some or all languages: a
 * sentence glued from a prefix and a suffix with broken quotes, a suffix
 * whose leading space Android trims, a garbled character, swapped counters,
 * and the old app name.
 */
class TextAccuracyTest {

    private val res = LocaleCatalog.resDir()
    private val dirs = listOf(File(res, "values")) + LocaleCatalog.localeDirs(res)

    private fun strings(dir: File, key: String): String? =
        dir.listFiles { f -> f.name.startsWith("strings") && f.extension == "xml" }!!
            .firstNotNullOfOrNull { f ->
                Regex("""<string name="$key">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).find(f.readText())?.groupValues?.get(1)
            }

    @Test
    fun theTurnOffHintsAreGone() {
        // #36: the last "turn off X first" hint went with the link switches.
        for (dir in dirs) {
            assertEquals(dir.name, null, strings(dir, "settings_turn_off_first"))
            assertEquals(dir.name, null, strings(dir, "settings_advanced_turn_off"))
            assertEquals(dir.name, null, strings(dir, "settings_advanced_turn_off_suffix"))
        }
    }

    @Test
    fun theSimSuffixKeepsItsLeadingSpace() {
        for (dir in dirs) {
            val v = strings(dir, "sim_slot_suffix")!!
            assertTrue("${dir.name}: $v", v.startsWith("\" ") && v.endsWith("\""))
        }
    }

    @Test
    fun noTextHoldsAReplacementCharacter() {
        for (dir in dirs) dir.listFiles()!!.filter { it.extension == "xml" }.forEach {
            assertFalse(it.path, it.readText().contains('\uFFFD'))
        }
    }

    @Test
    fun theGroupNameCounterReadsCurrentOverMaximum() {
        for (dir in dirs) assertEquals(dir.name, "%1\$d/%2\$d", strings(dir, "group_name_counter"))
    }

    @Test
    fun textsThatNameTheAppUseItsName() {
        for (dir in dirs) for (key in listOf("conversations_sms_permission", "lock_unlock_title", "db_newer_body", "about_share_title", "setup_title")) {
            val v = strings(dir, key)!!
            assertTrue("${dir.name} $key", v.contains("M⁻"))
            assertFalse("${dir.name} $key", Regex("Messages(?!⁻)").containsMatchIn(v))
        }
    }

    @Test
    fun theLoadingCountIsANumber() {
        for (dir in dirs) assertTrue(dir.name, strings(dir, "settings_loading_progress")!!.contains("%1\$d"))
    }

    @Test
    fun theTrashHintNoLongerPromisesThirtyDays() {
        assertFalse(strings(File(res, "values"), "trash_empty_message")!!.contains("30"))
    }
}
