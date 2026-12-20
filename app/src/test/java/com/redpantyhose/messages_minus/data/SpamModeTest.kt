package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpamModeTest {

    @Test
    fun theDialogStartsOnDeleteAsTheyArrive() {
        assertEquals(SpamMode.DELETE, SpamMode.DEFAULT)
    }

    @Test
    fun storedKeysAreStable() {
        assertEquals("delete", SpamMode.DELETE.key)
        assertEquals("keep", SpamMode.KEEP.key)
        SpamMode.entries.forEach { assertEquals(it, SpamMode.fromKey(it.key)) }
    }

    @Test
    fun aRowFromBeforeModesKeepsItsMessages() {
        // Plain blocks kept their messages in the Blocked folder.
        assertEquals(SpamMode.KEEP, SpamMode.fromKey(null))
        assertEquals(SpamMode.KEEP, SpamMode.fromKey(""))
        assertEquals(SpamMode.KEEP, SpamMode.fromKey("unknown"))
        assertEquals(SpamMode.KEEP, BlockedNumber(number = "+15551230000").mode)
    }

    @Test
    fun routeFollowsTheMode() {
        assertEquals(SpamArrival.Route.DROP, SpamArrival.route(isMe = false, mode = SpamMode.DELETE))
        assertEquals(SpamArrival.Route.KEEP_BLOCKED, SpamArrival.route(isMe = false, mode = SpamMode.KEEP))
        assertEquals(SpamArrival.Route.DELIVER, SpamArrival.route(isMe = false, mode = null))
    }

    @Test
    fun ourOwnMessagesAreNeverFiltered() {
        SpamMode.entries.forEach {
            assertEquals(SpamArrival.Route.DELIVER, SpamArrival.route(isMe = true, mode = it))
        }
    }

    @Test
    fun onlyNewTrafficFromADeleteSenderIsDropped() {
        assertTrue(SpamArrival.shouldDrop(isMe = false, mode = SpamMode.DELETE, alreadyStored = false))
        // A message stored before the mark stays where it is.
        assertFalse(SpamArrival.shouldDrop(isMe = false, mode = SpamMode.DELETE, alreadyStored = true))
        assertFalse(SpamArrival.shouldDrop(isMe = false, mode = SpamMode.KEEP, alreadyStored = false))
        assertFalse(SpamArrival.shouldDrop(isMe = true, mode = SpamMode.DELETE, alreadyStored = false))
        assertFalse(SpamArrival.shouldDrop(isMe = false, mode = null, alreadyStored = false))
    }

    @Test
    fun theAutomaticSpamTabIsGone() {
        assertEquals(listOf("personal", "transactions", "otp"), InboxCategory.entries.map { it.key })
        assertEquals(null, InboxCategory.fromKey("spam"))
    }

    @Test
    fun removedFeaturesLeaveNoPreferencesBehind() {
        assertEquals(
            setOf("spam_scoring_enabled", "blocked_keywords", "keyword_allowed_senders", "retention_keyword_messages",
                "use_new_ui", "archiving_enabled"),
            SettingsStore.RETIRED_KEYS
        )
    }
}
