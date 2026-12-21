package com.redpantyhose.messages_minus.i18n

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** German addresses the reader as "Sie" everywhere, also in texts added since. */
class GermanSieTest {

    @Test
    fun germanTextsAddressTheReaderAsSie() {
        val du = Regex("""(?i)(?<![\p{L}])(du|dein\p{L}*|dich|dir|gib|tippe|wische|halte|schau|setze|wähle|erlaube|hebe)(?![\p{L}])""")
        val hits = File(LocaleCatalog.repoRoot(), "app/src/main/res/values-de").listFiles()!!
            .filter { it.name.endsWith(".xml") }
            .flatMap { f -> f.readLines().filter { du.containsMatchIn(it) }.map { "${f.name}: ${it.trim().take(80)}" } }
        assertTrue("German uses Sie throughout:\n" + hits.joinToString("\n"), hits.isEmpty())
    }
}
