package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The issue forms and Dependabot follow mighty-calendar-alarms: forms with a
 * version dropdown whose top entry is the current version, and one grouped
 * Dependabot pull request every Friday.
 */
class IssueTemplatesTest {

    private val root: File by lazy { LocaleCatalog.repoRoot() }

    private fun versionName(): String =
        Regex("""versionName = "([^"]+)"""").find(File(root, "app/build.gradle.kts").readText())!!.groupValues[1]

    private fun firstVersion(form: String): String {
        val text = File(root, ".github/ISSUE_TEMPLATE/$form").readText()
        val list = text.substringAfter("id: app-version").substringAfter("options:")
        return Regex("""^\s*- (\S+)""", RegexOption.MULTILINE).find(list)!!.groupValues[1]
    }

    @Test
    fun bothFormsOfferTheCurrentVersionFirst() {
        for (form in listOf("bug_report.yml", "feature_request.yml")) {
            assertEquals(form, versionName(), firstVersion(form))
        }
    }

    @Test
    fun bugReportsAskWhatAFixNeeds() {
        val bug = File(root, ".github/ISSUE_TEMPLATE/bug_report.yml").readText()
        for (id in listOf("what-happens", "app-version", "android-version", "phone-brand", "message-kind", "how-often")) {
            assertTrue("bug form misses $id", bug.contains("id: $id"))
        }
        // minSdk 29: nothing older than Android 10 is offered.
        assertTrue(!bug.contains("Android 9"))
        assertTrue(File(root, ".github/ISSUE_TEMPLATE/config.yml").readText().contains("blank_issues_enabled: true"))
    }

    @Test
    fun dependabotGroupsEverythingIntoOneFridayPullRequest() {
        val yml = File(root, ".github/dependabot.yml").readText()
        assertTrue(yml.contains("interval: \"weekly\""))
        assertTrue(yml.contains("day: \"friday\""))
        assertTrue(yml.contains("package-ecosystem: \"gradle\""))
        assertTrue(yml.contains("package-ecosystem: \"github-actions\""))
        assertEquals(2, Regex("multi-ecosystem-group: \"all-updates\"").findAll(yml).count())
    }
}
