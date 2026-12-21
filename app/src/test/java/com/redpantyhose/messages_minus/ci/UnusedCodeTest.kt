package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every function, class and object declared in the app and the MMS library is
 * used by the code that ships. A declaration whose name appears nowhere else is
 * dead: it goes, together with any test that only kept it alive.
 *
 * Constants are left out on purpose: the MMS library keeps the spec's complete
 * value tables (`HeaderField`), and an unused value there is documentation.
 */
class UnusedCodeTest {

    private val root: File by lazy { LocaleCatalog.repoRoot() }

    private val shipped: List<File> by lazy {
        listOf("app/src/main", "app/src/debug", "mms/src/main")
            .map { File(root, it) }
            .flatMap { dir ->
                dir.walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }.toList()
            }
    }

    @Test
    fun everyDeclarationIsUsed() {
        val words = HashMap<String, Int>()
        val texts = shipped.associateWith { it.readText() }
        texts.values.forEach { text ->
            WORD.findAll(text).forEach { words.merge(it.value, 1, Int::plus) }
        }
        val unused = texts.filterKeys { it.extension == "kt" && "/src/debug/" !in it.path }
            .flatMap { (file, text) ->
                DECLARATION.findAll(text)
                    .filterNot { "override" in it.groupValues[1] }
                    .map { it.groupValues[3] }
                    .filter { it !in ENTRY_POINTS && (words[it] ?: 0) <= 1 }
                    .map { "${file.name}: $it" }
                    .toList()
            }
        assertTrue("declared but never used: $unused", unused.isEmpty())
    }

    private companion object {
        val WORD = Regex("""[A-Za-z_][A-Za-z0-9_]*""")
        val DECLARATION = Regex(
            """(?m)^\s*((?:(?:private|internal|public|protected|override|inline|suspend|data|enum|sealed|abstract|open|operator|infix|value|annotation)\s+)*)""" +
                """(fun|class|object|interface)\s+(?:<[^>]*>\s*)?(?:[A-Za-z0-9_<>?, ]+\.)?([A-Za-z_][A-Za-z0-9_]*)"""
        )

        /**
         * Called by the platform or Kotlin, never by name, and the few hooks
         * tests need: cache probes, the contrast formula, and PDU builders.
         */
        val ENTRY_POINTS = setOf(
            "getValue", "setValue", "invoke", "main", "Companion",
            "clearDateFormatterCache", "byteSize", "cacheEntryCounts", "contrastRatio",
            "utf8", "setEncodedList", "textContent",
        )
    }
}
