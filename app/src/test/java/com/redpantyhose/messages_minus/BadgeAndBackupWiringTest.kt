package com.redpantyhose.messages_minus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * #604: the launcher badge only shows what is live in the shade, so unread
 * messages that never got a card — everything a restore brings back, and
 * everything the OS dropped when it emptied the shade — counted for nothing.
 *
 * The fix is wiring: every cold start re-posts the missing cards, and every
 * successful import rebuilds the badge from the database it just wrote. This
 * holds the call sites in place, and holds the version gate in front of the
 * database swap that broke a downgrade.
 */
class BadgeAndBackupWiringTest {

    private val app: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app") }
            .firstOrNull { File(it, "src").isDirectory }
            ?: error("app/src not found")
    }

    private fun src(path: String) = File(app, path).readText()

    private val application by lazy { src("src/main/java/com/redpantyhose/messages_minus/MessagesApplication.kt") }
    private val activity by lazy { src("src/main/java/com/redpantyhose/messages_minus/MainActivity.kt") }
    private val repository by lazy { src("src/main/java/com/redpantyhose/messages_minus/data/Repository.kt") }
    private val support by lazy { src("src/main/java/com/redpantyhose/messages_minus/sms/SmsSupport.kt") }

    @Test
    fun aColdStartRepostsTheCardsTheShadeLost() {
        assertTrue(
            "a thread with unread but no card has to be posted on app start",
            "repostUnread(this@MessagesApplication, onlyMissing = true)" in application
        )
        assertTrue(
            "a first run's provider import is asynchronous; the repost waits for it",
            "initialSyncDone.first { it }" in application
        )
    }

    @Test
    fun channelsAreReconciledBeforeTheColdStartRepost() {
        // Migrating a channel deletes and recreates it, and the platform
        // cancels every live notification on a deleted channel — so the
        // category and per-chat passes have to run before the repost, or the
        // cards the repost just posted are wiped by their own channels (#604).
        val ensure = application.indexOf("ensureChannels(this@MessagesApplication")
        val sync = application.indexOf("syncNotificationChannels(this@MessagesApplication)")
        val repost = application.indexOf("repostUnread(this@MessagesApplication, onlyMissing = true)")
        assertTrue("the category channels are not ensured at launch", ensure >= 0)
        assertTrue(
            "ensureChannels must run before the repost",
            ensure < repost
        )
        assertTrue(
            "syncNotificationChannels must run before the repost",
            sync in 0 until repost
        )
    }

    @Test
    fun theRepostSkipsWhatTheUserAlreadyDealtWith() {
        assertTrue(
            "the decision lives in BadgePolicy, not inline",
            "BadgePolicy.shouldRepost(" in support
        )
        assertTrue(
            "the app-start pass must not re-order cards that are already up",
            "onlyMissing && liveNotification" in src("src/main/java/com/redpantyhose/messages_minus/sms/BadgePolicy.kt")
        )
        assertTrue(
            "the repost has to carry the conversation id, not re-resolve it by address",
            "conversationId = row.conversationId" in support
        )
    }

    @Test
    fun everyImportRebuildsTheBadge() {
        val calls = Regex("syncBadgeAfterImport\\(").findAll(activity).count()
        // One definition plus the one import path (the app's own backup).
        assertEquals("the backup import must rebuild the badge", 2, calls)
        assertTrue(
            "a replace swaps the database, so the shade still holds the old ids",
            "NotificationHelper.cancelAll(app)" in activity
        )
        val starts = Regex("repostUnread\\(\\s*\\w+,\\s*onlyMissing = true\\)").findAll(activity).count()
        assertEquals(1, starts)
    }

    @Test
    fun aFileIsProvenBeforeTheHistoryIsReplaced() {
        val swap = repository.indexOf("putInPlace(tempFile, dbFile)")
        for (step in listOf(
            "BackupSchema.isBackup(relation", "BackupSchema.isIntact(tempFile)",
            "prepareBackup(tempFile)\n", "DatabaseFiles.copy(db.writableDatabase, backupFile)"
        )) {
            assertTrue("$step has to come before the swap", repository.indexOf(step) in 0 until swap)
        }
        assertTrue("a failed swap brings the old file back", repository.indexOf("putInPlace(backupFile, dbFile)") > swap)
    }

    @Test
    fun aRestoredHistoryIsCompleteBeforeItIsSwappedIn() {
        val prepare = repository.substringAfter("private fun prepareBackup(").substringBefore("\n    }")
        val fold = prepare.indexOf("DatabaseFiles.foldJournal(database)")
        for (step in listOf(
            "UPDATE conversations SET deleted_at=0", "DELETE FROM scheduled_messages", "adoptRestoredHistory(database)"
        )) {
            assertTrue("$step has to be in the file that is swapped in", prepare.indexOf(step) in 0 until fold)
        }
    }

    @Test
    fun restoredTextsAreReadAgainForGarbledAccents() {
        assertEquals("a swap and a merge", 2, Regex("mmsTextRepairDone = false").findAll(repository).count())
    }

    @Test
    fun theOnlyCheckpointReadsItsAnswer() {
        assertFalse("a pragma whose row is never read never runs", "wal_checkpoint" in repository)
    }

    @Test
    fun aSwappedDatabaseStartsWithoutTheOldAnswers() {
        val reopen = repository.substringAfter("private fun reopenDatabase() {").substringBefore("\n    }")
        for (reset in listOf("blockedCache.clear()", "storedProviderIdsLinked = false", "hasSenderCleanupRules = null")) {
            assertTrue(reset, reset in reopen)
        }
    }

    @Test
    fun aNewerBackupIsCheckedBeforeTheDatabaseIsSwapped() {
        val gate = repository.indexOf("BackupSchema.read(tempFile)")
        val swap = repository.indexOf("// Backup current DB in case swap fails")
        assertTrue("the version has to be read before the swap", gate in 0 until swap)
        assertTrue(
            "a newer file goes through the row-wise merge instead",
            "!BackupSchema.importsDirectly(backupVersion, DB_VERSION)" in repository
        )
        assertTrue(
            "and a replace from it clears the history inside the merge transaction",
            "mergeDatabase(tempFile, onProgress, clearFirst)" in repository
        )
        assertTrue(
            "the clear must roll back with a failed import",
            "if (clearFirst) {" in repository
        )
    }
}
