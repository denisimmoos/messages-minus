package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Work the app did in the background more often than needed, and two races:
 * a due scheduled message sent twice after a boot, and a sync request
 * dropped while another sync ran.
 */
class BackgroundWorkTest {

    private val main: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus") }
            .first { it.isDirectory }
    }

    private fun src(path: String) = File(main, path).readText()
    private val repo by lazy { src("data/Repository.kt") }

    @Test
    fun aSyncThatChangesNothingDoesNotRedrawTheWidgets() {
        val setter = src("data/SettingsStore.kt").substringAfter("var firstImportDone: Boolean").substringBefore("var participantsMigrated")
        assertTrue(setter.contains("if (v == firstImportDone) return"))
    }

    @Test
    fun onlyTheFirstImportCountsTheProvider() {
        assertTrue(repo.contains("val total = if (!initial) 0 else try {"))
    }

    @Test
    fun aSyncRequestDuringASyncRunsAfterIt() {
        val sync = repo.substringAfter("fun syncFromSystem() {").substringBefore("\n    }\n")
        assertTrue(sync.contains("if (syncRunning) { syncAgain = true; return }"))
        assertTrue(sync.contains("if (again) syncFromSystem()"))
    }

    @Test
    fun theCleanupAlarmIsSetOnlyWhenItsTimeMoves() {
        val pass = repo.substringAfter("private fun applySenderCleanupBlocking(").substringBefore("private var armedCleanupAt")
        assertTrue(pass.contains("if (nextDue != armedCleanupAt || nextDue?.let { it <= now } == true) {"))
        assertTrue(pass.contains("armedCleanupAt = nextDue"))
    }

    @Test
    fun aDueScheduledMessageIsClaimedBeforeItIsSent() {
        val sender = src("sms/ScheduledMessageSender.kt")
        assertFalse(sender.contains("deleteScheduledMessage(row.id)\n"))
        assertTrue(sender.contains("if (repo.claimScheduledMessage(row.id)) {\n                                dispatch("))
        assertTrue(sender.contains("if (repo.claimScheduledMessage(id)) send(context, id, address, body, subId)"))
        assertTrue(sender.contains("if (row != null && repo.claimScheduledMessage(row.id)) {"))
        val claim = repo.substringAfter("fun claimScheduledMessage(id: Long): Boolean {").substringBefore("\n    }\n")
        assertTrue(claim.contains("delete(\"scheduled_messages\", \"id=?\", arrayOf(id.toString())) > 0"))
    }

    @Test
    fun theStartupPurgeRunsOnTheDatabaseThreadAndTellsTheLists() {
        val purge = repo.substringAfter("fun purgeRetainedSuspend(").substringBefore("\n    }\n")
        assertTrue(purge.contains(") = runOnIo {"))
        assertTrue(purge.contains("if (purged || stale.isNotEmpty()) notifyChanged()"))
    }

    @Test
    fun theMmsSweepOnResumeLeavesTheMainThread() {
        val activity = src("MainActivity.kt")
        val resume = activity.substringAfter("lifecycleScope.launch(Dispatchers.IO) {").substringBefore("\n        }")
        assertTrue(resume.contains("MmsDownloader.requestPending(app)"))
        assertEquals(1, Regex("""MmsDownloader\.requestPending\(""").findAll(activity).count())
    }
}
