package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The sideload APK must always carry the fixed sideload key: Android refuses
 * to install an update signed with a different key. The key comes from a
 * repository secret and must never land in the checkout or in git.
 */
class SideloadWorkflowTest {

    private val root = LocaleCatalog.repoRoot()
    private val workflow = File(root, ".github/workflows/sideload-build.yml").readText()

    @Test
    fun failsWithoutTheKeystoreSecretInsteadOfSigningWithAnotherKey() {
        assertTrue(workflow.contains("Missing repository secret SIDELOAD_KEYSTORE_BASE64"))
        assertFalse(workflow.contains("assembleDebug"))
        assertTrue(workflow.contains("assembleSideload"))
        assertTrue(workflow.contains("-PsideloadKeystore=\"\$RUNNER_TEMP/sideload.keystore\""))
    }

    @Test
    fun keystoreIsWrittenOutsideTheCheckoutAndRemoved() {
        assertTrue(workflow.contains("base64 -d > \"\$RUNNER_TEMP/sideload.keystore\""))
        assertTrue(workflow.contains("rm -f \"\$RUNNER_TEMP/sideload.keystore\""))
    }

    @Test
    fun keystoresAreIgnoredByGit() {
        val ignored = File(root, ".gitignore").readLines().map { it.trim() }
        assertTrue(ignored.contains("*.keystore"))
        assertTrue(ignored.contains("*.jks"))
    }

    @Test
    fun buildsOnPushToDevelopment() {
        assertTrue(Regex("""branches:\s*\[development]""").containsMatchIn(workflow))
    }
}
