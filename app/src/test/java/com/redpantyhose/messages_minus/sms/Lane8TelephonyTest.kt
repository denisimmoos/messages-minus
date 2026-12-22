package com.redpantyhose.messages_minus.sms

import com.redpantyhose.messages_minus.data.SimCard
import com.redpantyhose.messages_minus.data.SimSelection
import com.redpantyhose.messages_minus.data.SimSwitcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Lane 8 (audit L8-01..L8-15): telephony reliability.
 *
 * The platform callbacks cannot be driven from plain JUnit, so the decisions
 * are pinned here as pure logic — multipart aggregation, the boot
 * reschedule decision, subscription extraction, timestamp grouping, and the
 * transient/permanent result-code split — plus source wiring for the
 * receiver hand-offs themselves. The device side is
 * scripts/test-audit-lane8-telephony.sh.
 */
class Lane8TelephonyTest {

    private fun sim(id: Int, slot: Int) = SimCard(id, slot, null, null, null, null, false)

    // ---- Multipart aggregation (L8-01) ----

    private fun state(expected: Int = 3) =
        MultipartAggregation.State(expectedParts = expected, expectDelivered = true)

    @Test
    fun aMultipartSendStaysPendingUntilEveryPartReports() {
        var s = MultipartAggregation.record(state(), MultipartAggregation.Event.SENT_OK, 0)
        assertEquals(MultipartAggregation.Outcome.PENDING, MultipartAggregation.sentOutcome(s))
        s = MultipartAggregation.record(s, MultipartAggregation.Event.SENT_OK, 1)
        assertEquals(MultipartAggregation.Outcome.PENDING, MultipartAggregation.sentOutcome(s))
        s = MultipartAggregation.record(s, MultipartAggregation.Event.SENT_OK, 2)
        assertEquals(MultipartAggregation.Outcome.ALL_OK, MultipartAggregation.sentOutcome(s))
        assertEquals(3, s.sentOk)
    }

    @Test
    fun aDuplicatePartReportCannotDoubleCountOrFlipTheOutcome() {
        var s = MultipartAggregation.record(state(), MultipartAggregation.Event.SENT_OK, 0)
        s = MultipartAggregation.record(s, MultipartAggregation.Event.SENT_PERMANENT, 0)
        assertEquals(1, s.sentOk)
        assertEquals(0, s.sentPermanent)
    }

    @Test
    fun aPermanentPartFailureFailsTheWholeSend() {
        var s = MultipartAggregation.record(state(), MultipartAggregation.Event.SENT_OK, 0)
        s = MultipartAggregation.record(s, MultipartAggregation.Event.SENT_PERMANENT, 1)
        s = MultipartAggregation.record(s, MultipartAggregation.Event.SENT_OK, 2)
        assertEquals(
            MultipartAggregation.Outcome.PERMANENT_FAILURE,
            MultipartAggregation.sentOutcome(s)
        )
    }

    @Test
    fun transientOnlyAndMixedSentOutcomesAreDistinguished() {
        var t = MultipartAggregation.record(state(2), MultipartAggregation.Event.SENT_TRANSIENT, 0)
        t = MultipartAggregation.record(t, MultipartAggregation.Event.SENT_TRANSIENT, 1)
        assertEquals(MultipartAggregation.Outcome.TRANSIENT_FAILURE, MultipartAggregation.sentOutcome(t))

        var m = MultipartAggregation.record(state(2), MultipartAggregation.Event.SENT_OK, 0)
        m = MultipartAggregation.record(m, MultipartAggregation.Event.SENT_TRANSIENT, 1)
        assertEquals(MultipartAggregation.Outcome.MIXED_FAILURE, MultipartAggregation.sentOutcome(m))
    }

    @Test
    fun deliveredReportsAggregateSeparatelyFromSentReports() {
        var s = MultipartAggregation.record(state(2), MultipartAggregation.Event.SENT_OK, 0)
        s = MultipartAggregation.record(s, MultipartAggregation.Event.SENT_OK, 1)
        assertEquals(MultipartAggregation.Outcome.ALL_OK, MultipartAggregation.sentOutcome(s))
        assertEquals(
            MultipartAggregation.Outcome.PENDING,
            MultipartAggregation.deliveredOutcome(s)
        )
        s = MultipartAggregation.record(s, MultipartAggregation.Event.DELIVERED_OK, 0)
        s = MultipartAggregation.record(s, MultipartAggregation.Event.DELIVERED_OK, 1)
        assertEquals(
            MultipartAggregation.Outcome.ALL_OK,
            MultipartAggregation.deliveredOutcome(s)
        )
    }

