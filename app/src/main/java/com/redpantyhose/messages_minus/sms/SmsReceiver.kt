package com.redpantyhose.messages_minus.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.redpantyhose.messages_minus.data.SpamArrival
import com.redpantyhose.messages_minus.data.MessageBody
import com.redpantyhose.messages_minus.data.ReactionFallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The subscription an incoming broadcast arrived on, read from the four
 * extras platforms variously carry it under. First positive value wins;
 * 0 and negatives mean "absent" (subscription ids are positive), so the
 * result is either a real id or -1 for the system default.
 */
internal object SubscriptionIdExtractor {
    val KEYS: List<String> = listOf(
        "subscription",
        "android.telephony.extra.SUBSCRIPTION_INDEX",
        "phone",
        "simId"
    )

    fun firstPositive(candidates: List<Int>): Int =
        candidates.firstOrNull { it > 0 } ?: -1

    fun fromIntent(intent: Intent): Int =
        firstPositive(KEYS.map { intent.getIntExtra(it, -1) })
}

/**
 * Groups the PDUs of one broadcast into messages. Segments of one long SMS
 * share the sender and (to the minute) the service-centre timestamp, while
 * two separate texts from the same sender in one broadcast usually fall in
 * different buckets — grouping by address alone merged those into one
 * message with the bodies concatenated.
 */
internal object IncomingGrouping {
    const val BUCKET_MS = 60_000L

    fun bucket(timestampMillis: Long): Long = Math.floorDiv(timestampMillis, BUCKET_MS)

    fun key(address: String, timestampMillis: Long): Pair<String, Long> =
        address to bucket(timestampMillis)
}

/** Stores incoming SMS into the local database and posts a notification. */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION &&
            intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val pendingResult = goAsync()
        val wakeLock = ReceiverWakeLock.acquire(context, "sms-incoming")
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                processIncoming(context, intent)
            } catch (t: Throwable) {
                Log.w("SmsReceiver", "incoming SMS failed", t)
            } finally {
                wakeLock.safeRelease()
                pendingResult.finish()
            }
        }
    }

    private suspend fun processIncoming(context: Context, intent: Intent) {
        val repo = (context.applicationContext as com.redpantyhose.messages_minus.MessagesApplication).repository

        // As default handler the framework expects US to persist the SMS into the
        // system provider; check both sources of truth since getDefaultSmsPackage
        // can lag behind an updated role.
        val roleManager = context.getSystemService(android.app.role.RoleManager::class.java)
        val isDefaultHandler = Telephony.Sms.getDefaultSmsPackage(context) == context.packageName ||
            roleManager?.isRoleHeld(android.app.role.RoleManager.ROLE_SMS) == true

        // A long SMS arrives as one broadcast holding every multipart PDU;
        // segments of the same sender must be joined or each shows up as its
        // own message + notification. Malformed PDUs (no address or no body)
        // are dropped by mapNotNull and counted, never force-unwrapped.
        val rawMsgs = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        val total = rawMsgs?.size ?: 0
        val msgs = rawMsgs?.mapNotNull { msg ->
            val address = msg.originatingAddress?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val body = msg.messageBody?.takeIf { it.isNotEmpty() }
                ?: return@mapNotNull null
            Triple(address, body, msg.timestampMillis)
        }.orEmpty()
        val dropped = total - msgs.size
        if (dropped > 0) {
            Log.w("SmsReceiver", "dropped $dropped malformed PDU(s) of $total")
        }
        val subId: Int = SubscriptionIdExtractor.fromIntent(intent)
        for ((_, group) in msgs.groupBy { IncomingGrouping.key(it.first, it.third) }) {
            val address = group.first().first
            val body = MessageBody.inbound(group.joinToString("") { it.second })
            val sentAt = group.first().third
            // One text failing must not cost it its notification (#21): the
            // user is told about it even when storing or filing it broke.
            try {
                deliverOne(context, repo, isDefaultHandler, address, body, sentAt, subId)
            } catch (t: Throwable) {
                Log.e("SmsReceiver", "incoming SMS could not be filed; notifying anyway", t)
                runCatching { NotificationHelper.show(context, address, body, subId = subId) }
                    .onFailure { Log.e("SmsReceiver", "fallback notification failed", it) }
            }
        }
    }

    private suspend fun deliverOne(
        context: Context,
        repo: com.redpantyhose.messages_minus.data.Repository,
        isDefaultHandler: Boolean,
        address: String,
        body: String,
        sentAt: Long,
        subId: Int
    ) {
            // A sender marked as spam with "drop": never stored anywhere.
            val route = SpamArrival.route(isMe = false, mode = repo.spamModeFor(address))
            if (route == SpamArrival.Route.DROP) { repo.dropSpamArrival(address); return }

            // A reaction sent by another of our devices arrives as text (#188):
            // apply it to the referenced message instead of storing a bubble.
            ReactionFallback.parse(body)?.let { reaction ->
                val applied = repo.applyIncomingReaction(
                    address, reaction.emoji, reaction.snippet, reaction.added
                )
                if (applied) return
            }

            // As default handler every kept text goes into Android's SMS store
            // first, spam included (#19), so another app, a reinstall or a
            // restore still finds it.
            val inForeground = ForegroundTracker.isAppInForeground
            val threadOpen = ForegroundTracker.isConversationOpen(address)
            val sysId = if (isDefaultHandler) {
                ProviderInsert.insertWithRetry {
                    context.contentResolver.insert(
                        Telephony.Sms.Inbox.CONTENT_URI,
                        ProviderInsert.inboxValues(address, body, sentAt, subId, seen = threadOpen)
                    )?.also(com.redpantyhose.messages_minus.data.ProviderSelfWrites::note)?.lastPathSegment?.toLongOrNull()
                }
            } else 0L

            // Kept in the Spam folder, with no notification and no sound.
            if (route == SpamArrival.Route.KEEP_BLOCKED) {
                repo.receiveSpamMessage(address, body, sysId = sysId, subId = subId)
                return
            }

            // A thread the user is already looking at is read on arrival: the
            // badge must not climb for a message that is visible on screen, and
            // the notification is redundant with the open chat.
            val counts = NotificationPolicy.countsAsUnread(inForeground, threadOpen)
            val convoId = repo.receiveMessage(address, body, sysId, subId, markUnread = counts)
            if (NotificationPolicy.skipForOpenThread(inForeground, threadOpen)) return
            // Posted on the chat the message was just filed into, not on a fresh
            // lookup of the sender: a group started from that chat carries the
            // same number, and resolving it again posted the group's record for
            // a private text (#524).
            NotificationHelper.show(context, address, body, conversationId = convoId, subId = subId)
    }
}
