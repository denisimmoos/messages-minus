package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every icon copied into app/src/main/java/androidx/compose/material/icons is
 * used somewhere in the app (main or debug sources). An icon nobody uses is
 * dead weight in the APK: delete its file.
 */
class VendoredIconsUsedTest {

    private val appSrc: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src") }
            .firstOrNull { File(it, "main/java/androidx/compose/material/icons").isDirectory }
            ?: error("app sources not found")
    }

    @Test
    fun everyVendoredIconIsUsed() {
        val iconRoot = File(appSrc, "main/java/androidx/compose/material/icons")
        val icons = iconRoot.walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue("no vendored icons found", icons.isNotEmpty())
        val code = appSrc.walkTopDown()
            .filter { it.extension == "kt" && !it.startsWith(iconRoot) }
            .joinToString("\n") { it.readText() }
        val unused = icons.filter { icon ->
            val name = icon.nameWithoutExtension
            !Regex("""\.$name\b""").containsMatchIn(code)
        }.map { it.relativeTo(iconRoot).path }
        assertTrue("Unused vendored icons, delete them: $unused", unused.isEmpty())
    }
}