    @Test
    fun outOfRangePartsAreIgnored() {
        val s = MultipartAggregation.record(state(2), MultipartAggregation.Event.SENT_OK, 5)
        assertEquals(0, s.sentOk)
        assertEquals(MultipartAggregation.Outcome.PENDING, MultipartAggregation.sentOutcome(s))
    }

    @Test
    fun everyPartAndKindGetsAUniqueRequestCodeAndDataUri() {
        val codes = mutableSetOf<Int>()
        val uris = mutableSetOf<String>()
        for (part in 0..5) {
            for (delivered in listOf(false, true)) {
                codes.add(MultipartAggregation.requestCode(42L, part, delivered))
                uris.add(MultipartAggregation.partDataUri(42L, "+15551230000", part, delivered))
            }
        }
        assertEquals(12, codes.size)
        assertEquals(12, uris.size)
        assertTrue(
            MultipartAggregation.requestCode(42L, 0, false) !=
                MultipartAggregation.requestCode(43L, 0, false)
        )
        // A group text reuses one message id per recipient; the persisted
        // counters must not collide across destinations.
        assertTrue(
            SmsPendingSends.keyFor(42L, "+15551230000") !=
                SmsPendingSends.keyFor(42L, "+15551230001")
        )
        assertEquals(
            SmsPendingSends.keyFor(42L, "+15551230000"),
            SmsPendingSends.keyFor(42L, "+15551230000")
        )
    }

    // ---- Boot reschedule decision (L8-04) ----

    @Test
    fun pastDueRowsSendNowAndFutureRowsRearm() {
        assertEquals(
            ScheduledMessageSender.RescheduleAction.SEND_NOW,
            ScheduledMessageSender.rescheduleAction(999L, 1_000L)
        )
        assertEquals(
            ScheduledMessageSender.RescheduleAction.SEND_NOW,
            ScheduledMessageSender.rescheduleAction(1_000L, 1_000L)
        )
        assertEquals(
            ScheduledMessageSender.RescheduleAction.SCHEDULE_FUTURE,
            ScheduledMessageSender.rescheduleAction(1_001L, 1_000L)
        )
    }

    // ---- Subscription extraction (L8-11) ----

    @Test
    fun subscriptionExtractionTakesTheFirstPositiveValueInKeyOrder() {
        assertEquals(
            listOf(
                "subscription",
                "android.telephony.extra.SUBSCRIPTION_INDEX",
                "phone",
                "simId"
            ),
            SubscriptionIdExtractor.KEYS
        )
        assertEquals(7, SubscriptionIdExtractor.firstPositive(listOf(-1, 0, 7, 3)))
        assertEquals(-1, SubscriptionIdExtractor.firstPositive(listOf(-1, 0)))
        assertEquals(-1, SubscriptionIdExtractor.firstPositive(emptyList()))
    }

    // ---- Incoming grouping (L8-12) ----

    @Test
    fun aLongTextStaysOneMessageWhenItsPartsCrossAMinute() {
        val joined = IncomingText.join(
            listOf(
                IncomingText("+15551230000", "Hello ", 59_900L),
                IncomingText("+15551230000", "there", 60_100L)
            )
        )
        assertEquals(IncomingText("+15551230000", "Hello there", 59_900L), joined)
        assertEquals(null, IncomingText.join(emptyList()))
    }

    // ---- Result-code classification and bounded retry (L8-07) ----

    @Test
    fun onlyNoServiceAndRadioOffAreTransient() {
        assertEquals(
            SendRetryPolicy.Classification.SUCCESS,
            SendRetryPolicy.classify(SendRetryPolicy.RESULT_OK)
        )
        assertEquals(
            SendRetryPolicy.Classification.TRANSIENT,
            SendRetryPolicy.classify(SendRetryPolicy.RESULT_ERROR_NO_SERVICE)
        )
        assertEquals(
            SendRetryPolicy.Classification.TRANSIENT,
            SendRetryPolicy.classify(SendRetryPolicy.RESULT_ERROR_RADIO_OFF)
        )
        for (code in listOf(0, 1, 3, 5, 6, 72)) {
            assertEquals(
                "code $code must be permanent",
                SendRetryPolicy.Classification.PERMANENT,
                SendRetryPolicy.classify(code)
            )
        }
    }

