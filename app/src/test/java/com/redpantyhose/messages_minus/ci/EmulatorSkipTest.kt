package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** main skips an emulator check only when a tested beta has the same code. */
class EmulatorSkipTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val root = LocaleCatalog.repoRoot()
    private val script = File(root, ".github/emulator/same-code.sh")
    private lateinit var repo: File
    private lateinit var beta: String

    @Before
    fun commitBeta() {
        repo = folder.newFolder("repo")
        git("init", "-q")
        write("app/build.gradle.kts", gradle("1.4.0-beta", 40))
        write("app/src/Main.kt", "fun main() = Unit\n")
        write("docs/release-notes/1.4.0-beta.md", "Beta\n")
        write(".github/workflows/tests.yml", "name: Tests\n")
        write(".github/ISSUE_TEMPLATE/bug.yml", "version: 1.4.0-beta\n")
        beta = commit()
    }

    @Test
    fun `the same commit is the same code`() = assertSame(true)

    @Test
    fun `only the version, docs and issue templates may differ`() {
        write("app/build.gradle.kts", gradle("1.4.0", 41))
        write("docs/release-notes/1.4.0.md", "Stable\n")
        write(".github/ISSUE_TEMPLATE/bug.yml", "version: 1.4.0\n")
        commit()
        assertSame(true)
    }

    @Test
    fun `skills, top level texts and unit tests are not part of the app`() {
        write(".agents/skills/release/SKILL.md", "Changed\n")
        write("AGENTS.md", "Changed\n")
        write("app/src/test/java/SomeTest.kt", "class SomeTest\n")
        write("mms/src/test/java/OtherTest.kt", "class OtherTest\n")
        write(".github/emulator/same-code.sh", "exit 1\n")
        commit()
        assertSame(true)
    }

    @Test
    fun `a text file inside the app is other code`() {
        write("app/src/main/assets/license.md", "Changed\n")
        commit()
        assertSame(false)
    }

    @Test
    fun `a changed source file is other code`() {
        write("app/src/Main.kt", "fun main() = println()\n")
        commit()
        assertSame(false)
    }

    @Test
    fun `a changed dependency is other code`() {
        write("app/build.gradle.kts", gradle("1.4.0", 41, library = "1.1"))
        commit()
        assertSame(false)
    }

    @Test
    fun `a change on the version line beside the version is other code`() {
        write("app/build.gradle.kts", gradle("1.4.0", 41).replace("41", "41 + 1"))
        commit()
        assertSame(false)
    }

    @Test
    fun `a changed workflow is other code`() {
        write(".github/workflows/tests.yml", "name: Other\n")
        commit()
        assertSame(false)
    }

    @Test
    fun `a renamed file is other code`() {
        git("mv", "app/src/Main.kt", "app/src/Renamed.kt")
        commit()
        assertSame(false)
    }

    @Test
    fun `a file moved into docs is other code`() {
        git("mv", "app/src/Main.kt", "docs/Main.kt")
        commit()
        assertSame(false)
    }

    @Test
    fun `an unknown commit is other code`() {
        beta = "0123456789abcdef0123456789abcdef01234567"
        assertSame(false)
        beta = ""
        assertSame(false)
    }

    @Test
    fun `a stable commit is not a tested beta`() {
        write("app/build.gradle.kts", gradle("1.4.0", 41))
        beta = commit()
        assertSame(false)
    }

    @Test
    fun `only main asks, with the history and a smoke test that passed`() {
        assertTrue(script.canExecute())
        val job = File(root, ".github/workflows/tests.yml").readText().substringAfter("\n  emulator:")
        assertTrue(job.contains("fetch-depth: \${{ github.ref == 'refs/heads/main' && '0' || '1' }}"))
        val onMain = job.substringAfter("if [ \"\$BRANCH\" = main ]; then\n")
        assertTrue(onMain.contains("runs?branch=development&status=success"))
        assertTrue(
            onMain.contains(
                "if .github/emulator/same-code.sh \"\$BETA\" \"\$GITHUB_SHA\" && passed_in \"\$RUN\"; then",
            ),
        )
    }

    @Test
    fun `an unanswered tag lookup does not skip the check`() {
        val job = File(root, ".github/workflows/tests.yml").readText().substringAfter("\n  emulator:")
        val lookup = job.substringAfter("git/ref/tags/\$TAG").substringBefore("is not a new release")
        assertTrue(lookup.contains("if [ \"\$CODE\" = \"200\" ]; then"))
    }

    private fun gradle(name: String, code: Int, library: String = "1.0") = """
        |android {
        |    defaultConfig {
        |        versionCode = $code
        |        versionName = "$name"
        |    }
        |}
        |dependencies {
        |    implementation("example:library:$library")
        |}
        |
    """.trimMargin()

    private fun write(path: String, text: String) =
        File(repo, path).apply { parentFile!!.mkdirs() }.writeText(text)

    private fun commit(): String {
        git("add", "-A")
        git("commit", "-q", "-m", "test")
        return git("rev-parse", "HEAD").trim()
    }

    private fun git(vararg args: String): String {
        val identity = listOf("-c", "user.name=test", "-c", "user.email=test@example.invalid", "-c", "commit.gpgsign=false")
        val (exit, output) = run(listOf("git") + identity + args)
        assertEquals(output, 0, exit)
        return output
    }

    private fun assertSame(expected: Boolean) {
        val (exit, output) = run(listOf(script.path, beta))
        assertEquals(output, if (expected) 0 else 1, exit)
    }

    private fun run(command: List<String>): Pair<Int, String> {
        val process = ProcessBuilder(command).directory(repo).redirectErrorStream(true).apply {
            environment().keys.removeAll { it.startsWith("GIT_") }
            environment()["GIT_CONFIG_GLOBAL"] = "/dev/null"
            environment()["GIT_CONFIG_NOSYSTEM"] = "1"
        }.start()
        val output = process.inputStream.bufferedReader().readText()
        return process.waitFor() to output
    }
}
