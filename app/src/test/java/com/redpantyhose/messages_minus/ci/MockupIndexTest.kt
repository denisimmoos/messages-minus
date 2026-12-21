package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** `docs/mockups/README.md` links every mockup image, and every link points at a file that exists. */
class MockupIndexTest {

    private val dir: File by lazy { File(LocaleCatalog.repoRoot(), "docs/mockups") }

    private val links: Set<String> by lazy {
        Regex("""\]\(([^)#]+\.(?:png|html))\)""")
            .findAll(File(dir, "README.md").readText())
            .map { it.groupValues[1] }
            .toSet()
    }

    @Test
    fun everyLinkPointsAtAFile() {
        assertTrue("README links no mockup", links.isNotEmpty())
        val missing = links.filterNot { File(dir, it).isFile }
        assertTrue("README links missing files: $missing", missing.isEmpty())
    }

    @Test
    fun everyMockupImageIsListed() {
        val listed = links.map { File(dir, it).canonicalFile }.toSet()
        val images = dir.walkTopDown().filter { it.isFile && it.extension == "png" }.toList()
        val unlisted = images.filterNot { it.canonicalFile in listed }.map { it.name }
        assertTrue("mockups not in README: $unlisted", unlisted.isEmpty())
    }
}
