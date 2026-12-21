package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * README images come from .github/emulator/screenshots.sh with demo data
 * only (.agents/skills/readme-screenshots).
 */
class ReadmeScreenshotsTest {

    private val root = LocaleCatalog.repoRoot()

    @Test
    fun everyReadmeImageExists() {
        val readme = File(root, "README.md").readText()
        val images = Regex("""docs/screenshots/[\w-]+\.jpg""").findAll(readme).map { it.value }.toSet()
        assertTrue(images.size >= 7)
        images.forEach { assertTrue("missing $it", File(root, it).isFile) }
    }

    @Test
    fun theScreenshotScriptUsesOnlyDemoNumbers() {
        val script = File(root, ".github/emulator/screenshots.sh").readText()
        val numbers = Regex("""\+\d{6,}""").findAll(script).map { it.value }.toList()
        assertTrue(numbers.isNotEmpty())
        numbers.forEach { assertTrue("$it is not a 555-01xx demo number", it.matches(Regex("""\+1555010\d"""))) }
    }

    @Test
    fun theScreenshotWorkflowNeverRunsOnReleaseBranches() {
        val wf = File(root, ".github/workflows/screenshots.yml").readText()
        assertTrue(wf.contains("branches-ignore:\n      - main\n      - development"))
        assertTrue(wf.contains("workflow_dispatch"))
    }
}
