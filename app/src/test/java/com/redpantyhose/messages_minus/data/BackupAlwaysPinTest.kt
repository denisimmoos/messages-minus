package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** #17: every backup needs the PIN, automatic ones included; old plain backups still import. */
class BackupAlwaysPinTest {

    private fun main(path: String) = File("src/main/$path").readText()
    private fun src(path: String) = main("java/com/redpantyhose/messages_minus/$path")

    @Test
    fun noUnencryptedExportIsLeft() {
        listOf("data/Repository.kt", "MainActivity.kt", "ui/SettingsScreen.kt", "data/PeriodicBackupWorker.kt").forEach {
            assertFalse("$it still exports without a PIN", src(it).contains("backupDatabaseUnencrypted"))
        }
        assertFalse(src("ui/SettingsScreen.kt").contains("pin.isEmpty()"))
        assertFalse(src("ui/SettingsScreen.kt").contains("showRawBackupWarning"))
        assertFalse(main("res/values/strings_settings.xml").contains("unencrypted"))
    }

    @Test
    fun automaticBackupIsEncryptedWithTheStoredPin() {
        val worker = src("data/PeriodicBackupWorker.kt")
        assertTrue(worker.contains("BackupPinVault.load(appContext)"))
        assertTrue(worker.contains("repository.backupDatabaseAutomatic(appContext, pin)"))
        val repo = src("data/Repository.kt")
        val auto = repo.substringAfter("fun backupDatabaseAutomatic(").substringBefore("\n    }\n")
        assertTrue(auto.contains("BackupCrypto.encryptWithPin"))
        assertTrue(auto.contains("BackupCrypto.isValidPin(pin)"))
        assertTrue(src("ui/SettingsScreen.kt").contains("BackupPinVault.store(context, pin)"))
    }

    @Test
    fun oldPlainBackupsStillImport() {
        assertTrue(src("data/Repository.kt").contains("BackupFormat.RAW"))
    }

    @Test
    fun rotationPrunesOnlyAutomaticBackups() {
        val names = listOf(
            "messages_auto_3000.enc", "messages_auto_1000.enc", "messages_auto_2000.enc",
            "messages_auto_4000.enc", "messages_auto_500.enc",
            "messages_backup_100.enc", "messages_backup_200.db", "unrelated.txt"
        )
        assertEquals(
            listOf("messages_auto_1000.enc", "messages_auto_500.enc"),
            PeriodicBackupRotation.filesToPrune(names).sorted()
        )
        assertFalse(PeriodicBackupRotation.isAutomaticBackupName("messages_backup_1.enc"))
        assertFalse(PeriodicBackupRotation.isAutomaticBackupName("messages_auto_1.db"))
    }
}
