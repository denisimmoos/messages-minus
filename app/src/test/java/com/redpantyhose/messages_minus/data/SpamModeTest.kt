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
    fun removedFeaturesLeaveNoPreferencesBehind() {
        assertEquals(
            setOf("spam_scoring_enabled", "blocked_keywords", "keyword_allowed_senders", "retention_keyword_messages",
                "use_new_ui", "archiving_enabled", "inbox_categories_enabled", "scheduled_messages_enabled", "font_family", "calendar_system", "default_sms_prompt_seen",
                "bubble_back_closes", "forwarding_enabled", "drafts_enabled", "emoji_button_enabled", "emoji_recents",
                "notif_action_delete", "pinch_zoom_enabled",
                "a11y_enabled", "a11y_font_scale", "a11y_bold", "a11y_high_contrast",
                "a11y_reduce_motion", "a11y_large_touch",
                "notifications_enabled", "message_sounds_enabled", "blocking_enabled",
                "send_sound_enabled", "receive_sound_enabled", "notif_action_reply", "notif_action_mark_read",
                "highlight_links", "hide_links", "link_open_warning_enabled",
                "pinned_enabled", "unread_at_top_enabled", "mms_enabled", "show_sim_indicator",
                "suggested_replies_enabled"),
            SettingsStore.RETIRED_KEYS
        )
    }
}
