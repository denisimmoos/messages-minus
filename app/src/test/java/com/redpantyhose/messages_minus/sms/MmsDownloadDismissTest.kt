package com.redpantyhose.messages_minus.sms

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A dismissed failure notice must stay dismissed (#613).
 *
 * The notice can be posted again by two things after the user swipes it: a
 * duplicate completion running the give-up path a second time, and a retry that
 * was already scheduled. Both are wiring, so these pin the wiring.
 */
class MmsDownloadDismissTest {

    private val downloader: String by lazy {
        source("app/src/main/java/com/redpantyhose/messages_minus/sms/MmsDownloader.kt")
    }
    private val notice: String by lazy {
        source("app/src/main/java/com/redpantyhose/messages_minus/sms/MmsDownloadNotice.kt")
    }
    private val receiver: String by lazy {
        source("app/src/main/java/com/redpantyhose/messages_minus/sms/MmsDownloadReceiver.kt")
    }

    @Test
    fun theGiveUpPathReportsOnlyOnce() {
        assertTrue(
            "giveUp must ask the budget whether this row was already reported",
            downloader.contains("if (!budget.fail(key))")
        )
    }

    @Test
    fun theFailureNoticeRecordsItsDismissal() {
        val failed = notice.substringAfter("fun fail(context: Context, rowId: Long, large: Boolean")
        assertTrue("a swipe must be delivered to the receiver", failed.contains("setDeleteIntent("))
        assertTrue("and it has to be the dismiss action", failed.contains("ACTION_DISMISS"))
    }

    @Test
    fun theDismissalStopsTheLoop() {
        assertTrue("the receiver must route the swipe", receiver.contains("ACTION_DISMISS"))
        assertTrue(
            "the swipe has to close the row and cancel its retry",
            downloader.contains("fun dismissed(") &&
                downloader.contains("cancelRetry(key)") &&
                downloader.contains("budget(context).dismiss(key)")
        )
        assertTrue(
            "cancelling has to remove the scheduled runnable, not just forget it",
            downloader.contains("handler.removeCallbacks(")
        )
    }

    @Test
    fun aRestartBringsBackOnlyNoticesThatWereNotSwiped() {
        val resume = downloader.substringAfter("fun resumeAfterRestart(").substringBefore("fun dismissed(")
        assertTrue(resume.contains("if (MmsDownloadStatus.shouldReportAgain(spend))"))
        assertTrue(resume.contains("MmsRecheckScheduler.start(context)"))
        val boot = source("app/src/main/java/com/redpantyhose/messages_minus/sms/BootReceiver.kt")
        assertTrue(boot.contains("MmsDownloader.resumeAfterRestart(context)"))
    }

    @Test
    fun aFailedProviderReadDoesNotForgetTheGiveUps() {
        val sweep = downloader.substringAfter("fun requestPending(context: Context)")
        val failedRead = sweep.substringBefore("pending MMS query failed")
        assertFalse(
            "pruning on a failed read deletes every give-up and retries the message",
            failedRead.contains("prune(")
        )
        assertTrue(
            "the sweep must return before pruning when the provider could not be read",
            sweep.substringAfter("pending MMS query failed").substringBefore("budget.prune(")
                .contains("return")
        )
    }

    private fun source(relative: String): String {
        val file = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, relative) }
            .firstOrNull { it.isFile }
            ?: error("$relative not found")
        return file.readText()
    }
}
