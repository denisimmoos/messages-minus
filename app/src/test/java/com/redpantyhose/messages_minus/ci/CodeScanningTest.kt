package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The security scans on GitHub (.agents/skills/code-scanning). */
class CodeScanningTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val root = LocaleCatalog.repoRoot()
    private val skill = File(root, ".agents/skills/code-scanning")

    private fun run(vararg command: String): Pair<Int, String> {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        return process.waitFor() to output
    }

    @Test
    fun bitOperationsNextToAComparisonHaveParentheses() {
        val bare = Regex("""\s(?:and|or|xor|shl|shr|ushr)\s+[\w.]+(?:\(\))?\s*(?:[=!]=|[<>]=?\s)""")
        val offenders = listOf("app/src/main/java", "mms/src/main/java").flatMap { source ->
            File(root, source).walkTopDown().filter { it.extension == "kt" }.flatMap { file ->
                file.readLines().mapIndexedNotNull { index, line ->
                    val code = line.replace(Regex("\"[^\"]*\""), "\"\"").substringBefore("//").trim()
                    if (!code.startsWith("*") && !code.startsWith("/*") && bare.containsMatchIn(code)) {
                        "${file.name}:${index + 1}"
                    } else {
                        null
                    }
                }
            }.toList()
        }
        assertEquals("write (a and b) != 0", emptyList<String>(), offenders)
    }

    @Test
    fun aFindingIsListedAndFailsTheScan() {
        fun findings(results: String): Pair<Int, String> {
            val sarif = folder.newFile()
            sarif.writeText("""{"runs":[{"results":[$results]}]}""")
            return run("python3", File(skill, "scripts/findings.py").path, sarif.path)
        }
        assertEquals(0 to "0 findings to fix\n", findings(""))
        val (exit, output) = findings(
            """{"ruleId":"secret","message":{"text":"A password"},""" +
                """"locations":[{"physicalLocation":{"artifactLocation":{"uri":"app/A.kt"},"region":{"startLine":7}}}]}"""
        )
        assertEquals(1, exit)
        assertEquals("app/A.kt:7: secret: A password\n1 findings to fix\n", output)
    }

    @Test
    fun githubScansEveryCodePushAndFailsOnFindings() {
        val workflow = File(root, ".github/workflows/security.yml").readText()
        val trigger = workflow.substringBefore("\njobs:")
        assertTrue(Regex("branches:\\s+- development").containsMatchIn(trigger))
        listOf("app/**", "mms/**", "gradle/**", "*.gradle.kts", ".github/**").forEach {
            assertTrue(it, trigger.contains("- '$it'"))
        }
        val jobs = Regex("""(?m)^  \w+:$""").split(workflow.substringAfter("\njobs:\n")).drop(1)
        jobs.forEach { job ->
            val upload = job.lastIndexOf("codeql-action/upload-sarif@")
            val fail = job.indexOf("Fail when there is something to fix")
            assertTrue("upload first, then fail: $job", upload in 0 until fail)
        }
    }

    @Test
    fun theRulesAskToCheckTheScansAfterAPush() {
        listOf("AGENTS.md", ".agents/skills/branches/SKILL.md").forEach {
            assertTrue(it, File(root, it).readText().contains(".agents/skills/code-scanning"))
        }
    }
}
