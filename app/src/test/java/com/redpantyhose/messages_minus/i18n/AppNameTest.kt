package com.redpantyhose.messages_minus.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The name users see is "M⁻" with a raised minus (U+207B) in every
 * locale; "messages-minus" is only the technical name.
 */
class AppNameTest {

    private val root: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .firstOrNull { File(it, "app/src").isDirectory }
            ?: error("repo root not found")
    }

    @Test
    fun everyLocaleShowsTheRaisedMinus() {
        val dirs = File(root, "app/src/main/res").listFiles { f -> f.name.startsWith("values") }!!
            .filter { File(it, "strings_main.xml").exists() }
        assertEquals(14, dirs.size)
        for (dir in dirs) {
            val main = File(dir, "strings_main.xml").readText()
            assertTrue("${dir.name} app_name", main.contains("<string name=\"app_name\">M\u207B</string>"))
            dir.listFiles()!!.forEach {
                assertFalse("${dir.name}/${it.name} still says Messages Minus", it.readText().contains("Messages Minus"))
                assertFalse("${dir.name}/${it.name} still says Messages\u207B", it.readText().contains("Messages\u207B"))
            }
        }
    }

    @Test
    fun theReadmeSaysItIsAForkAndCreditsTheOriginal() {
        val readme = File(root, "README.md").readText()
        assertTrue(readme.startsWith("<!--suppress CheckImageSize -->\n<p align=\"center\"><img src=\"docs/icon.png\" width=\"128\" alt=\"M\u207B app icon\" /></p>\n<p align=\"center\"><em>\"SMS, MMS, and it cleans up after itself.\"</em></p>\n\n# M\u207B\n\n"))
        assertTrue("the README icon exists", File(root, "docs/icon.png").isFile)
        assertTrue(readme.contains("It is a fork of [Messages](https://github.com/an1ndra/Messages)"))
        assertFalse(readme.contains("Messages Minus"))
        assertFalse("the old name Messages\u207B is gone", readme.contains("Messages\u207B"))
    }
}
