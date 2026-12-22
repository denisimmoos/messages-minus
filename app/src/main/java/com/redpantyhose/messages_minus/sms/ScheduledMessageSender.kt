package com.redpantyhose.messages_minus.sms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.redpantyhose.messages_minus.MessagesApplication
import com.redpantyhose.messages_minus.data.ScheduledMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Sends a queued message when its alarm fires, and answers the two actions the
 * schedule's ongoing card offers (#475): send it now, or drop it.
 */
class ScheduledMessageSender : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1)
        val pendingResult = goAsync()
        val wakeLock = ReceiverWakeLock.acquire(context, "scheduled-send")
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as MessagesApplication
                val repo = app.repository
                when (intent.action) {
                    ACTION_CANCEL -> {
                        cancel(context, id)
                        repo.deleteScheduledMessage(id)
                        ScheduledNotifications.cancel(context, id)
                    }
                    // The alarm, or Send now on the card. The row is read back
                    // because its text or time may have been edited since. A row
                    // already taken (sent at boot, sent from its card,
                    // cancelled) is not sent again.
                    ACTION_SEND, ACTION_SEND_NOW -> {
                        val row = repo.scheduledMessageById(id)
                        if (row != null && repo.claimScheduledMessage(id)) send(context, row)
                        else ScheduledNotifications.cancel(context, id)
                    }
                }
            } catch (e: Throwable) {
                Log.w(TAG, "scheduled send failed", e)
            } finally {
                wakeLock.safeRelease()
                pendingResult.finish()
            }
        }
    }

    private suspend fun send(context: Context, row: ScheduledMessage) {
        try {
            dispatch(context, row)
        } finally {
            ScheduledNotifications.cancel(context, row.id)
        }
    }

    enum class RescheduleAction { SEND_NOW, SCHEDULE_FUTURE }

    companion object {
        private const val TAG = "ScheduledSend"
        const val EXTRA_ID = "scheduled_id"
        private const val ACTION_SEND = "com.redpantyhose.messages_minus.SCHEDULED_SEND"

        /** The card's two actions. Distinct actions keep their PendingIntents
         *  distinct from the alarm's, which shares the request code. */
        const val ACTION_SEND_NOW = "com.redpantyhose.messages_minus.SCHEDULED_SEND_NOW"
        const val ACTION_CANCEL = "com.redpantyhose.messages_minus.SCHEDULED_CANCEL"

        /** A row whose time passed while the device was off is sent now; a
         *  row still in the future is re-armed. Pure so the boot decision
         *  can be unit-tested without a device. */
        fun rescheduleAction(timestamp: Long, now: Long): RescheduleAction =
            if (timestamp <= now) RescheduleAction.SEND_NOW else RescheduleAction.SCHEDULE_FUTURE

        /**
         * Sends to the chat the message was written in. A group is found by its
         * id, because its address is only its first member's. A 1:1 is found by
         * address, so a chat deleted meanwhile starts afresh, and only ever as
         * a private chat: a group with that person must not get the text.
         */
        internal suspend fun dispatch(context: Context, row: ScheduledMessage): Boolean {
            val repo = (context.applicationContext as MessagesApplication).repository
            val conversationId = row.conversationId.takeIf { repo.isGroup(it) }
                ?: repo.getOrCreateConversation(row.address)
            if (repo.conversationByIdSuspend(conversationId) == null) {
                // The group is in Trash: nothing goes out, but the user is told.
                NotificationHelper.showSendFailed(context, row.address, conversationId)
                return false
            }
            return ConversationSender.sendText(
                context, conversationId, row.body, SmsSender.normalizeSubscriptionId(row.subId)
            )
        }

        /**
         * Re-arms every queued row after a reboot or update (BootReceiver):
         * future rows get a fresh alarm, past-due rows — whose alarm died
         * with the device — are sent now and their schedule entry deleted.
         * A refused past-due hand-off still consumes the entry: [dispatch]
         * has already left a failed message row the user can resend.
         */
        suspend fun rescheduleAll(context: Context) {
            val repo = (context.applicationContext as MessagesApplication).repository
            val now = System.currentTimeMillis()
            repo.scheduledMessagesBlocking().forEach { row ->
                try {
                    when (rescheduleAction(row.timestamp, now)) {
                        RescheduleAction.SEND_NOW -> {
                            if (repo.claimScheduledMessage(row.id)) {
                                dispatch(context, row)
                            }
                            ScheduledNotifications.cancel(context, row.id)
                        }
                        RescheduleAction.SCHEDULE_FUTURE -> schedule(context, row.id, row.timestamp)
                    }
                } catch (e: Throwable) {
                    Log.w(TAG, "reschedule of row ${row.id} failed", e)
                }
            }
        }

        fun schedule(context: Context, id: Long, triggerAtMillis: Long) {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            val pendingIntent = alarmIntent(context, id)
            // setAlarmClock on API 31+ requires SCHEDULE_EXACT_ALARM (the
            // earlier assumption that it did not was wrong - device-verified
            // SecurityException at boot re-arm). When the user has not
            // granted it, fall back to an inexact allow-while-idle alarm
            // rather than failing the schedule outright.
            val canExact = com.redpantyhose.messages_minus.data.PermissionProbe.exactAlarmsAllowed(context)
            if (canExact) {
                val showIntent = Intent(context, com.redpantyhose.messages_minus.MainActivity::class.java)
                showIntent.setPackage(context.packageName)
                showIntent.identifier = "scheduled-alarm-$id"
                val showPi = PendingIntent.getActivity(
                    context, id.toInt(), showIntent,
                    PendingIntent.FLAG_IMMUTABLE
                )
                val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showPi)
                alarmManager.setAlarmClock(info, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent
                )
            }
        }

        fun cancel(context: Context, id: Long) {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            alarmManager.cancel(alarmIntent(context, id))
        }

        /** Carries only the id, so an edit can never leave old text in the alarm. */
        private fun alarmIntent(context: Context, id: Long): PendingIntent {
            val intent = Intent(context, ScheduledMessageSender::class.java)
            intent.setPackage(context.packageName)
            intent.action = ACTION_SEND
            intent.putExtra(EXTRA_ID, id)
            return PendingIntent.getBroadcast(context, id.toInt(), intent, PendingIntent.FLAG_IMMUTABLE)
        }
    }
}
