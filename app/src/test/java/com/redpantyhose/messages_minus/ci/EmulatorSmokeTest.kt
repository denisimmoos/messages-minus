package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A release push starts the debug app on Android 10, 12, 14 and 17 and sends
 * it an SMS. A failed start blocks the release, because release.yml only runs
 * after the whole Tests workflow passed. Every push runs lint's NewApi check.
 */
class EmulatorSmokeTest {

    private val root = LocaleCatalog.repoRoot()
    private val tests = File(root, ".github/workflows/tests.yml").readText()
    private val smoke = File(root, ".github/emulator/smoke.sh")

    @Test
    fun theFourVersionsRunOnEveryPush() {
        listOf("android-29;", "android-31;", "android-34;", "android-37").forEach {
            assertTrue("tests.yml has no emulator for $it", tests.contains("system-images;$it"))
        }
        assertTrue(tests.contains(".github/emulator/smoke.sh app/build/outputs/apk/debug/app-debug.apk"))
        assertTrue("a change to the script or any workflow must start a run", tests.contains("'.github/**'"))
    }

    @Test
    fun theEmulatorsRunOnlyForAReleaseOrByHand() {
        val job = tests.substringAfter("\n  emulator:")
        assertTrue(job.contains("workflow_dispatch"))
        assertTrue(job.contains("\"${'$'}BRANCH\" != \"development\" ] && [ \"${'$'}BRANCH\" != \"main\""))
        assertTrue(job.contains("git/ref/tags/${'$'}TAG"))
    }

    @Test
    fun ciFailsOnACallNewerThanAndroid10() {
        assertTrue(tests.contains(":app:lintDebug :mms:lintDebug"))
        listOf("app", "mms").forEach {
            val gradle = File(root, "$it/build.gradle.kts").readText()
            assertTrue("$it must run NewApi", gradle.contains("checkOnly += \"NewApi\""))
        }
    }

    @Test
    fun aStuckEmulatorFailsFastWithItsLog() {
        val job = tests.substringAfter("\n  emulator:")
        // cmdline-tools/latest on the runner is too old for current images.
        assertTrue(job.contains("grep -v /latest/ | sort -V | tail -1"))
        assertTrue(job.contains("export ANDROID_AVD_HOME=\"${'$'}HOME/.android/avd\""))
        assertTrue(job.contains("timeout 180 adb wait-for-device"))
        assertTrue(job.contains("tail -80 \"${'$'}RUNNER_TEMP/emulator.log\""))
        assertTrue(job.contains("timeout-minutes: 30"))
    }

    @Test
    fun lintRunsWithTheTestsAndItsDownloadsAreRetried() {
        assertTrue(tests.contains(":app:testDebugUnitTest :mms:testDebugUnitTest :app:lintDebug :mms:lintDebug"))
        assertTrue(tests.contains(":mms:dependencies --configuration androidLintTool"))
    }

    @Test
    fun theSdkLicencesAreNotPrintedIntoEveryLog() {
        val release = File(root, ".github/workflows/release.yml").readText()
        listOf(tests, release).forEach { workflow ->
            val setups = Regex("android-actions/setup-android@").findAll(workflow).count()
            val quiet = Regex("log-accepted-android-sdk-licenses: false").findAll(workflow).count()
            assertTrue(setups > 0 && setups == quiet)
        }
    }

    @Test
    fun theSmokeTestReceivesAnSmsAsTheDefaultApp() {
        assertTrue(smoke.canExecute())
        val script = smoke.readText()
        assertTrue(script.contains("add-role-holder android.app.role.SMS"))
        // "cmd role get-role-holders" is Android 13+; dumpsys works on 10 and 12 too.
        assertTrue(!script.contains("get-role-holders"))
        assertTrue(script.contains("adb shell dumpsys role"))
        // Older images refuse the role right after boot: it is asked for again.
        assertTrue(script.contains("for _ in ${'$'}(seq 1 20); do\n  adb shell cmd role add-role-holder"))
        assertTrue(script.contains("adb emu sms send"))
        assertTrue(script.contains("FROM messages WHERE body="))
        assertTrue(script.contains("logcat -d -b crash"))
    }

    @Test
    fun aCommitThatPassedOnAnAndroidVersionIsNotTestedThereAgain() {
        val job = tests.substringAfter("\n  emulator:")
        // A pre-release moved on to main keeps its SHA: no second emulator run.
        assertTrue(job.contains("head_sha=${'$'}GITHUB_SHA&status=success"))
        assertTrue(job.contains("select(.name == \"Smoke test on Android ${'$'}{{ matrix.android }}\" and .conclusion == \"success\")"))
    }

    @Test
    fun aVersionTheBranchDoesNotReleaseSkipsTheEmulators() {
        val job = tests.substringAfter("\n  emulator:")
        assertTrue(job.contains("[ \"${'$'}BRANCH\" = development ] && [[ \"${'$'}NAME\" != *-* ]]"))
        assertTrue(job.contains("[ \"${'$'}BRANCH\" = main ] && [[ \"${'$'}NAME\" == *-* ]]"))
    }

    @Test
    fun theEmulatorBootsWhileTheAppBuilds() {
        val job = tests.substringAfter("\n  emulator:")
        assertTrue(job.indexOf("name: Start the emulator") < job.indexOf("name: Build the debug app"))
        assertTrue(job.indexOf("name: Build the debug app") < job.indexOf("name: Wait for the emulator"))
        assertTrue(job.contains("cache-read-only: true"))
    }

    @Test
    fun repoFilesTheTestsReadAreTestInputs() {
        val gradle = File(root, "app/build.gradle.kts").readText()
        assertTrue(gradle.contains("withPropertyName(\"repoFilesReadByTests\")"))
        listOf("fileTree(\".github\")", "fileTree(\"docs\")", "\"README.md\"").forEach {
            assertTrue("test inputs miss $it", gradle.contains(it))
        }
    }
}
