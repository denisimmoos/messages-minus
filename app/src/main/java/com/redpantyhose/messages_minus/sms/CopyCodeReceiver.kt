package com.redpantyhose.messages_minus.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import com.redpantyhose.messages_minus.MessagesApplication
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.SensitiveClipboard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The Copy button on a notification whose text holds a one-time code: puts
 * the code on the clipboard (marked sensitive, so the clipboard preview does
 * not show it), says so, marks the chat read and closes the notification.
 */
class CopyCodeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val code = intent.getStringExtra(EXTRA_CODE)?.takeIf { it.isNotBlank() } ?: return
        val address = intent.getStringExtra(EXTRA_ADDRESS)
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, address?.hashCode() ?: 0)

        SensitiveClipboard.copySensitive(context, context.getString(R.string.notif_code_label), code)
        Toast.makeText(context, R.string.notif_code_copied, Toast.LENGTH_SHORT).show()
        NotificationManagerCompat.from(context).cancel(notifId)

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = (context.applicationContext as MessagesApplication).repository
                val convoId = com.redpantyhose.messages_minus.data.NotificationActionExtras.resolveConversationId(
                    intent.getLongExtra(EXTRA_CONVERSATION_ID, -1L),
                    address?.let { repo.conversationIdForAddress(it) }
                )
                convoId?.let { repo.markReadSuspend(it) }
            } catch (t: Throwable) {
                Log.w("CopyCode", "mark-read after copy failed", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_COPY_CODE = "com.redpantyhose.messages_minus.COPY_CODE"
        const val EXTRA_CODE = "code"
        const val EXTRA_ADDRESS = "address"
        const val EXTRA_NOTIF_ID = "notif_id"
        const val EXTRA_CONVERSATION_ID = com.redpantyhose.messages_minus.data.NotificationActionExtras.EXTRA_CONVERSATION_ID
    }
}
