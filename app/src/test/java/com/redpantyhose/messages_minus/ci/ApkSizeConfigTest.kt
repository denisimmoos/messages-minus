package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The APK keeps only the app's own languages and stores its code compressed.
 * A new values-<lang> folder must also go into localeFilters, or its strings
 * are dropped from the build.
 */
class ApkSizeConfigTest {

    private val root = LocaleCatalog.repoRoot()
    private val gradle = File(root, "app/build.gradle.kts").readText()

    private fun localeFilters(): Set<String> {
        val block = Regex("""localeFilters \+= listOf\(([^)]*)\)""").find(gradle)
        assertTrue("localeFilters missing from app/build.gradle.kts", block != null)
        return Regex("\"([^\"]+)\"").findAll(block!!.groupValues[1]).map { it.groupValues[1] }.toSet()
    }

    private fun translatedLocales(): Set<String> =
        File(root, "app/src/main/res").listFiles().orEmpty()
            .map { it.name }
            .filter { it.startsWith("values-") }
            .map { it.removePrefix("values-") }
            .filter { Regex("""[a-z]{2,3}(-r[A-Z]{2})?""").matches(it) }
            .toSet()

    @Test
    fun localeFiltersMatchTheTranslatedFoldersPlusEnglish() {
        assertEquals(translatedLocales() + "en", localeFilters())
    }

    @Test
    fun dexIsStoredCompressed() {
        assertTrue(Regex("""dex\.useLegacyPackaging\s*=\s*true""").containsMatchIn(gradle))
    }
}
