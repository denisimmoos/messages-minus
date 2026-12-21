package com.redpantyhose.messages_minus.data

/**
 * Archive → Messages groups the single archived messages (by Auto-cleanup or
 * by hand) into one thread per sender, the way the inbox groups a chat.
 */
object CleanedThreads {

    /** One sender's cleaned-up messages; [latest] is the one shown in the row. */
    data class Thread(
        val conversationId: Long,
        val address: String,
        val name: String,
        val count: Int,
        val latest: TrashedMessage
    )

    /** One row per conversation, the most recently sent message first. */
    fun group(messages: List<TrashedMessage>): List<Thread> =
        messages.groupBy { it.conversationId }
            .map { (id, list) ->
                val latest = list.maxWith(compareBy<TrashedMessage> { it.timestamp }.thenBy { it.id })
                Thread(id, latest.address, latest.name, list.size, latest)
            }
            .sortedWith(compareByDescending<Thread> { it.latest.timestamp }.thenByDescending { it.conversationId })

    /** One thread's messages in reading order, oldest first, as a chat shows them. */
    fun messagesOf(messages: List<TrashedMessage>, conversationId: Long): List<TrashedMessage> =
        messages.filter { it.conversationId == conversationId }
            .sortedWith(compareBy<TrashedMessage> { it.timestamp }.thenBy { it.id })
}