    @Test
    fun retriesAreBoundedAndBackOff() {
        assertTrue(SendRetryPolicy.shouldRetry(0))
        assertTrue(SendRetryPolicy.shouldRetry(SendRetryPolicy.MAX_RETRIES - 1))
        assertFalse(SendRetryPolicy.shouldRetry(SendRetryPolicy.MAX_RETRIES))
        assertFalse(SendRetryPolicy.shouldRetry(-1))
        assertEquals(1L, SendRetryPolicy.delayMinutes(0))
        assertEquals(2L, SendRetryPolicy.delayMinutes(1))
        assertEquals(4L, SendRetryPolicy.delayMinutes(2))
        assertEquals(15L, SendRetryPolicy.delayMinutes(10))
    }

    private fun settled(event: MultipartAggregation.Event) =
        MultipartAggregation.record(MultipartAggregation.State(1, expectDelivered = true), event, 0)

    @Test
    fun aGroupTextSettlesOnlyOnceEveryMemberReported() {
        val waiting = MultipartAggregation.State(1)
        val ok = settled(MultipartAggregation.Event.SENT_OK)
        val noService = settled(MultipartAggregation.Event.SENT_TRANSIENT)
        val refused = settled(MultipartAggregation.Event.SENT_PERMANENT)
        assertEquals(MultipartAggregation.Outcome.PENDING, SendSettlement.sent(listOf(ok, waiting)))
        assertEquals(MultipartAggregation.Outcome.PENDING, SendSettlement.sent(listOf(refused, waiting)))
        assertEquals(MultipartAggregation.Outcome.ALL_OK, SendSettlement.sent(listOf(ok, ok)))
        assertEquals(
            "nobody got it, so sending again duplicates nothing",
            MultipartAggregation.Outcome.TRANSIENT_FAILURE, SendSettlement.sent(listOf(noService, noService))
        )
        assertEquals(
            "one member already has it",
            MultipartAggregation.Outcome.MIXED_FAILURE, SendSettlement.sent(listOf(ok, noService))
        )
        assertEquals(MultipartAggregation.Outcome.MIXED_FAILURE, SendSettlement.sent(listOf(ok, refused)))
    }

    @Test
    fun aGroupTextIsDeliveredOnlyWhenEveryoneHasIt() {
        val waiting = settled(MultipartAggregation.Event.SENT_OK)
        val delivered = settled(MultipartAggregation.Event.DELIVERED_OK)
        val failed = settled(MultipartAggregation.Event.DELIVERED_PERMANENT)
        assertEquals(MultipartAggregation.Outcome.PENDING, SendSettlement.delivered(listOf(delivered, waiting)))
        assertEquals(MultipartAggregation.Outcome.ALL_OK, SendSettlement.delivered(listOf(delivered, delivered)))
        assertEquals(
            MultipartAggregation.Outcome.PERMANENT_FAILURE, SendSettlement.delivered(listOf(failed, waiting))
        )
    }

    @Test
    fun membersOfAGroupDoNotShareAStatusCallback() {
        assertTrue(
            MultipartAggregation.partDataUri(42L, "+15551230000", 0, false) !=
                MultipartAggregation.partDataUri(42L, "+15551230001", 0, false)
        )
    }

    @Test
    fun aNewAttemptDropsTheOldEntriesAndThoseNeverAnswered() {
        val day = 24 * 60 * 60_000L
        val started = mapOf("m4:+1" to 10 * day, "m42:+1" to 10 * day, "m7:+1" to day)
        assertEquals(setOf("m4:+1", "m7:+1"), SmsPendingSends.staleKeys(started, 4L, now = 10 * day))
    }

    // ---- SIM normalization (L8-02, L8-15) ----

    @Test
    fun nonPositiveSubscriptionIdsNormalizeToTheDefault() {
        assertEquals(-1, SimSelection.normalize(0))
        assertEquals(-1, SimSelection.normalize(-5))
        assertEquals(3, SimSelection.normalize(3))
        assertEquals(-1, SmsSender.normalizeSubscriptionId(0))
        assertEquals(7, SmsSender.normalizeSubscriptionId(7))
        val sims = listOf(sim(1, 0))
        assertEquals(-1, SimSelection.effective(0, sims))
        assertEquals(sim(1, 0), SimSwitcher.next(0, sims))
        assertEquals(0, SimSwitcher.selectedIndex(0, sims))
    }

    // ---- Receiver wiring ----

