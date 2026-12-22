package com.redpantyhose.messages_minus.sms

import androidx.annotation.StringRes
import com.redpantyhose.messages_minus.R

/** One line of a grouped notification. */
data class NotificationLine(
    val text: String,
    val timestamp: Long,
    val fromMe: Boolean,
    /** True when the message carries a picture. A picture-only MMS has a blank
     *  body, so without this flag the line would look empty and be dropped. */
    val isImage: Boolean = false,
    /** Where the picture can be read from, when [isImage]. */
    val imageUri: String? = null,
    /** True when the message carries a voice note. Like a picture, a voice MMS
     *  has a blank body and is dropped unless it says what it is. */
    val isAudio: Boolean = false,
    /** True when the message carries a contact card, which is also blank-bodied. */
    val isContact: Boolean = false,
    /** True when the message carries a clip, which is also blank-bodied. */
    val isVideo: Boolean = false,
    /** Who sent it, or blank when the row does not say. */
    val address: String = ""
) {
    /** What a line without text is shown as, or null when there is nothing to show. */
    @get:StringRes
    val mediaLabel: Int?
        get() = when {
            isImage -> R.string.notif_photo
            isVideo -> R.string.chat_media_video
            isAudio -> R.string.notif_voice
            isContact -> R.string.notif_contact
            else -> null
        }
}

/**
 * A grouped notification is rebuilt from scratch on every post, because
 * `notify(id, …)` replaces the record rather than appending to it. So the
 * history has to be re-read and re-added each time, and only the tail is worth
 * carrying: the system renders a handful of lines when expanded, and older ones
 * cost notification size for nothing.
 */
object NotificationHistory {
    const val MAX_LINES = 5

    /** The newest [MAX_LINES], oldest first, which is the order
     *  MessagingStyle expects. Blank text lines are dropped: the system renders an
     *  empty line as an empty row. An attachment's line is kept even when its text
     *  is blank, because the caller gives it a label. */
    fun window(lines: List<NotificationLine>): List<NotificationLine> =
        lines.filter { it.text.isNotBlank() || it.mediaLabel != null }
            .takeLast(MAX_LINES)

    /** How many of their messages to carry. Bounded by what is actually
     *  unread, so a long-conversation read earlier does not repopulate the
     *  notification with old lines. At least one line, because the message that
     *  triggered the post is itself unread and must appear. */
    fun takeCount(unread: Int, maxLines: Int): Int = when {
        unread <= 0 -> 1
        unread >= maxLines -> maxLines
        else -> unread
    }

    /** Whose name a line carries. A 1:1 has one sender; in a group each line has
     *  its own, and null means the row does not say who. */
    fun senderOf(line: NotificationLine, from: String, group: Boolean): String? =
        if (group) line.address.ifBlank { null } else from

    /** What the collapsed notification reads as. */
    fun summary(count: Int, sender: String): String = when (count) {
        0 -> sender
        1 -> sender
        else -> "$count new messages"
    }
}
