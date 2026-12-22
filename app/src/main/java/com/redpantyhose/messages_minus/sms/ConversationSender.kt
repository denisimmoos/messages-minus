package com.redpantyhose.messages_minus.sms

import android.content.Context
import android.util.Log
import com.redpantyhose.messages_minus.MessagesApplication
import com.redpantyhose.messages_minus.data.AddressIdentity
import com.redpantyhose.messages_minus.data.Conversation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Stores a text and hands it to everyone in its conversation. The composer, a
 * forward, the notification's reply and a scheduled message all send here, so
 * none of them can reach only the first member of a group.
 */
internal object ConversationSender {

    /** Everyone [conversation] goes to, primary recipient first. */
    suspend fun recipients(context: Context, conversation: Conversation): List<String> =
        repository(context).conversationRecipients(conversation.id)
            .filter(AddressIdentity::isReplyable)
            .ifEmpty { listOf(conversation.address) }

    /** False when nothing was sent; the stored row is then marked failed and the user told. */
    suspend fun sendText(
        context: Context,
        conversationId: Long,
        body: String,
        subId: Int,
        onStored: () -> Unit = {}
    ): Boolean {
        val repo = repository(context)
        val conversation = repo.conversationByIdSuspend(conversationId) ?: return false
        if (!AddressIdentity.isReplyable(conversation.address)) return false
        val recipients = recipients(context, conversation)
        // A group text is one message to the whole group. Sent per person, the
        // recipients never see a group and their replies come back private
        // (#448); this is the same rule AOSP, QKSMS and Fossify follow. Where the
        // carrier forbids a group MMS, the per-person SMS below is the fallback.
        val asGroupMms = recipients.size > 1 && SmsSender.groupMmsEnabled(context, subId)
        val stored = (
            if (asGroupMms) repo.sendTextAsMms(conversationId, body, subId)
            else repo.sendText(conversationId, body, subId)
            ) ?: return false
        onStored()
        val handedOff = try {
            // Reading and packing the message takes a moment; the composer calls from the main thread.
            withContext(Dispatchers.IO) {
                if (asGroupMms) {
                    SmsSender.sendMms(context, listOf(stored.id), recipients, emptyList(), subId, body)
                } else {
                    // One stored message sent once per recipient, every one attempted.
                    // A partial send is still a send.
                    SmsSender.sendToEach(
                        context, stored.id, recipients, body, subId, repo.settings.deliveryReportsEnabled
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("ConversationSender", "hand-off failed", e)
            false
        }
        // Accepted by the framework; SmsStatusReceiver confirms sent or failed.
        if (!handedOff) {
            repo.markMessageStatusSuspend(stored.id, "failed")
            NotificationHelper.showSendFailed(context, conversation.address, conversationId)
        }
        return handedOff
    }

    private fun repository(context: Context) =
        (context.applicationContext as MessagesApplication).repository
}
