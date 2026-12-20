package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Upstream leftovers that were removed from the fork stay removed, and no
 * string in `values/` is kept that the app never shows.
 */
class LeftoversTest {

    private val root: File by lazy { LocaleCatalog.repoRoot() }

    @Test
    fun upstreamLeftoversStayRemoved() {
        val gone = listOf(
            "fastlane", "scripts", ".gitmodules", "crowdin.yml",
            "docs/design", "docs/Development.md", "docs/lane8-integrator-patches.md",
            "docs/get-it-on-fdroid.png", "docs/get-it-on-github.png",
            ".github/pull_request_template.md",
            ".github/ISSUE_TEMPLATE/bug_report.md", ".github/ISSUE_TEMPLATE/feature_request.md",
            "app/src/androidTest",
        )
        val back = gone.filter { File(root, it).exists() }
        assertTrue("removed leftovers are back: $back", back.isEmpty())
    }

    @Test
    fun theReadmeImagesExist() {
        val readme = File(root, "README.md").readText()
        val images = Regex("""<img src="([^"]+)"""").findAll(readme).map { it.groupValues[1] }
            .filterNot { it.startsWith("http") }.toList()
        assertTrue("README shows no local image", images.isNotEmpty())
        val missing = images.filterNot { File(root, it).isFile }
        assertTrue("README images missing: $missing", missing.isEmpty())
    }

    @Test
    fun everyStringIsUsed() {
        val values = File(root, "app/src/main/res/values")
        val keys = values.listFiles { f -> f.name.startsWith("strings") && f.extension == "xml" }
            .orEmpty()
            .flatMap { Regex("""<string name="([^"]+)"""").findAll(it.readText()).map { m -> m.groupValues[1] }.toList() }
        val sources = listOf("app/src/main", "app/src/debug")
            .map { File(root, it) }
            .flatMap { dir -> dir.walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }.toList() }
            .joinToString("\n") { it.readText() }
        val unused = keys.filterNot { key ->
            Regex("""(R\.string\.|@string/)${Regex.escape(key)}\b""").containsMatchIn(sources)
        }
        assertTrue("strings nothing uses: $unused", unused.isEmpty())
    }
}