    @Test
    fun multipartSendsBuildOnePendingIntentPerPart() {
        val sms = src("sms/SmsSupport.kt")
        assertTrue(sms.contains("ArrayList<PendingIntent>(parts.size)"))
        assertTrue(sms.contains("SmsStatusReceiver.EXTRA_EXPECTED_PARTS"))
        assertTrue(sms.contains("SmsStatusReceiver.EXTRA_PART_INDEX"))
        assertTrue(
            "every recipient is registered before the first hand-off",
            sms.indexOf("SmsPendingSends.begin(") in 0 until sms.indexOf("destinations.map { send(")
        )
        assertFalse("the single shared sent PendingIntent is gone", sms.contains("ArrayList(listOf(sent))"))
    }

    @Test
    fun scheduledSendsSurfaceRefusedHandOffsAndBootReschedules() {
        val sender = src("sms/ScheduledMessageSender.kt")
        assertTrue(sender.contains("ConversationSender.sendText("))
        assertTrue(src("sms/ConversationSender.kt").contains("NotificationHelper.showSendFailed(context, conversation.address, conversationId)"))
        assertTrue(sender.contains("fun rescheduleAll(context: Context)"))
        assertTrue(sender.contains("RescheduleAction.SEND_NOW ->"))
        val boot = src("sms/BootReceiver.kt")
        assertTrue(boot.contains("ScheduledMessageSender.rescheduleAll(context)"))
        // reschedule first, then reconcile the cards against what remains
        assertTrue(
            boot.indexOf("rescheduleAll") < boot.indexOf("ScheduledNotifications.sync")
        )
    }

    @Test
    fun quickReplyValidatesTheSimAndNeverWritesTheSentBoxEarly() {
        val quick = src("sms/QuickReplyReceiver.kt")
        assertTrue(quick.contains("SimSelection.effectiveForContext"))
        assertTrue(quick.contains("ConversationSender.sendText("))
        assertFalse(
            "the pre-confirmation system write is deleted; SmsStatusReceiver.sent() owns it",
            quick.contains("repo.writeSentToSystem(")
        )
    }

    @Test
    fun statusHandlingCatchesThrowableClassifiesAndArmsTheBoundedRecheck() {
        val status = src("sms/SmsStatusReceiver.kt")
        assertTrue(status.contains("finishInBackground("))
        assertTrue(src("sms/ReceiverWork.kt").contains("catch (t: Throwable)"))
        assertTrue(status.contains("SendRetryPolicy.classify(resultCode)"))
        assertTrue(status.contains("SendSettlement.sent(recorded.all)"))
        assertTrue(status.contains("SendRecheckScheduler.start(context, messageId)"))
        val worker = src("sms/SendRecheckWorker.kt")
        assertTrue(worker.contains("NetworkType.NOT_REQUIRED"))
        assertTrue(worker.contains("SendRetryPolicy.shouldRetry(attempt)"))
        assertTrue(worker.contains("class SendRecheckWorker"))
    }

    @Test
    fun markReadAndWakeLockSurviveTheReceiverWindow() {
        assertTrue(src("sms/MarkReadReceiver.kt").contains("finishInBackground("))
        val work = src("sms/ReceiverWork.kt")
        assertTrue(work.contains("goAsync()"))
        val cleanup = work.substringAfter("} finally {")
        assertTrue(cleanup.contains("wakeLock.safeRelease()"))
        assertTrue(cleanup.contains("pendingResult.finish()"))
        assertTrue(src("sms/ReceiverWakeLock.kt").contains("Chunk note"))
    }

    @Test
    fun incomingReceiversShareExtractionAndSafeGrouping() {
        val mms = src("sms/MmsReceiver.kt")
        assertTrue(mms.contains("SubscriptionIdExtractor.fromIntent(intent)"))
        assertFalse(mms.contains("getIntExtra(\"subscription\""))
        val smsRecv = src("sms/SmsReceiver.kt")
        assertTrue(smsRecv.contains("SubscriptionIdExtractor.fromIntent(intent)"))
        assertTrue(smsRecv.contains("IncomingText.join(parts)"))
        assertTrue(smsRecv.contains("mapNotNull"))
        assertTrue(smsRecv.contains("dropped"))
        assertFalse("no force-unwrap of PDU fields", smsRecv.contains("!!"))
    }

    private fun src(path: String): String {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .firstOrNull { File(it, "app/src/main").isDirectory }
            ?: error("repository root not found")
        return File(root, "app/src/main/java/com/redpantyhose/messages_minus/$path").readText()
    }
}
