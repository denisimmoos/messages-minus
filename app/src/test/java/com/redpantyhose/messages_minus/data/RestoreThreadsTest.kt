package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A chat from a backup lands in the same kind of chat with the same people. */
class RestoreThreadsTest {
    private val private = RestoreThreads.Thread(1, "+1", listOf("+1"))
    private val group = RestoreThreads.Thread(2, "+1", listOf("+1", "+2"))

    private fun match(address: String, vararg members: String) = RestoreThreads.match(
        listOf(group, private), address, members.toList(), canonical = { it.replace("00", "+") },
        samePerson = { a, b -> a.replace("00", "+") == b.replace("00", "+") }
    )

    @Test
    fun aPrivateChatNeverLandsInAGroup() {
        assertEquals(private, match("+1", "+1"))
        assertEquals(private, match("001"))
        assertNull(RestoreThreads.match(listOf(group), "+1", listOf("+1"), { it }, { a, b -> a == b }))
    }

    @Test
    fun aGroupNeedsExactlyTheSamePeople() {
        assertEquals(group, match("+2", "002", "+1"))
        assertNull(match("+1", "+1", "+3"))
        assertNull(match("+1", "+1", "+2", "+3"))
    }

    @Test
    fun aChatWithoutAnAddressMatchesNothing() {
        assertNull(match(""))
    }
}
