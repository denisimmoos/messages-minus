package com.redpantyhose.messages_minus.data

/**
 * Which chats are one person's under several spellings of a number, and so
 * belong together.
 *
 * Only active private chats are folded. A group carries its first member's
 * number, so folding by number alone would pour the group into that person's
 * chat, and folding into a chat in Trash would take the active one with it.
 */
object ThreadMerge {

    data class Chat(val id: Long, val address: String, val trashed: Boolean, val group: Boolean)

    /** One number's chats: the one that stays and those folded into it. */
    data class Fold(val number: String, val keep: Chat, val folded: List<Chat>)

    fun plan(chats: List<Chat>, numberOf: (String) -> String?): List<Fold> {
        val out = mutableListOf<Fold>()
        val byNumber = LinkedHashMap<String, MutableList<Chat>>()
        for (chat in chats) {
            val number = numberOf(chat.address) ?: continue
            if (chat.trashed || chat.group) out += Fold(number, chat, emptyList())
            else byNumber.getOrPut(number) { mutableListOf() }.add(chat)
        }
        for ((number, same) in byNumber) {
            val keep = same.firstOrNull { it.address == number } ?: same.minBy { it.id }
            out += Fold(number, keep, same.filter { it.id != keep.id })
        }
        return out
    }
}
