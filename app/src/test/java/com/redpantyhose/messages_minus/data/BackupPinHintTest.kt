package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The PIN field promises what the backup actually accepts: 6 to 16 digits. */
class BackupPinHintTest {

    private val res: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/res") }
            .firstOrNull { it.isDirectory }
            ?: error("app/src/main/res not found")
    }

    @Test
    fun everyLanguageNamesTheRealMinimum() {
        assertTrue(BackupCrypto.PIN_MIN_DIGITS == 6)
        res.listFiles().orEmpty().filter { it.name.startsWith("values") }.forEach { dir ->
            val file = File(dir, "strings_settings.xml")
            if (!file.isFile) return@forEach
            val hint = Regex("""<string name="settings_pin_enter">([^<]*)</string>""")
                .find(file.readText())?.groupValues?.get(1) ?: return@forEach
            assertTrue("${dir.name}: $hint", hint.contains("6") && hint.contains("16") && !Regex("""(?<!1)4""").containsMatchIn(hint))
        }
    }
}
