package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The About screen's three outgoing actions all end in a URL, and a wrong one
 * is invisible in review: the screen still opens, the browser still launches,
 * and the wrong page appears.
 *
 * These cover the building blocks only — the row wiring and the placement are
 * checked by [AboutRowPlacementTest] and by `scripts/test-about.sh` on a device.
 */
class AboutLinksTest {

    @Test
    fun theRepositoryAndItsIssueFormAreTheDestinations() {
        assertEquals("https://github.com/denisimmoos/messages-minus", AboutLinks.REPO_URL)
        assertEquals(
            "https://github.com/denisimmoos/messages-minus/issues/new",
            AboutLinks.issuesUrl
        )
    }

    @Test
    fun betaBuildsLinkToDevelopmentAndStableBuildsToMain() {
        assertEquals("development", AboutLinks.branchFor("0.9.0-beta"))
        assertEquals("development", AboutLinks.branchFor("1.3.0-rc1"))
        assertEquals("main", AboutLinks.branchFor("1.2.0"))
        assertEquals("https://github.com/denisimmoos/messages-minus/blob/development/README.md", AboutLinks.readmeUrl("0.9.0-beta"))
        assertEquals("https://github.com/denisimmoos/messages-minus/blob/main/README.md", AboutLinks.readmeUrl("1.2.0"))
        assertEquals("https://github.com/denisimmoos/messages-minus/blob/main/README.md", AboutLinks.readmeUrl("1.2.0-debug-32f37c8"))
        assertEquals("denisimmoos", AboutLinks.DEVELOPER)
    }

    @Test
    fun debugBuildsCarryTheirCommitButLinkLikeTheirRelease() {
        assertEquals("main", AboutLinks.branchFor("1.2.0-debug-32f37c8"))
        assertEquals("development", AboutLinks.branchFor("0.9.0-beta-debug-32f37c8"))
        assertEquals("0.9.0-beta", AboutLinks.releaseName("0.9.0-beta-debug-32f37c8"))
        val gradle = generateSequence(java.io.File("").absoluteFile) { it.parentFile }
            .map { java.io.File(it, "app/build.gradle.kts") }.first { it.exists() }.readText()
        assertTrue(gradle.contains("\"git\", \"rev-parse\", \"--short=7\", \"HEAD\""))
        assertTrue("the sideload build type is gone", !gradle.contains("create(\"sideload\")"))
    }

    @Test
    fun theDeveloperChipPointsAtTheProfile() {
        assertEquals("https://github.com/denisimmoos", AboutLinks.PROFILE_URL)
    }

    @Test
    fun theIssueTitleNamesTheBuildThatReported() {
        val title = AboutLinks.issueTitle("1.0.31")
        assertTrue("title should name the version: $title", title.contains("1.0.31"))
        assertTrue("title should say it came from Messages⁻: $title", title.startsWith("Messages⁻ "))
    }

    @Test
    fun aBlankBodyLeavesTheFormEmpty() {
        assertEquals(
            "https://github.com/denisimmoos/messages-minus/issues/new?title=Messages%201.0.31",
            AboutLinks.issueUrl("Messages 1.0.31", "")
        )
    }

    @Test
    fun thePrefillIsPercentEncodedWithoutPlusForSpaces() {
        val url = AboutLinks.issueUrl("a b", "line one\nline two")
        assertTrue("spaces must be %20: $url", url.contains("title=a%20b"))
        assertTrue("newlines must be %0A: $url", url.contains("line%20one%0Aline%20two"))
        assertTrue("a '+' would arrive as a literal plus", !url.contains("+"))
    }

    @Test
    fun aReportThatAlreadyFitsIsAttachedWhole() {
        val report = "Messages diagnostics report\n--- App ---\nVersion: 1.0.31"
        assertEquals(report, diagnosticsForIssue(report, limit = 4096))
        assertEquals("trailing blank lines are dropped", "a", diagnosticsForIssue("a\n\n\n", 4096))
    }

    @Test
    fun aReportOverTheLimitIsCutToWholeLinesAndSaysSo() {
        val report = (1..200).joinToString("\n") { "line $it" }
        val trimmed = diagnosticsForIssue(report, limit = 120)
        assertTrue("the prefill must fit the limit: ${trimmed.length}", trimmed.length <= 120)
        assertTrue("the reader must be told it was cut: $trimmed", trimmed.contains("(truncated"))
        // Every kept line is a complete one; no half line glued to the marker.
        val keptLines = trimmed.substringBefore("\n(truncated").lines()
        assertEquals("the first line is kept", "line 1", keptLines.first())
        assertTrue("no line is cut in half", keptLines.all { it.matches(Regex("line \\d+")) })
    }

    @Test
    fun perConversationChannelsDoNotCrowdOutTheReport() {
        // On the reporting device the prefill was 4,053 characters of channel
        // names, so the app, theme, SIM and notification sections never reached
        // the issue at all.
        val report = buildString {
            appendLine("Messages diagnostics report")
            appendLine("--- App ---")
            appendLine("Version: 1.0.31 (34)")
            appendLine("Channels:")
            repeat(64) { appendLine("  messages_convo_${it}_default=4 (high)") }
            appendLine()
            appendLine("--- SIM ---")
            appendLine("Multi-SIM: false")
        }
        val body = diagnosticsForIssue(report, limit = 4096)
        assertTrue("the app section survives", body.contains("--- App ---"))
        assertTrue("the SIM section survives", body.contains("--- SIM ---"))
        assertTrue("the count is stated", body.contains("64 per-conversation channels omitted"))
        assertTrue("no raw channel names", !body.contains("messages_convo_0_default"))
        assertTrue(body.length < 500)
    }

