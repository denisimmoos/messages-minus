package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The app targets Android 17 (API 37) and still installs on Android 10
 * (API 29); the MMS library compiles against the same platform.
 */
class SdkLevelsTest {

    private val root: File by lazy { LocaleCatalog.repoRoot() }

    private fun level(module: String, name: String): Int? =
        Regex("""\b$name\s*=\s*(\d+)""").find(File(root, "$module/build.gradle.kts").readText())
            ?.groupValues?.get(1)?.toInt()

    @Test
    fun theAppTargetsAndroid17AndStartsAtAndroid10() {
        assertEquals(37, level("app", "targetSdk"))
        assertEquals(29, level("app", "minSdk"))
    }

    @Test
    fun theTargetIsTheCompiledPlatform() {
        assertEquals(level("app", "compileSdk"), level("app", "targetSdk"))
        assertEquals(level("app", "compileSdk"), level("mms", "compileSdk"))
        assertEquals(level("app", "minSdk"), level("mms", "minSdk"))
    }
}
