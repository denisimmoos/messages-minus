package com.redpantyhose.messages_minus.sms

import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.redpantyhose.messages_minus.MessagesApplication
import com.redpantyhose.messages_minus.data.Repository
import com.redpantyhose.messages_minus.mms.transport.SystemMmsTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/** Confirms SMS/MMS delivery results and updates the stored message row. */
class SmsStatusReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val messageId = intent.getLongExtra(EXTRA_MESSAGE_ID, -1L)
        val action = intent.action
        // getResultCode() is only valid on the receiver thread; snapshot before goAsync().
        val resultCodeSnapshot = resultCode
        MmsTrace.i(
            "MmsSend",
            "receiver fired action=$action messageId=$messageId code=$resultCodeSnapshot " +
                "trId=${intent.getStringExtra(SystemMmsTransport.EXTRA_TRANSACTION_ID)}"
        )

        val app = context.applicationContext as MessagesApplication
        val repo = app.repository
        val pending = goAsync()
        val wakeLock = ReceiverWakeLock.acquire(context, "sms-status")
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when {
                    action == SystemMmsTransport.ACTION_SEND_SENT -> mms(
                        repo, context, intent, resultCodeSnapshot
                    )
                    action == ACTION_SMS_DELIVERED -> deliveredEvent(
                        repo, context, intent, resultCodeSnapshot
                    )
                    else -> sentEvent(repo, context, intent, resultCodeSnapshot)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "status handling failed action=$action", t)
            } finally {
                wakeLock.safeRelease()
                pending.finish()
            }
        }
    }

    /**
     * MMS result: move the provider outbox row to Sent/Failed and drop the
     * composed PDU file. The app row is updated by status alone — unlike SMS an
     * MMS must never be mirrored into the SMS sent box (#91).
     */
    private suspend fun mms(
        repo: Repository,
        context: Context,
        intent: Intent,
        resultCode: Int
    ) {
        val transactionId = intent.getStringExtra(SystemMmsTransport.EXTRA_TRANSACTION_ID)
        val httpStatus = intent.getIntExtra(android.telephony.SmsManager.EXTRA_MMS_HTTP_STATUS, 0)
        MmsTrace.i("MmsSend", "MMS send finished: code=$resultCode httpStatus=$httpStatus trId=$transactionId")
        // The location is the PDU file's name inside the staging dir; only the
        // name is used, so an extra cannot point outside it.
        intent.getStringExtra(SystemMmsTransport.EXTRA_LOCATION)
            ?.let { File(File(context.cacheDir, "mms-staging"), File(it).name).delete() }
        if (transactionId == null) {
            MmsTrace.w("MmsSend", "MMS result carried no transaction id; row not settled")
            return
        }
        // Classify like the download path does: a send that only failed because
        // there is no data network yet is deferred (row stays in the outbox,
        // app row stays "sending"), not failed permanently.
        val disposition = MmsSender.sendDisposition(resultCode, httpStatus)
        val deferForData = disposition ==
            com.redpantyhose.messages_minus.data.MmsRetry.SendDisposition.RETRY_WAIT_FOR_DATA
        val sent = disposition == com.redpantyhose.messages_minus.data.MmsRetry.SendDisposition.SENT
        if (!deferForData) {
            MmsPendingSends.rowOf(context, transactionId)?.let { row ->
                runCatching {
                    com.redpantyhose.messages_minus.data.ProviderSelfWrites.note(row)
                    context.contentResolver.update(
                        row,
                        ContentValues().apply {
                            put(
                                Telephony.Mms.MESSAGE_BOX,
                                if (sent) Telephony.Mms.MESSAGE_BOX_SENT
                                else Telephony.Mms.MESSAGE_BOX_FAILED
                            )
                        }, null, null
                    )
                }.onFailure { MmsTrace.w("MmsSend", "could not move provider row to its final box", it) }
            } ?: MmsTrace.w("MmsSend", "no provider row for trId=$transactionId")
        }
        val messageId = MmsPendingSends.take(context, transactionId) ?: return
        MmsTrace.i("MmsSend", "MMS result applied id=$messageId disposition=$disposition")
        when {
            sent -> {
                DeferredMms.forget(context, messageId)
                repo.markMessageStatusSuspend(messageId, "sent")
            }
            deferForData -> {
                repo.markMessageStatusSuspend(messageId, "sending")
                DeferredMms.defer(context, messageId)
            }
            else -> {
                DeferredMms.forget(context, messageId)
                fail(repo, context, messageId)
            }
        }
    }

    private fun sentEventFor(resultCode: Int): MultipartAggregation.Event =
        when (SendRetryPolicy.classify(resultCode)) {
            SendRetryPolicy.Classification.SUCCESS -> MultipartAggregation.Event.SENT_OK
            SendRetryPolicy.Classification.TRANSIENT -> MultipartAggregation.Event.SENT_TRANSIENT
            SendRetryPolicy.Classification.PERMANENT -> MultipartAggregation.Event.SENT_PERMANENT
        }

    /** Null while the network is still trying to deliver. */
    private fun deliveredEventFor(intent: Intent, resultCode: Int): MultipartAggregation.Event? =
        when (DeliveryStatus.fromIntent(intent)) {
            DeliveryStatus.Report.DELIVERED -> MultipartAggregation.Event.DELIVERED_OK
            DeliveryStatus.Report.PENDING -> null
            DeliveryStatus.Report.FAILED -> MultipartAggregation.Event.DELIVERED_PERMANENT
            null -> when (SendRetryPolicy.classify(resultCode)) {
                SendRetryPolicy.Classification.SUCCESS -> MultipartAggregation.Event.DELIVERED_OK
                SendRetryPolicy.Classification.TRANSIENT -> MultipartAggregation.Event.DELIVERED_TRANSIENT
                SendRetryPolicy.Classification.PERMANENT -> MultipartAggregation.Event.DELIVERED_PERMANENT
            }
        }

    private fun partExtras(intent: Intent): Pair<Int, Int> =
        intent.getIntExtra(EXTRA_EXPECTED_PARTS, 1).coerceAtLeast(1) to
            intent.getIntExtra(EXTRA_PART_INDEX, 0).coerceAtLeast(0)

    /**
     * One part's sent report. The row settles only when every expected part to
     * every recipient has reported: all-ok sends it, a permanent (or mixed)
     * failure fails it, and a failure where nothing got through and every
     * failure was transient (NO_SERVICE / RADIO_OFF) arms the bounded re-send
     * instead of failing.
     */
    private suspend fun sentEvent(repo: Repository, context: Context, intent: Intent, resultCode: Int) {
        val messageId = intent.getLongExtra(EXTRA_MESSAGE_ID, -1L)
        if (messageId <= 0) return
        val (expected, partIndex) = partExtras(intent)
        val destination = intent.getStringExtra(EXTRA_DEST_ADDRESS).orEmpty()
        val recorded = SmsPendingSends.record(
            context, messageId, destination, sentEventFor(resultCode),
            partIndex, expectedPartsFallback = expected
        )
        if (!recorded.changed) return
        val state = recorded.state
        if (MultipartAggregation.sentOutcome(state) == MultipartAggregation.Outcome.ALL_OK) {
            writeSentCopy(repo, messageId, destination)
        }
        when (SendSettlement.sent(recorded.all)) {
            MultipartAggregation.Outcome.PENDING -> Unit
            MultipartAggregation.Outcome.ALL_OK -> {
                if (!state.expectDelivered) SmsPendingSends.clear(context, messageId)
                SendRecheckScheduler.clear(context, messageId)
                // A quick delivery report can be handled first.
                if (repo.messageByIdSuspend(messageId)?.status != "delivered") {
                    repo.markMessageStatusSuspend(messageId, "sent")
                }
            }
            MultipartAggregation.Outcome.TRANSIENT_FAILURE -> {
                SmsPendingSends.clear(context, messageId)
                if (SendRecheckScheduler.start(context, messageId)) {
                    Log.i(TAG, "transient refusal for $messageId; re-send armed")
                } else {
                    fail(repo, context, messageId)
                }
            }
            MultipartAggregation.Outcome.PERMANENT_FAILURE,
            MultipartAggregation.Outcome.MIXED_FAILURE -> {
                // A group keeps its entries: a later delivery report from one
                // member must not turn the failed message into a delivered one.
                if (recorded.all.size == 1) SmsPendingSends.clear(context, messageId)
                fail(repo, context, messageId)
            }
        }
    }

    /**
     * One part's delivery report. The row is delivered once every recipient has
     * all parts; a permanent delivery failure fails it; a transient one leaves
     * the row "sent" — the message went out, only its report was lost, and
     * re-sending the body would deliver it twice.
     */
    private suspend fun deliveredEvent(
        repo: Repository, context: Context, intent: Intent, resultCode: Int
    ) {
        val messageId = intent.getLongExtra(EXTRA_MESSAGE_ID, -1L)
        if (messageId <= 0) return
        val event = deliveredEventFor(intent, resultCode) ?: return
        val (expected, partIndex) = partExtras(intent)
        val recorded = SmsPendingSends.record(
            context, messageId, intent.getStringExtra(EXTRA_DEST_ADDRESS).orEmpty(), event,
            partIndex, expectedPartsFallback = expected, expectDeliveredFallback = true
        )
        when (SendSettlement.delivered(recorded.all)) {
            MultipartAggregation.Outcome.PENDING -> Unit
            MultipartAggregation.Outcome.ALL_OK -> {
                SmsPendingSends.clear(context, messageId)
                SendRecheckScheduler.clear(context, messageId)
                repo.markMessageStatusSuspend(messageId, "delivered")
            }
            MultipartAggregation.Outcome.PERMANENT_FAILURE -> {
                SmsPendingSends.clear(context, messageId)
                fail(repo, context, messageId)
            }
            MultipartAggregation.Outcome.TRANSIENT_FAILURE,
            MultipartAggregation.Outcome.MIXED_FAILURE -> {
                SmsPendingSends.clear(context, messageId)
                Log.i(TAG, "transient delivery-report loss for $messageId; row stays sent")
            }
        }
    }

    /** Android's Sent box holds one row per recipient, each under that person's number. */
    private suspend fun writeSentCopy(repo: Repository, messageId: Long, destination: String) {
        val msg = repo.messageByIdSuspend(messageId) ?: return
        if (msg.mediaType != "text") return
        val convo = repo.conversationByIdSuspend(msg.conversationId) ?: return
        val address = if (repo.isGroup(convo.id)) destination else convo.address
        repo.writeSentToSystem(messageId, address, msg.body, msg.subId)
    }

    private suspend fun fail(repo: Repository, context: Context, messageId: Long) {
        SendRecheckScheduler.clear(context, messageId)
        repo.markMessageStatusSuspend(messageId, "failed")
        val msg = repo.messageByIdSuspend(messageId) ?: return
        val convo = repo.conversationByIdSuspend(msg.conversationId) ?: return
        NotificationHelper.showSendFailed(context, convo.address, convo.id)
    }

    companion object {
        private const val TAG = "SmsStatus"
        const val ACTION_SMS_SENT = "com.redpantyhose.messages_minus.SMS_SENT"
        const val ACTION_SMS_DELIVERED = "com.redpantyhose.messages_minus.SMS_DELIVERED"
        const val EXTRA_MESSAGE_ID = "mid"
        const val EXTRA_DEST_ADDRESS = "dest_address"
        const val EXTRA_EXPECTED_PARTS = "expected_parts"
        const val EXTRA_PART_INDEX = "part_index"
    }
}
