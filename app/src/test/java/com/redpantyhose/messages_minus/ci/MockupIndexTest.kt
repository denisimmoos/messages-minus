package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every folder under `docs/mockups` has a README that links each of its
 * mockup images, every link points at a file that exists, and the top
 * README lists every folder.
 */
class MockupIndexTest {

    private val dir: File by lazy { File(LocaleCatalog.repoRoot(), "docs/mockups") }

    private val folders: List<File> by lazy {
        dir.listFiles { f -> f.isDirectory }.orEmpty().sortedBy { it.name }
    }

    private fun links(readme: File): List<File> =
        Regex("""\]\(([^)#]+\.(?:png|md))\)""")
            .findAll(readme.readText())
            .map { File(readme.parentFile, it.groupValues[1]).canonicalFile }
            .toList()

    @Test
    fun everyFolderHasAReadme() {
        assertTrue("no mockup folders", folders.isNotEmpty())
        val missing = folders.filterNot { File(it, "README.md").isFile }.map { it.name }
        assertTrue("mockup folders without README: $missing", missing.isEmpty())
    }

    @Test
    fun everyLinkPointsAtAFile() {
        val readmes = listOf(File(dir, "README.md")) + folders.map { File(it, "README.md") }.filter { it.isFile }
        val missing = readmes.flatMap { links(it) }.filterNot { it.isFile }
        assertTrue("README links missing files: $missing", missing.isEmpty())
    }

    @Test
    fun everyMockupImageIsListedInItsFolder() {
        val unlisted = folders.filter { File(it, "README.md").isFile }.flatMap { folder ->
            val listed = links(File(folder, "README.md")).toSet()
            folder.listFiles { f -> f.extension == "png" }.orEmpty()
                .filterNot { it.canonicalFile in listed }
                .map { "${folder.name}/${it.name}" }
        }
        assertTrue("mockups not in their README: $unlisted", unlisted.isEmpty())
    }

    @Test
    fun theTopReadmeListsEveryFolder() {
        val listed = links(File(dir, "README.md")).toSet()
        val unlisted = folders.filterNot { File(it, "README.md").canonicalFile in listed }.map { it.name }
        assertTrue("folders not in docs/mockups/README.md: $unlisted", unlisted.isEmpty())
    }
}
