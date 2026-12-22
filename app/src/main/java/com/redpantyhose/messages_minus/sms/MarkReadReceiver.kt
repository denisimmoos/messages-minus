package com.redpantyhose.messages_minus.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.redpantyhose.messages_minus.MessagesApplication

class MarkReadReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val address = intent.getStringExtra(EXTRA_ADDRESS) ?: return
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, address.hashCode())

        finishInBackground(context, onError = { Log.w("MarkRead", "mark-read failed", it) }) {
            val app = context.applicationContext as MessagesApplication
            val repo = app.repository
            val convoId = com.redpantyhose.messages_minus.data.NotificationActionExtras.resolveConversationId(
                intent.getLongExtra(EXTRA_CONVERSATION_ID, -1L),
                repo.conversationIdForAddress(address)
            )
            convoId?.let { repo.markReadSuspend(it) }
            NotificationManagerCompat.from(context).cancel(notifId)
        }
    }

    companion object {
        const val ACTION_MARK_READ = "com.redpantyhose.messages_minus.MARK_READ"
        const val EXTRA_ADDRESS = "address"
        const val EXTRA_NOTIF_ID = "notif_id"
        const val EXTRA_CONVERSATION_ID = com.redpantyhose.messages_minus.data.NotificationActionExtras.EXTRA_CONVERSATION_ID
    }
}
