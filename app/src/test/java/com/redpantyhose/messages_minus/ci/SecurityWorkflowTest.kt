package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The upload steps in one workflow run the same version of `github/codeql-action`. */
class SecurityWorkflowTest {

    private val workflowsDir = File(LocaleCatalog.repoRoot(), ".github/workflows")

    // The 40-hex commit is what actually runs; the `# vX.Y.Z` comment is not
    // machine-checkable.
    private val codeqlStep =
        Regex("""uses:\s*github/codeql-action/([A-Za-z-]+)@([0-9a-f]{40})""")

    private fun pins(file: File): List<Triple<String, String, Int>> =
        file.readLines().mapIndexedNotNull { index, line ->
            codeqlStep.find(line)?.let {
                Triple(it.groupValues[1], it.groupValues[2], index + 1)
            }
        }

    private fun workflowFiles(): List<File> =
        workflowsDir.listFiles { file ->
            file.isFile && (file.name.endsWith(".yml") || file.name.endsWith(".yaml"))
        }?.sortedBy { it.name }.orEmpty()

    @Test
    fun everyCodeqlActionStepInAWorkflowUsesTheSameCommit() {
        val files = workflowFiles()
        assertTrue("no workflow files under $workflowsDir", files.isNotEmpty())

        val mismatches = files.mapNotNull { file ->
            val steps = pins(file)
            if (steps.isEmpty()) return@mapNotNull null
            if (steps.map { it.second }.distinct().size == 1) return@mapNotNull null
            "${file.name}: " + steps.joinToString(", ") {
                "${it.first}@${it.second.take(7)} (line ${it.third})"
            }
        }

        assertEquals(
            "github/codeql-action versions must match within a workflow",
            emptyList<String>(),
            mismatches
        )
    }

    @Test
    fun theScanHasOnlyTheJobsDenisKept() {
        val jobs = File(workflowsDir, "security.yml").readText().substringAfter("\njobs:\n")
        val names = Regex("""(?m)^  (\w+):$""").findAll(jobs).map { it.groupValues[1] }.toList()
        assertEquals(listOf("semgrep", "trivy"), names)
    }
}
