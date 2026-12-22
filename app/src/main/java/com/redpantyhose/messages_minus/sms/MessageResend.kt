package com.redpantyhose.messages_minus.sms

import android.content.Context
import android.net.Uri
import android.provider.Telephony
import com.redpantyhose.messages_minus.MessagesApplication
import com.redpantyhose.messages_minus.data.AddressIdentity
import com.redpantyhose.messages_minus.data.ForwardPlan
import com.redpantyhose.messages_minus.data.Message
import com.redpantyhose.messages_minus.data.MmsSupport
import com.redpantyhose.messages_minus.data.ProviderSelfWrites
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Sends a stored message again, in the form it first went out in. */
internal object MessageResend {

    enum class Shape { SMS, GROUP_TEXT, MEDIA }

    /**
     * A group text stored as one group MMS goes out as one again, or the others
     * would no longer see a group (#448), unless the SIM can't send it.
     */
    fun shapeOf(message: Message, recipients: Int, groupMms: Boolean): Shape = when {
        ForwardPlan.carriesAttachment(message) -> Shape.MEDIA
        message.transport == MmsSupport.TRANSPORT_MMS && recipients > 1 && groupMms -> Shape.GROUP_TEXT
        else -> Shape.SMS
    }

    /** False when nothing was handed over; the row's status is left to the caller. */
    suspend fun handOff(context: Context, message: Message, subId: Int): Boolean = withContext(Dispatchers.IO) {
        val repo = (context.applicationContext as MessagesApplication).repository
        val conversation = repo.conversationByIdSuspend(message.conversationId) ?: return@withContext false
        if (!AddressIdentity.isReplyable(conversation.address)) return@withContext false
        val recipients = ConversationSender.recipients(context, conversation)
        val shape = shapeOf(message, recipients.size, SmsSender.sendsAsGroupMms(context, recipients.size, subId))
        if (shape == Shape.SMS) {
            if (message.transport == MmsSupport.TRANSPORT_MMS) turnIntoSms(context, message)
            repo.setOutgoingSim(listOf(message.id), subId)
            return@withContext SmsSender.sendToEach(
                context, message.id, recipients, message.body, subId, repo.settings.deliveryReportsEnabled,
                onlyUnreached = true
            )
        }
        // A multi-picture message failed as a whole, so every row goes again (#364).
        val rows = if (shape == Shape.GROUP_TEXT) listOf(message) else {
            repo.messagesOfSameMms(message).filter(ForwardPlan::carriesAttachment).ifEmpty { listOf(message) }
        }
        repo.setOutgoingSim(rows.map { it.id }, subId)
        val attachments = if (shape == Shape.GROUP_TEXT) emptyList() else rows
        val sent = SmsSender.sendMms(
            context, rows.map { it.id }, recipients, attachments.map { Uri.parse(it.mediaUri) }, subId,
            rows.firstOrNull { it.body.isNotBlank() }?.body.orEmpty(),
            attachments.map { MmsSupport.outgoingMime(it.mediaType) }
        )
        if (sent && message.transport == MmsSupport.TRANSPORT_MMS) dropReplacedRow(context, message)
        sent
    }

    suspend fun fail(context: Context, message: Message) {
        val repo = (context.applicationContext as MessagesApplication).repository
        repo.markMessageStatusSuspend(message.id, "failed")
        val conversation = repo.conversationByIdSuspend(message.conversationId) ?: return
        NotificationHelper.showSendFailed(context, conversation.address, conversation.id)
    }

    /** The failed MMS leaves Android's store, and its message waits for the SMS copies instead. */
    private fun turnIntoSms(context: Context, message: Message) {
        val repo = (context.applicationContext as MessagesApplication).repository
        repo.unlinkMmsRow(message.id, message.sysId)
        repo.markSentAsSms(message.id)
        if (message.sysId <= 0) return
        val row = Uri.withAppendedPath(Telephony.Mms.CONTENT_URI, message.sysId.toString())
        runCatching {
            ProviderSelfWrites.note(row)
            context.contentResolver.delete(row, null, null)
        }.onFailure { MmsTrace.w("MmsSend", "could not remove the failed outbox row", it) }
    }

    /** The new attempt has its own row in Android's store; the old one would be a second copy. */
    private suspend fun dropReplacedRow(context: Context, before: Message) {
        val repo = (context.applicationContext as MessagesApplication).repository
        val now = repo.messageByIdSuspend(before.id) ?: return
        if (before.sysId <= 0 || now.sysId <= 0 || now.sysId == before.sysId) return
        val row = Uri.withAppendedPath(Telephony.Mms.CONTENT_URI, before.sysId.toString())
        // The picture is still read from the old row when the new one could not be adopted.
        if (now.mediaUri.isNotBlank() && now.mediaUri == before.mediaUri) return
        runCatching {
            ProviderSelfWrites.note(row)
            context.contentResolver.delete(row, null, null)
            // Android can give the freed number to a new message, which would then look known.
            repo.messagesOfSameMms(now).forEach { repo.unlinkMmsRow(it.id, before.sysId) }
        }.onFailure { MmsTrace.w("MmsSend", "could not remove the replaced outbox row", it) }
    }
}
