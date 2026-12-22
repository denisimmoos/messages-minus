package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A backup is written by one build and restored by another.
 *
 * The schema only moves forward: an older file is upgraded in place, a newer one
 * cannot be opened at all. Swapping a newer file in made the live database
 * unopenable — "Can't downgrade database from version 36 to 35" — which is the
 * shape of the "my backup was rejected" reports (#604). The import has to know
 * the direction before it touches anything.
 */
class BackupSchemaTest {

    @Test
    fun anOlderBackupIsUpgradedNotRejected() {
        assertEquals(
            BackupSchema.Relation.OLDER,
            BackupSchema.relation(backupVersion = 33, appVersion = 35)
        )
        assertTrue(
            "v1.0.33's database must still restore into this build",
            BackupSchema.importsDirectly(backupVersion = 33, appVersion = 35)
        )
    }

    @Test
    fun aNewerBackupIsNeverOpenedInPlace() {
        assertEquals(
            BackupSchema.Relation.NEWER,
            BackupSchema.relation(backupVersion = 36, appVersion = 35)
        )
        assertFalse(
            "opening it throws and leaves the app on an unreadable database",
            BackupSchema.importsDirectly(backupVersion = 36, appVersion = 35)
        )
    }

    @Test
    fun theSameSchemaIsUsedDirectly() {
        assertEquals(
            BackupSchema.Relation.SAME,
            BackupSchema.relation(backupVersion = 35, appVersion = 35)
        )
        assertTrue(BackupSchema.importsDirectly(backupVersion = 35, appVersion = 35))
    }

    @Test
    fun aFileWithoutAVersionIsNotABackup() {
        val tables = setOf("conversations", "messages")
        listOf(null, 0, -1).forEach { version ->
            assertFalse("$version", BackupSchema.isBackup(BackupSchema.relation(version, 35), tables))
        }
    }

    @Test
    fun anotherAppsDatabaseIsNotABackup() {
        assertFalse(BackupSchema.isBackup(BackupSchema.Relation.OLDER, setOf("messages", "threads")))
        assertTrue(
            BackupSchema.isBackup(BackupSchema.Relation.OLDER, setOf("conversations", "messages", "android_metadata"))
        )
    }

    @Test
    fun aVeryOldBackupIsMergedBecauseItsUpgradeDropsEveryMessage() {
        assertFalse(BackupSchema.importsDirectly(backupVersion = 25, appVersion = 35))
        assertTrue(BackupSchema.importsDirectly(backupVersion = 26, appVersion = 35))
    }
}
