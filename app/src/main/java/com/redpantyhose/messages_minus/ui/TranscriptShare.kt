package com.redpantyhose.messages_minus.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.ChatTranscript
import com.redpantyhose.messages_minus.data.Message
import com.redpantyhose.messages_minus.hideUrls
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Shares several messages or a whole chat with sender and time (#33). */
internal object TranscriptShare {

    /**
     * Hidden locked messages are left out; links follow the Hide links setting,
     * like Copy. [numberOf] gives a received message's sender address.
     */
    fun text(
        context: Context,
        messages: List<Message>,
        unlockedIds: Set<Long>,
        hideLinks: Boolean,
        numberOf: (Message) -> String,
        senderOf: (Message) -> String
    ): String {
        val me = context.getString(R.string.notif_you)
        val entries = messages
            .filterNot { MessageLockState.isHidden(it.locked, it.id, unlockedIds) }
            .map { m ->
                ChatTranscript.Entry(
                    sender = if (m.isMe) me else senderOf(m),
                    timestamp = m.timestamp,
                    body = if (hideLinks) hideUrls(m.body) else m.body,
                    number = if (m.isMe) null else numberOf(m)
                )
            }
        val format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        return ChatTranscript.format(entries) { format.format(Date(it)) }
    }

    fun share(context: Context, chatName: String, text: String) {
        if (text.isBlank()) return
        val send = if (ChatTranscript.fitsAsText(text)) {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
        } else {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            val file = File(dir, ChatTranscript.fileName(chatName))
            file.writeText(text)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.chat_share)))
    }
}
