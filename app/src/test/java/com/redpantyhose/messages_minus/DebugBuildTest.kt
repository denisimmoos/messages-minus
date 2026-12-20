package com.redpantyhose.messages_minus

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The debug build installs next to the real app and is marked as debug, like
 * mighty-calendar-alarms': own app id, "Messages⁻ Debug", orange icon, the
 * commit in its version, and one committed key so each build updates the last.
 */
class DebugBuildTest {

    private val app: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app") }
            .firstOrNull { File(it, "build.gradle.kts").exists() }
            ?: error("app/ not found")
    }

    @Test
    fun debugBuildHasItsOwnIdNameIconAndKey() {
        val gradle = File(app, "build.gradle.kts").readText()
        val debug = gradle.substringAfter("getByName(\"debug\") {").substringBefore("\n        }")
        assertTrue(debug.contains("applicationIdSuffix = \".debug\""))
        assertTrue(debug.contains("versionNameSuffix = \"-debug-\$buildCommit\""))
        assertTrue(debug.contains("manifestPlaceholders[\"appLabel\"] = \"@string/app_label_debug\""))
        assertTrue(debug.contains("signingConfigs.getByName(\"sharedDebug\")"))
        assertTrue(File(app, "debug.keystore").isFile)
        assertTrue(File(app, "src/main/AndroidManifest.xml").readText().contains("android:label=\"\${appLabel}\""))
        assertTrue(File(app, "src/debug/res/values/donottranslate.xml").readText().contains("Messages⁻ Debug"))
        assertTrue(File(app, "src/debug/res/drawable/ic_launcher_background.xml").readText().contains("#FFE53935"))
    }

    @Test
    fun theFileProviderFollowsTheAppIdSoBothAppsInstall() {
        assertTrue(File(app, "src/main/AndroidManifest.xml").readText()
            .contains("android:authorities=\"\${applicationId}.fileprovider\""))
    }
}
