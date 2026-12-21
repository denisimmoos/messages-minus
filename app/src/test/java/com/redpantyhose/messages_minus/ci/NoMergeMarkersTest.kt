package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** A merge conflict left in a committed file breaks the build or ships as text. */
class NoMergeMarkersTest {

    private val root = LocaleCatalog.repoRoot()
    private val marker = Regex("""(?m)^(<{7}|>{7}) """)

    @Test
    fun noFileKeepsConflictMarkers() {
        val dirs = listOf("app/src", "mms/src", ".github", ".agents", "docs")
        val bad = dirs.flatMap { File(root, it).walkTopDown().filter { f -> f.isFile && f.extension in setOf("kt", "kts", "xml", "md", "yml", "sh") }.toList() }
            .plus(listOf("README.md", "AGENTS.md", "PRIVACY.md").map { File(root, it) }.filter { it.isFile })
            .filter { marker.containsMatchIn(it.readText()) }
            .map { it.relativeTo(root).path }
        assertTrue("conflict markers in $bad", bad.isEmpty())
    }
}
