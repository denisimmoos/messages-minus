package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Versions: even minor = stable on main, odd minor = pre-release (with a dash)
 * on development. The version code is derived from the name and must match
 * the literal in app/build.gradle.kts; release.yml skips a version on the
 * wrong branch and signs every APK with the one sideload key.
 */
class ReleasePipelineTest {

    private val root = LocaleCatalog.repoRoot()
    private val gradle = File(root, "app/build.gradle.kts").readText()
    private val release = File(root, ".github/workflows/release.yml").readText()
    private val tests = File(root, ".github/workflows/tests.yml").readText()

    private fun codeFor(name: String): Int {
        val m = Regex("""^(\d+)\.(\d+)\.(\d+)(?:-([A-Za-z]+)\.?(\d*))?$""").matchEntire(name)!!
        val (major, minor, patch) = m.groupValues.subList(1, 4).map { it.toInt() }
        val label = m.groupValues[4]
        val stage = if (label.isEmpty()) 90 else
            mapOf("alpha" to 10, "beta" to 30, "rc" to 50).getValue(label) + (m.groupValues[5].ifEmpty { "0" }.toInt())
        return (major * 10000 + minor * 100 + patch) * 100 + stage
    }

    private val versionName = Regex("""versionName = "([^"]+)"""").find(gradle)!!.groupValues[1]
    private val versionCode = Regex("""versionCode = (\d+)""").find(gradle)!!.groupValues[1].toInt()

    @Test
    fun versionCodeFollowsTheName() {
        assertEquals(codeFor(versionName), versionCode)
        assertEquals(1010030, codeFor("1.1.0-beta"))
        assertEquals(1020090, codeFor("1.2.0"))
        assertEquals(1030052, codeFor("1.3.0-rc2"))
        assertTrue(codeFor("1.2.0") > codeFor("1.1.9-rc19"))
    }

    @Test
    fun versionCodeIsHigherThanTheLastUpstreamCode() {
        assertTrue(versionCode > 41)
    }

    @Test
    fun releaseEnforcesEvenMinorOnMainAndOddOnDevelopment() {
        assertTrue(release.contains("""[ "${'$'}BRANCH" = "main" ] && [ ${'$'}((MINOR % 2)) -eq 1 ]"""))
        assertTrue(release.contains("""[ "${'$'}BRANCH" = "development" ] && [ ${'$'}((MINOR % 2)) -eq 0 ]"""))
        assertTrue(Regex("""branches:\s*\n\s*- main\s*\n\s*- development""").containsMatchIn(release))
    }

    @Test
    fun releaseIsSignedWithTheSideloadKeyFromSecrets() {
        assertTrue(release.contains("Missing repository secret SIDELOAD_KEYSTORE_BASE64"))
        assertTrue(release.contains("\$RUNNER_TEMP/sideload.keystore"))
        assertTrue(release.contains("CN=Messages sideload"))
        assertTrue(release.contains("-PappVersion="))
    }

    @Test
    fun testsRunOnEveryBranchAndFeedTheRelease() {
        assertTrue(tests.contains("name: Tests"))
        assertTrue(release.contains("workflows: [Tests]"))
        assertTrue(tests.contains(":app:testDebugUnitTest"))
    }
}
