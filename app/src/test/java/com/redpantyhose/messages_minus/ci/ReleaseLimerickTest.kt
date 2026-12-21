package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every release on main opens its notes with a limerick about the app
 * (.agents/skills/release). Pre-releases on development have none.
 */
class ReleaseLimerickTest {

    private val root = LocaleCatalog.repoRoot()

    @Test
    fun theReleaseSkillAsksForALimerickOnMain() {
        val skill = File(root, ".agents/skills/release/SKILL.md").readText()
        assertTrue(skill.contains("open with a new limerick about Messages⁻"))
        assertTrue(skill.contains("five lines, rhyme AABBA"))
    }

    @Test
    fun everyStableReleaseNoteOpensWithAFiveLineLimerick() {
        val notes = File(root, "docs/release-notes").listFiles().orEmpty()
            .filter { it.name.matches(Regex("""v\d+\.\d+\.\d+\.md""")) }
        notes.forEach { file ->
            val stanza = file.readLines().dropWhile { it.isBlank() }.takeWhile { it.isNotBlank() }
            assertEquals("${file.name} must open with a five-line limerick", 5, stanza.size)
        }
    }

    @Test
    fun noLimerickIsUsedTwice() {
        val stanzas = File(root, "docs/release-notes").listFiles().orEmpty()
            .filter { it.name.matches(Regex("""v\d+\.\d+\.\d+\.md""")) }
            .map { f -> f.readLines().dropWhile { it.isBlank() }.takeWhile { it.isNotBlank() }.joinToString("\n") }
        assertEquals(stanzas.size, stanzas.toSet().size)
    }

    @Test
    fun aStableVersionCannotShipWithoutItsNotes() {
        val gradle = File(root, "app/build.gradle.kts").readText()
        val name = Regex("""versionName = "([^"]+)"""").find(gradle)!!.groupValues[1]
        if (!name.contains('-')) {
            assertTrue("v$name goes to main: write docs/release-notes/v$name.md with a limerick",
                File(root, "docs/release-notes/v$name.md").isFile)
        }
    }
}
