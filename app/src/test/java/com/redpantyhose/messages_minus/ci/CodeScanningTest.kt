package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The CodeQL scan before a push and on GitHub (.agents/skills/code-scanning). */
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

    private fun script(name: String) = File(skill, "scripts/$name").path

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
    fun everyAcceptedFindingNamesAFileAndAReason() {
        val entries = File(skill, "accepted.tsv").readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split("\t") }
        val files = listOf("app/src/main/java", "mms/src/main/java")
            .flatMap { File(root, it).walkTopDown().toList() }.map { it.invariantSeparatorsPath }
        entries.forEach { entry ->
            assertEquals("$entry", 4, entry.size)
            assertTrue("no reason: $entry", entry[3].isNotBlank())
            assertTrue("no such file: $entry", files.any { it.endsWith("/" + entry[1]) })
        }
    }

    @Test
    fun anAcceptedFindingCoversOnlyOne() {
        val result = """{"ruleId":"java/deprecated-call","message":{"text":"Invoking SubscriptionInfo.getNumber"},""" +
            """"locations":[{"physicalLocation":{"artifactLocation":{"uri":"app/data/SimCard.kt"},"region":{"startLine":7}}}]}"""
        fun findings(vararg results: String): Pair<Int, String> {
            val sarif = folder.newFile()
            sarif.writeText("""{"runs":[{"tool":{"driver":{"name":"CodeQL"}},"results":[${results.joinToString(",")}]}]}""")
            return run("python3", script("findings.py"), sarif.path)
        }
        assertEquals(0, findings(result).first)
        val (exit, output) = findings(result, result)
        assertEquals(1, exit)
        assertTrue(output, output.contains("app/data/SimCard.kt:7") && output.contains("1 findings to fix"))
    }

    private fun prepared(kotlin: String): String {
        val codeql = folder.newFolder()
        File(codeql, "java/tools").mkdirs()
        File(codeql, "java/tools/kotlin-versions.list").writeText("2.4.0\n2.4.20\n2.5.0-Beta1\n")
        val source = folder.newFolder()
        File(source, "gradle").mkdirs()
        val versions = File(source, "gradle/libs.versions.toml")
        versions.writeText("[versions]\nagp = \"9.5.3\"\nkotlin = \"$kotlin\"\n")
        val (exit, output) = run("bash", script("prepare-kotlin.sh"), codeql.path, source.path)
        assertEquals(output, 0, exit)
        return versions.readLines().last()
    }

    @Test
    fun theScanUsesAKotlinVersionCodeqlCanRead() {
        assertEquals("kotlin = \"2.4.20\"", prepared("2.5.0"))
        assertEquals("kotlin = \"2.4.21\"", prepared("2.4.21"))
        assertEquals("kotlin = \"2.3.20\"", prepared("2.3.20"))
    }

    @Test
    fun aKotlinFileThatCodeqlCannotReadFailsTheScan() {
        fun check(failed: String): Int {
            val database = folder.newFolder()
            File(database, "log").mkdirs()
            File(database, "log/kotlin-extractor.1.log").writeText(
                "Extracting file /s/app/src/main/A.kt\nExtracting file /s/mms/src/main/B.kt\n$failed"
            )
            return run("bash", script("check-extraction.sh"), database.path, "/s").first
        }
        assertEquals(0, check(""))
        assertEquals(1, check("Failed to extract '/s/app/src/main/A.kt'\n"))
        assertEquals(1, run("bash", script("check-extraction.sh"), folder.newFolder().path, "/s").first)
    }

    @Test
    fun githubChecksTheExtractionBeforeItUploads() {
        val workflow = File(root, ".github/workflows/security.yml").readText().substringBefore("\n  semgrep:")
        val order = listOf(
            "codeql-action/init@", "prepare-kotlin.sh", "Build for CodeQL", "check-extraction.sh",
            "codeql-action/analyze@", "upload: never", "findings.py", "codeql-action/upload-sarif@"
        ).map { workflow.indexOf(it) }
        assertFalse("a step is missing: $order", order.contains(-1))
        assertEquals(order.sorted(), order)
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
    fun theRulesAskForTheScanBeforeAPush() {
        listOf("AGENTS.md", ".agents/skills/branches/SKILL.md").forEach {
            assertTrue(it, File(root, it).readText().contains(".agents/skills/code-scanning"))
        }
    }
}
