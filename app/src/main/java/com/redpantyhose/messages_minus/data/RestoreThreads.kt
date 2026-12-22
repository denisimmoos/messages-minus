package com.redpantyhose.messages_minus.data

/**
 * The chat on this phone that a chat from a backup belongs to.
 *
 * A group matches only a group with exactly the same people, and a private
 * chat only a private one: they share an address, so matching by address alone
 * put a group's messages into its first member's chat.
 */
object RestoreThreads {

    data class Thread(val id: Long, val address: String, val members: List<String>)

    fun match(
        live: List<Thread>,
        address: String,
        members: List<String>,
        canonical: (String) -> String,
        samePerson: (String, String) -> Boolean
    ): Thread? {
        if (members.size > 1) {
            val people = members.mapTo(HashSet(), canonical)
            return live.firstOrNull { it.members.size > 1 && it.members.mapTo(HashSet(), canonical) == people }
        }
        val private = live.filter { it.members.size <= 1 }
        return private.firstOrNull { it.address == address }
            ?: private.firstOrNull { address.isNotBlank() && samePerson(it.address, address) }
    }
}
