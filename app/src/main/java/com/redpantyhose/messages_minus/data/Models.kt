package com.redpantyhose.messages_minus.data

data class Conversation(
    val id: Long,
    val address: String,
    val name: String,
    val snippet: String,
    val timestamp: Long,
    val unreadCount: Int,
    val isMe: Boolean,
    val archived: Boolean = false,
    val blocked: Boolean = false,
    val pinned: Boolean = false,
    val draft: String = "",
    val draftDate: Long = 0,
    val deletedAt: Long = 0,
    val display: String = address,
    val deletedReason: String = TrashReason.MANUAL,
    /** Set once a conversation has more than one recipient; blank otherwise. */
    val groupTitle: String = "",
    /**
     * A picture the user chose for a group, as an absolute path inside this
     * app's files directory (#448 follow-up). Blank means the generated
     * initial-based avatar.
     */
    val groupAvatar: String = "",
    /**
     * A group's recipients, in the order their names build [name] — the order
     * `conversation_recipients` was written in. Empty for a 1:1: its avatar is
     * the contact's own photo, not a composite.
     */
    val members: List<String> = emptyList(),
    /** See [ChatMute]: 0 = not muted. */
    val mutedUntil: Long = ChatMute.OFF
) {
    val isGroup: Boolean get() = members.size > 1
}

data class Message(
    val id: Long,
    val conversationId: Long,
    val body: String,
    val timestamp: Long,
    val isMe: Boolean,
    val status: String,
    val mediaType: String = "text",
    val mediaUri: String = "",
    val reactions: Map<String, Int> = emptyMap(),
    val locked: Boolean = false,
    val subId: Int = -1,
    val transport: String = "sms",
    val deliveredAt: Long = 0,
    /** Who sent it. Blank means the conversation's own address. */
    val address: String = "",
    /**
     * The provider MMS this row came from, or 0 for an SMS or a local message.
     *
     * A multi-picture MMS is one provider row stored as one message row per
     * attachment, so the id is what tells the chat that several rows are one
     * message and must share a bubble (#398).
     */
    val sysId: Long = 0
)

/** A number the user marked as spam. [arrivals] counts the messages it has
 *  sent since, whether they were dropped or kept in the Blocked folder. */
data class BlockedNumber(
    val id: Long = 0,
    val number: String,
    val timestamp: Long = System.currentTimeMillis(),
    val mode: SpamMode = SpamMode.KEEP,
    val arrivals: Int = 0
)

/** A manually deleted message kept in Trash (message-level soft delete). */
data class TrashedMessage(
    val id: Long,
    val conversationId: Long,
    val address: String,
    val name: String,
    val body: String,
    val timestamp: Long,
    val deletedAt: Long,
    /** Sent by the user; the cleaned-up thread view draws it on the right. */
    val isMe: Boolean = false,
    /** The message's chat is archived or in Trash itself: it can't be restored alone (#25). */
    val chatArchived: Boolean = false,
    val chatTrashed: Boolean = false,
    /** Name, picture and people of the message's chat when it is a group, as in [Conversation]. */
    val groupTitle: String = "",
    val groupAvatar: String = "",
    val members: List<String> = emptyList()
)

data class ScheduledMessage(
    val id: Long = 0,
    val address: String,
    val body: String,
    val timestamp: Long,
    val conversationId: Long,
    val subId: Int = -1,
    /** Blank for a private chat. */
    val groupTitle: String = ""
)

/**
 * Everything a conversation's notification channel is built from (#339),
 * resolved in one query so the poster and the settings reconciliation can never
 * title or classify a channel differently.
 *
 * [display] is the locale-formatted address and [recipients] the member count;
 * together with [name] they are what [com.redpantyhose.messages_minus.ui.ContactDetails]
 * needs to label the chat and [NotificationCategory] to pick its category.
 */
data class ConversationChannelTarget(
    val conversationId: Long,
    val address: String,
    val name: String,
    val display: String,
    val groupTitle: String,
    val recipients: Int
)
