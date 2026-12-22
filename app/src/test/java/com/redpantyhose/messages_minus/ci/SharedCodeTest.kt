package com.redpantyhose.messages_minus.ci

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Code that was copied all over the app lives in one place; new copies fail here. */
class SharedCodeTest {

    private val root: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .first { File(it, "app/src/main/java").isDirectory }
    }

    private val sources: Map<String, String> by lazy {
        File(root, "app/src/main/java").walk().filter { it.extension == "kt" }
            .associate { it.name to it.readText() }
    }

    private fun filesWith(text: String) = sources.filterValues { it.contains(text) }.keys

    @Test
    fun onlyTheSharedHelperKeepsABroadcastOpen() {
        assertEquals(setOf("ReceiverWork.kt"), filesWith("= goAsync()"))
    }

    @Test
    fun aHelperThatKeepsABroadcastOpenAlwaysFinishesIt() {
        val cleanup = sources.getValue("ReceiverWork.kt").substringAfter("} finally {")
        assertTrue(cleanup.contains("pendingResult.finish()"))
    }

    @Test
    fun theDuplicateScriptsLookAtTheRealSources() {
        val scripts = File(root, ".agents/skills/duplicate-code/scripts").listFiles { f: File -> f.extension == "py" }!!
        assertEquals(2, scripts.size)
        for (script in scripts) {
            val path = Regex("""app/src/main/java/[\w/]+""").find(script.readText())?.value
            assertTrue("${script.name} searches $path", path != null && File(root, path).walk().any { it.extension == "kt" })
        }
    }

    @Test
    fun noTextIsStoredTwiceInEveryLanguage() {
        val res = File(root, "app/src/main/res")
        val locales = res.listFiles { f: File -> f.name.startsWith("values") }!!
            .map { File(it, "strings.xml") }.filter { it.isFile }
            .map { file ->
                Regex("""<string name="(\w+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
                    .findAll(file.readText()).associate { it.groupValues[1] to it.groupValues[2] }
            }
        val names = locales.maxBy { it.size }.keys
        val copies = names.groupBy { name -> locales.map { it[name] } }.values.filter { it.size > 1 }
        assertEquals(emptyList<List<String>>(), copies)
    }
}
