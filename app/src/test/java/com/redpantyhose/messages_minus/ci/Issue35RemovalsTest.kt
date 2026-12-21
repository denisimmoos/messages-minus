package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.data.BackupFormat
import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * #35 removed four things for good. These tests keep them from coming back.
 */
class Issue35RemovalsTest {

    private val root = LocaleCatalog.repoRoot()
    private val main = File(root, "app/src/main/java/com/redpantyhose/messages_minus")
    private fun src(path: String) = File(main, path).readText()
    private fun allMain() = main.walkTopDown().filter { it.extension == "kt" }.map { it.readText() }.joinToString("\n")

    // 1. The LEGACY (Keystore-bound) backup format.

    @Test
    fun aBackupIsPinRawOrUnknown() {
        assertEquals(listOf("PIN", "RAW", "UNKNOWN"), BackupFormat.entries.map { it.name })
    }

    @Test
    fun noKeystoreBackupKeyIsLeft() {
        val crypto = src("data/BackupCrypto.kt")
        assertFalse(crypto.contains("messages_backup_key"))
        assertFalse(crypto.contains("AndroidKeyStore"))
        assertFalse(Regex("""fun decrypt\(""").containsMatchIn(crypto))
    }

    @Test
    fun anUnknownFileIsRefusedWithoutDecrypting() {
        val repo = src("data/Repository.kt")
        assertTrue(repo.contains("BackupFormat.UNKNOWN -> decrypted = false"))
        assertTrue(repo.contains("else -> BackupFormat.UNKNOWN"))
        assertFalse(allMain().contains("BackupFormat.LEGACY"))
    }
}