    @Test
    fun aReportWithoutChannelsIsUntouched() {
        val report = "Messages diagnostics report\n--- App ---"
        assertEquals(report, diagnosticsForIssue(report, 4096))
    }

    @Test
    fun truncationKeepsTheSectionsThatAnswerReports() {
        val report = buildString {
            appendLine("Messages diagnostics report")
            appendLine("--- App ---")
            appendLine("Version: 1.0.31 (31)")
            repeat(500) { appendLine("--- filler $it ---") }
        }
        val trimmed = diagnosticsForIssue(report, limit = 4096)
        assertTrue("the app section survives: $trimmed", trimmed.contains("--- App ---"))
        assertTrue(trimmed.length <= 4096)
    }

    @Test
    fun thePrefilledLinkStaysShortEnoughToOpen() {
        // Readers reported a broken page with the 4 KB prefill; the encoded body
        // is now kept well inside what a browser or link handler passes through.
        val report = buildString {
            appendLine("Messages diagnostics report")
            repeat(400) { appendLine("line $it with some real-looking diagnostics content here") }
        }
        val body = diagnosticsForIssue(report)
        val encoded = AboutLinks.queryValue(body).length
        assertTrue("encoded body is ${encoded} chars", encoded <= AboutLinks.ISSUE_URL_LIMIT)
        assertTrue("the reader is told it was cut", body.endsWith("(truncated - full report in Diagnostics)"))
        // And a short report still goes through untouched.
        val small = "Messages diagnostics report\n--- App ---"
        assertEquals(small, diagnosticsForIssue(small))
    }

    @Test
    fun theLimitMatchesWhatGithubAccepts() {
        // GitHub drops a prefill body over 4,096 characters without telling
        // anyone, which would leave the reporter with an empty form.
        assertEquals(4096, AboutLinks.ISSUE_BODY_LIMIT)
    }

    @Test
    fun sharingPointsAtWhereTheAppCanBeDownloaded() {
        assertEquals(
            "https://github.com/denisimmoos/messages-minus/releases/latest",
            AboutLinks.releaseUrl("1.2.0")
        )
        assertEquals(
            "https://github.com/denisimmoos/messages-minus/releases",
            AboutLinks.releaseUrl("0.9.0-beta")
        )
    }

    @Test
    fun theShareTemplateTakesOnlyTheGitHubLink() {
        val res = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/res/values/strings_settings.xml") }
            .first { it.isFile }
            .readText()
        val entry = Regex("""<string name="about_share_text">(.*?)</string>""")
            .find(res)?.groupValues?.get(1)
        require(entry != null) { "about_share_text is missing" }
        assertTrue("the release link needs a slot: $entry", entry.contains("%1\$s"))
        assertFalse("Messages⁻ is not on F-Droid: $entry", entry.contains("F-Droid") || entry.contains("%2\$s"))
    }

    @Test
    fun everyLicenceEntryIsNamed() {
        assertTrue("licences are listed", AboutLinks.LICENCES.isNotEmpty())
        for ((licence, libraries) in AboutLinks.LICENCES) {
            assertTrue("every group names its licence", licence.isNotBlank())
            assertTrue("$licence should list its libraries", libraries.isNotEmpty())
            libraries.forEach { assertTrue("library name", it.isNotBlank()) }
        }
    }

    @Test
    fun aLicenceIsNamedOnceNoMatterHowManyLibrariesUseIt() {
        // The dialog draws one heading per licence; repeating the same licence
        // under every library is what made the old dialog a wall of identical
        // "Apache License 2.0" lines.
        val apache = AboutLinks.LICENCES["Apache License 2.0"]
        requireNotNull(apache) { "the Apache group is missing" }
        assertTrue("all four libraries sit under it", apache.size >= 4)
        assertEquals(
            "each licence appears exactly once",
            AboutLinks.LICENCES.keys.toList().distinct(),
            AboutLinks.LICENCES.keys.toList()
        )
    }

    @Test
    fun bundledFontsAreCreditedUnderTheirOwnLicence() {
        // DM Sans and Figtree ship in res/font under the SIL OFL, whose text
        // sits in assets/licenses; the dialog must name them, not only Apache.
        assertEquals(listOf("DM Sans", "Figtree"), AboutLinks.LICENCES["SIL Open Font License 1.1"])
        val assets = java.io.File(projectFile("app/src/main/assets/licenses"))
        assertTrue(java.io.File(assets, "DMSans-OFL.txt").exists())
        assertTrue(java.io.File(assets, "Figtree-OFL.txt").exists())
    }

    @Test
    fun aboutNamesTheAppLicenceAndPointsToTheReadmeNotAStar() {
        val values = java.io.File(projectFile("app/src/main/res/values/strings_settings.xml")).readText()
        val intro = Regex("""name="about_licences_intro">([^<]*)<""").find(values)!!.groupValues[1]
        assertTrue(intro, intro.contains("Messages⁻") && intro.contains("GPL v3") && intro.contains("an1ndra"))
        assertTrue("the star row is gone", !values.contains("about_star_"))
        assertTrue(java.io.File(projectFile("LICENSE")).readText().contains("GNU GENERAL PUBLIC LICENSE"))
        assertTrue(java.io.File(projectFile("LICENSE")).readText().contains("Version 3"))
    }

    private fun projectFile(path: String): String =
        java.io.File(com.redpantyhose.messages_minus.i18n.LocaleCatalog.repoRoot(), path).path
}
