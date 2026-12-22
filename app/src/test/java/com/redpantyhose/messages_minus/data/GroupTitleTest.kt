package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Test

class GroupTitleTest {
    private val names = mapOf("+1" to "Anna", "+2" to "Ben")
    private fun of(current: String, custom: Boolean, vararg members: String) =
        GroupTitle.of(current, custom, members.toList()) { names[it] ?: it }

    @Test
    fun anAutomaticNameFollowsItsMembers() {
        assertEquals("Anna, Ben", of("Anna, Ben, +3", false, "+1", "+2"))
        assertEquals("Anna, Ben, +3", of("", false, "+1", "+2", "+3"))
    }

    @Test
    fun aTypedNameStays() {
        assertEquals("Hiking", of("Hiking", true, "+1", "+2"))
    }

    @Test
    fun theLastMemberLeavesAPrivateChat() {
        assertEquals("", of("Hiking", true, "+1"))
    }
}
