package com.redpantyhose.messages_minus.data

/**
 * A single message from Archive or Trash only goes back into a chat that is in
 * the Inbox (#25). While its chat is archived or in Trash, the chat has to be
 * restored first; restoring the chat leaves the messages archived or deleted
 * one by one where they are.
 */
object MessageRestoreGuard {

    enum class Block { NONE, CHAT_ARCHIVED, CHAT_IN_TRASH }

    /** The SQL form of [Block.NONE], on a `messages` row. */
    const val CHAT_ACTIVE_SQL =
        "conversation_id IN (SELECT id FROM conversations WHERE deleted_at=0 AND archived=0)"

    fun blockFor(chatArchived: Boolean, chatTrashed: Boolean): Block = when {
        chatTrashed -> Block.CHAT_IN_TRASH
        chatArchived -> Block.CHAT_ARCHIVED
        else -> Block.NONE
    }

    fun blockFor(message: TrashedMessage): Block = blockFor(message.chatArchived, message.chatTrashed)

    /** A bulk restore is blocked as a whole when any of its chats is inactive;
     *  Trash wins over Archive, since restoring the chat lifts both. */
    fun blockForAll(messages: Collection<TrashedMessage>): Block =
        messages.map { blockFor(it) }.maxByOrNull { it.ordinal } ?: Block.NONE
}

/** A chat's messages that are in Archive or Trash on their own. */
data class HiddenMessageCounts(val archived: Int, val trashed: Int) {
    companion object {
        fun sum(counts: List<HiddenMessageCounts>) =
            HiddenMessageCounts(counts.sumOf { it.archived }, counts.sumOf { it.trashed })
    }
}
