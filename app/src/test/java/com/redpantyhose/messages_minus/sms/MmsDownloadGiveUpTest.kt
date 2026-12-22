package com.redpantyhose.messages_minus.sms

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The give-up path for an MMS the carrier will not serve (#613).
 *
 * The bug was structural: the launch sweep handed every announced row a fresh
 * attempt budget, so a message that could never be fetched was requested — and
 * announced in the shade — on every unlock, with no terminal state anywhere.
 * The budget arithmetic is unit-tested in `MmsDownloadBudgetTest`; these pin the
 * wiring that makes it reachable, which is text-shaped because it is the shape
 * that was wrong.
 */
class MmsDownloadGiveUpTest {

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
    fun theSweepDoesNotHandASpentRowAFreshBudget() {
        assertFalse(
            "clearing the attempt count on every sweep is what re-requested a message " +
                "the carrier had already refused, on every launch",
            downloader.contains("attempts.entries.removeAll")
        )
        assertTrue(
            "the sweep must ask the budget which rows are still eligible",
            downloader.contains("budget.spent(")
        )
    }

    @Test
    fun aDownloadThatHasRunOutIsReportedRatherThanRequestedAgain() {
        assertTrue(
            "the attempt count must be the persisted budget, not a map that dies with the process",
            downloader.contains("MmsDownloadBudget.forContext(")
        )
        assertTrue(
            "a finished attempt must be recorded on the budget",
            downloader.contains("budget.recordAttempt(")
        )
        assertTrue(
            "the loop ends with a report, or the user is never told the message is lost",
            downloader.contains("MmsDownloadNotice.fail(")
        )
        assertTrue(
            "a given-up row must be remembered as failed, so later sweeps skip it",
            downloader.contains("budget.fail(")
        )
    }

    @Test
    fun theBudgetIsClearedOnlyOnceTheMessageIsStored() {
        val complete = downloader.substringAfter("fun onComplete(").substringBefore("private fun giveUp(")
        val stored = complete.indexOf("storeRetrieved(context, rowId, subscriptionId)")
        assertTrue(stored in 0 until complete.indexOf("MmsRetry.afterStoring(transfer, stored)"))
        assertTrue(
            "a PDU that never parses must run out of attempts, not reset them",
            stored < complete.indexOf("budget.clear(key)")
        )
    }

    @Test
    fun theFailureNoticeOffersTheOneThingThatRearmsTheRow() {
        assertTrue(
            "the failure notice has to do something when tapped",
            notice.contains("MmsDownloadReceiver.ACTION_RETRY")
        )
        assertTrue(
            "the retry has to clear the budget, or the tap changes nothing",
            downloader.contains("fun retryFailed(") && downloader.contains("budget(context).rearm(key)")
        )
        assertTrue(
            "the receiver has to route the tap to the retry",
            receiver.contains("ACTION_RETRY") && receiver.contains("MmsDownloader.retryFailed(")
        )
    }

    @Test
    fun theFailureNoticeIsNotAnotherOngoingSpinner() {
        val failed = notice.substringAfter("fun fail(context: Context, rowId: Long, large: Boolean")
        assertFalse(
            "a message that will not be fetched must not show an indeterminate progress bar",
            failed.contains("setProgress(")
        )
        assertTrue(
            "an ongoing notice on a message that is not downloading is the loop the report is about",
            failed.contains("setAutoCancel(true)")
        )
    }

    @Test
    fun aRunningTransferKeepsItsFileAndItsNotice() {
        val request = downloader.substringAfter("userInitiated: Boolean = false,\n    ): Boolean {")
            .substringBefore("private fun startTransfer(")
        val running = request.indexOf(".inFlight(")
        assertTrue(running in 0 until request.indexOf("startTransfer(context"))
        assertTrue(running < request.indexOf("MmsDownloadNotice.finish("))
    }

    @Test
    fun aLargeMessageIsReportedOnceAndNotSilentlyLeftBehind() {
        val large = downloader.substringAfter("if (large) {").substringBefore("return false")
        assertTrue(large.contains("budget(context).fail(key)"))
        assertTrue(large.contains("MmsDownloadNotice.fail(context, row.id, large = true)"))
    }

    @Test
    fun onlyAFinalRefusalRemovesTheAnnouncementUnread() {
        val store = downloader.substringAfter("private fun storeRetrieved(").substringBefore("private fun stagingUri(")
        val unreadable = store.substringAfter("if (retrieved == null) {").substringBefore("return true")
        assertTrue(unreadable.contains("isPermanentRetrieveError(parser.retrieveStatus)"))
        val refused = store.substringAfter("status != HeaderField.RETRIEVE_STATUS_OK").substringBefore("store.delete(")
        assertTrue(refused.contains("!HeaderField.isPermanentRetrieveError(status)") && refused.contains("return false"))
        assertTrue(store.indexOf("hasDownloaded(") in 0 until store.indexOf("store.persist("))
    }

    private fun source(relative: String): String {
        val file = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, relative) }
            .firstOrNull { it.isFile }
            ?: error("$relative not found")
        return file.readText()
    }
}
