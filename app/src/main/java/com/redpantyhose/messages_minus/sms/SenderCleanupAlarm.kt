package com.redpantyhose.messages_minus.sms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.redpantyhose.messages_minus.MessagesApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Wakes the app when the next "delete after a time" message comes due. One
 * alarm covers every sender: each pass re-arms it for the earliest one left.
 */
class SenderCleanupAlarm : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CLEANUP) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                (context.applicationContext as MessagesApplication).repository.applySenderCleanup()
            } catch (t: Throwable) {
                Log.w(TAG, "cleanup pass failed", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_CLEANUP = "com.redpantyhose.messages_minus.SENDER_CLEANUP"
        private const val TAG = "SenderCleanup"
        private const val REQUEST_CODE = 0x5C1EA9

        /** Null cancels: no time rule has anything waiting. */
        fun arm(context: Context, triggerAtMillis: Long?) {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            val intent = Intent(context, SenderCleanupAlarm::class.java)
            intent.setPackage(context.packageName)
            intent.action = ACTION_CLEANUP
            val pendingIntent = PendingIntent.getBroadcast(
                context, REQUEST_CODE, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            if (triggerAtMillis == null) {
                alarmManager.cancel(pendingIntent)
                return
            }
            // Without the exact-alarm grant the platform may hold the alarm for
            // a while in Doze; the message is then cleaned a little late, never
            // early, and never missed.
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                alarmManager.canScheduleExactAlarms()
            try {
                if (canExact) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            } catch (e: SecurityException) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        }
    }
}
