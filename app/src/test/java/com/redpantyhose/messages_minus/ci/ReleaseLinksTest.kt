package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import com.redpantyhose.messages_minus.ui.AboutLinks
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A release on main links to main, a pre-release to development, never to a
 * work branch (.agents/skills/release).
 */
class ReleaseLinksTest {

    private val root = LocaleCatalog.repoRoot()
    private val branchRef = Regex("""(?:/(?:blob|tree|raw)/|[?&]branch=|branch%3A)([A-Za-z0-9_.-]+(?:/[A-Za-z0-9_.-]+)?)""")

    private fun branchesIn(text: String) = branchRef.findAll(text).map { it.groupValues[1] }
        .map { if (it.startsWith("claude/")) it else it.substringBefore('/') }.toSet()

    @Test
    fun releaseNotesLinkOnlyToTheirOwnBranch() {
        File(root, "docs/release-notes").listFiles().orEmpty().filter { it.extension == "md" }.forEach { f ->
            val version = f.nameWithoutExtension.removePrefix("v")
            val expected = if (version.contains('-')) "development" else "main"
            branchesIn(f.readText()).forEach {
                assertEquals("${f.name} links to $it", expected, it)
            }
        }
    }

    @Test
    fun theStableNotesLinkTheMainReadme() {
        val gradle = File(root, "app/build.gradle.kts").readText()
        val name = Regex("""versionName = "([^"]+)"""").find(gradle)!!.groupValues[1]
        if (!name.contains('-')) {
            val notes = File(root, "docs/release-notes/v$name.md").readText()
            assertTrue(notes.contains("github.com/denisimmoos/messages-minus/blob/main/README.md"))
        }
    }

    @Test
    fun theReadmeLinksNoWorkBranchAndShowsBothTestBadges() {
        val readme = File(root, "README.md").readText()
        val branches = branchesIn(readme)
        assertTrue("README links to $branches", branches.all { it == "main" || it == "development" })
        assertTrue(readme.contains("tests.yml?branch=main"))
        assertTrue(readme.contains("tests.yml?branch=development"))
    }

    @Test
    fun theAppOpensTheBranchOfItsOwnVersion() {
        assertEquals("main", AboutLinks.branchFor("1.0.1"))
        assertEquals("development", AboutLinks.branchFor("1.1.0-beta"))
        assertTrue(AboutLinks.readmeUrl("1.0.1").contains("/blob/main/"))
    }
}
