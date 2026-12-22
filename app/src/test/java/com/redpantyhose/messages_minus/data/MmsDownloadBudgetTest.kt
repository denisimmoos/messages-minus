package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The download budget (#613): three failing attempts is a budget, not a cooldown.
 *
 * The bug was that nothing remembered how hard a message had already been
 * tried, so every launch handed it three more attempts and the "Downloading
 * message" notice came back with them. These pin the decisions that make the
 * budget finite, and the one property that made the loop possible: it has to
 * survive the process.
 */
class MmsDownloadBudgetTest {

    /** A stand-in for SharedPreferences; a new store over the same backing text is a relaunch. */
    private var backing: String? = null

    private fun store() = MmsDownloadBudget(read = { backing }, write = { backing = it })

    private val key = "content://mms/3"

    @Test
    fun anUntriedRowHasItsWholeBudget() {
        val budget = store()
        assertEquals(0, budget.attempts(key))
        assertFalse(budget.spent(key))
    }

    @Test
    fun attemptsAreCountedOneByOne() {
        val budget = store()
        assertEquals(1, budget.recordAttempt(key, now = 10L))
        assertEquals(2, budget.recordAttempt(key, now = 20L))
        assertEquals(2, budget.attempts(key))
    }

    @Test
    fun theBudgetIsSpentExactlyAtTheLimit() {
        val budget = store()
        repeat(MmsRetry.MAX_AUTO_ATTEMPTS - 1) { budget.recordAttempt(key) }
        assertFalse("the last attempt of a budget must still be allowed", budget.spent(key))
        budget.recordAttempt(key)
        assertTrue("past the budget the row must not be requested again", budget.spent(key))
    }

    @Test
    fun aSpentBudgetSurvivesTheProcessThatSpentIt() {
        repeat(MmsRetry.MAX_AUTO_ATTEMPTS) { store().recordAttempt(key) }
        // A fresh store over the same storage is what the next launch sees. The
        // old code kept this in a map, so a relaunch reset the count and the
        // same message was retried three more times on every unlock (#613).
        assertTrue(store().spent(key))
        assertEquals(MmsRetry.MAX_AUTO_ATTEMPTS, store().attempts(key))
    }

    @Test
    fun givingUpIsRecordedBeforeTheBudgetRunsOut() {
        val budget = store()
        budget.recordAttempt(key)
        budget.fail(key)
        assertTrue("a permanent failure ends the row without spending the budget", budget.spent(key))
        assertTrue("and the count it took is still what is reported", store().spent(key))
    }

    @Test
    fun givingUpIsRecordedOnce() {
        val budget = store()
        budget.recordAttempt(key)
        assertTrue("the first give-up is the one that reports", budget.fail(key))
        assertFalse("a repeated completion must not report the same failure again", budget.fail(key))
        assertTrue(budget.spent(key))
    }

    @Test
    fun aRefundedAttemptDoesNotCostTheBudget() {
        val budget = store()
        budget.recordAttempt(key)
        budget.refund(key)
        assertEquals(0, budget.attempts(key))
        assertFalse(budget.spent(key))
    }

    @Test
    fun aRefundCannotGoBelowZero() {
        val budget = store()
        budget.recordAttempt(key)
        budget.refund(key)
        budget.refund(key)
        assertEquals(0, budget.attempts(key))
    }

    @Test
    fun theLastFailureIsRememberedSoTheReportCanNameIt() {
        val budget = store()
        budget.recordAttempt(key)
        budget.recordFailure(key, resultCode = 4, httpStatus = 504)
        budget.fail(key)

        val spend = store().state(key)
        assertEquals(4, spend?.resultCode)
        assertEquals(504, spend?.httpStatus)
        assertTrue("giving up must not erase what went wrong", store().spent(key))
    }

    @Test
    fun aSuccessForgetsTheFailureWithTheBudget() {
        val budget = store()
        budget.recordAttempt(key)
        budget.recordFailure(key, resultCode = 4, httpStatus = 504)
        budget.clear(key)
        assertEquals(null, store().state(key))
    }

    @Test
    fun clearingForgetsARowSoTheNextDownloadStartsOver() {
        val budget = store()
        repeat(MmsRetry.MAX_AUTO_ATTEMPTS) { budget.recordAttempt(key) }
        budget.fail(key)
        budget.clear(key)
        assertEquals(0, store().attempts(key))
        assertFalse("a success or a user retry must re-arm the row", store().spent(key))
    }

    @Test
    fun pruningForgetsRowsThatAreNoLongerAnnounced() {
        val budget = store()
        budget.recordAttempt(key)
        budget.recordAttempt("content://mms/9")
        budget.prune(listOf(key))
        assertEquals(1, store().attempts(key))
        assertEquals(0, store().attempts("content://mms/9"))
    }

    @Test
    fun pruningKeepsAGivenUpRowThatIsStillAnnounced() {
        val budget = store()
        repeat(MmsRetry.MAX_AUTO_ATTEMPTS) { budget.recordAttempt(key) }
        budget.fail(key)
        budget.prune(listOf(key))
        assertTrue("the sweep must not re-arm a row it gave up on", store().spent(key))
    }

    @Test
    fun theStoreIsCappedAndKeepsTheNewestRows() {
        val budget = store()
        val rows = (1..MmsDownloadBudget.MAX_ENTRIES + 5).map { "content://mms/$it" }
        rows.forEachIndexed { index, row -> budget.recordAttempt(row, now = index.toLong()) }
        budget.prune(rows)
        assertEquals(MmsDownloadBudget.MAX_ENTRIES, MmsDownloadBudget.decode(backing).size)
        assertEquals(
            "the newest rows are the ones a sweep can still act on",
            1,
            budget.attempts(rows.last())
        )
        assertEquals(0, budget.attempts(rows.first()))
    }

    @Test
    fun anUnreadableStoreDecodesToAnEmptyBudgetRatherThanCrashing() {
        backing = "{not json"
        assertEquals(0, store().attempts(key))
        assertFalse(store().spent(key))
    }

    @Test
    fun theEncodingRoundTripsEveryField() {
        val rows = mapOf(
            key to MmsDownloadSpend(attempts = 2, lastAt = 1_700_000_000_000L, failed = true, requestedAt = 7L, asked = true, dismissed = true),
        )
        assertEquals(rows, MmsDownloadBudget.decode(MmsDownloadBudget.encode(rows)).toMap())
    }

    @Test
    fun aRequestIsInFlightUntilItIsAnsweredOrTimesOut() {
        assertFalse(store().inFlight(key, now = 10L, timeoutMs = 100L))
        store().recordAttempt(key, now = 10L)
        assertTrue("a relaunch must still see it", store().inFlight(key, now = 50L, timeoutMs = 100L))
        assertFalse(store().inFlight(key, now = 110L, timeoutMs = 100L))
        assertFalse("a clock set back must not block for ever", store().inFlight(key, now = 5L, timeoutMs = 100L))
    }

    @Test
    fun everyAnswerEndsTheFlight() {
        val answers = listOf<(MmsDownloadBudget) -> Unit>(
            { it.recordFailure(key, 5, 0, now = 20L) },
            { it.refund(key) },
            { it.fail(key, now = 20L) },
            { it.clear(key) },
        )
        for (answer in answers) {
            val budget = store()
            repeat(2) { budget.recordAttempt(key, now = 10L) }
            answer(budget)
            assertFalse(budget.inFlight(key, now = 21L, timeoutMs = 100L))
            budget.clear(key)
        }
    }

    @Test
    fun aMessageTheUserAskedForStaysAskedForWhenMobileDataIsOff() {
        val budget = store()
        budget.fail(key)
        budget.rearm(key)
        assertFalse(budget.spent(key))
        budget.recordAttempt(key)
        budget.refund(key)
        assertTrue(store().asked(key))
        assertEquals(0, budget.attempts(key))
    }

    @Test
    fun aSwipedNoticeIsNotReportedAgain() {
        val budget = store()
        budget.fail(key)
        assertTrue(MmsDownloadStatus.shouldReportAgain(budget.state(key)!!))
        budget.dismiss(key)
        assertFalse(MmsDownloadStatus.shouldReportAgain(store().state(key)!!))
        val fromOlderVersion = MmsDownloadBudget.decode("""{"v":1,"rows":[{"k":"$key","n":3,"f":true}]}""")
        assertFalse(MmsDownloadStatus.shouldReportAgain(fromOlderVersion.getValue(key)))
    }

    @Test
    fun downloadsThatFinishTogetherDoNotLoseEachOther() {
        val budget = store()
        val threads = (1..8).map { n ->
            Thread { repeat(20) { budget.recordAttempt("content://mms/$n") } }.apply { start() }
        }
        threads.forEach { it.join() }
        for (n in 1..8) assertEquals(20, budget.attempts("content://mms/$n"))
    }
}
