package com.redpantyhose.messages_minus.ci

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Deprecated Compose APIs the app was moved off must not come back. */
class DeprecatedComposeApiTest {

    private val retired = mapOf(
        "BasicTextField with value/onValueChange" to Regex("""BasicTextField\(\s*value\s*="""),
        "PasswordVisualTransformation" to Regex("""\bPasswordVisualTransformation\b"""),
        "rememberModalBottomSheetState" to Regex("""\brememberModalBottomSheetState\b"""),
        "confirmValueChange" to Regex("""\bconfirmValueChange\b"""),
        "Chat icon that ignores right-to-left" to Regex("""\bIcons\.Rounded\.Chat\b"""),
    )

    private val sources = listOf("src/main/java", "src/debug/java").map(::File)
        .flatMap { root -> root.walkTopDown().filter { it.extension == "kt" }.toList() }

    @Test
    fun noRetiredApiIsUsed() {
        assertTrue("no sources found", sources.size > 100)
        val found = sources.flatMap { file ->
            val text = file.readText()
            retired.filterValues { it.containsMatchIn(text) }.keys.map { "${file.name}: $it" }
        }
        assertEquals(emptyList<String>(), found)
    }

    @Test
    fun pinsAreNeverShownWhileTyping() {
        val settings = sources.single { it.name == "SettingsScreen.kt" }.readText()
        val fields = Regex("""OutlinedSecureTextField\(\s*state""").findAll(settings).count()
        val hidden = Regex("""textObfuscationMode = TextObfuscationMode\.Hidden""").findAll(settings).count()
        assertEquals(2, fields)
        assertEquals("the system default shows the last digit for a moment", fields, hidden)
    }
}
