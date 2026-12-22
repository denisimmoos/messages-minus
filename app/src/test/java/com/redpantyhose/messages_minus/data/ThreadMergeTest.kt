package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Folding one person's chats never touches a group or a chat in Trash. */
class ThreadMergeTest {
    private val number = "+41791234567"
    private fun chat(id: Long, address: String = number, trashed: Boolean = false, group: Boolean = false) =
        ThreadMerge.Chat(id, address, trashed, group)

    private fun folds(vararg chats: ThreadMerge.Chat) =
        ThreadMerge.plan(chats.toList()) { number }.filter { it.folded.isNotEmpty() }

    @Test
    fun twoSpellingsOfOneNumberBecomeOneChat() {
        val fold = folds(chat(1, "079 123 45 67"), chat(2)).single()
        assertEquals(2L, fold.keep.id)
        assertEquals(listOf(1L), fold.folded.map { it.id })
    }

    @Test
    fun aGroupStaysApartFromItsFirstMembersChat() {
        assertTrue(folds(chat(1), chat(2, group = true)).isEmpty())
        assertTrue(folds(chat(1, group = true), chat(2, group = true)).isEmpty())
    }

    @Test
    fun anActiveChatIsNotPulledIntoTrash() {
        assertTrue(folds(chat(1, trashed = true), chat(2)).isEmpty())
    }

    @Test
    fun aSenderWithoutANumberIsLeftAlone() {
        assertTrue(ThreadMerge.plan(listOf(chat(1, "BANK"), chat(2, "BANK"))) { null }.isEmpty())
    }
}
