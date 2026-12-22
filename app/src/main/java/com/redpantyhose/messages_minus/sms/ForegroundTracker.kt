package com.redpantyhose.messages_minus.sms

import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight foreground + open-conversation tracker that the SMS layer reads
 * before posting a notification or playing a sound. The chat screen updates
 * these on enter/leave so that an incoming SMS while the user is reading that
 * exact thread doesn't fire a redundant system notification.
 *
 * More than one chat can be on screen at once since a bubble hosts its own
 * activity next to the full-screen one, so open conversations are counted
 * rather than held in a single slot: closing the bubble must not tell the SMS
 * layer that the chat still visible in the app window is gone.
 *
 * Chats are known by id: a group and a private chat can share a number, and
 * reading one must not silence the other.
 *
 * The open chats are in-memory only. They used to be restored from
 * SharedPreferences on startup, which let a stale address from an older build
 * suppress notifications for that sender forever; the value now only ever
 * comes from a chat that is genuinely on screen.
 */
internal object ForegroundTracker {
    private val openChats = ConcurrentHashMap<Long, Int>()
    @Volatile private var foreground: Boolean = false

    val isAppInForeground: Boolean get() = foreground

    fun isConversationOpen(conversationId: Long?): Boolean =
        conversationId != null && openChats.containsKey(conversationId)

    fun setAppForeground(value: Boolean) { foreground = value }

    fun openConversation(conversationId: Long?) {
        if (conversationId == null) return
        openChats.merge(conversationId, 1, Int::plus)
    }

    fun closeConversation(conversationId: Long?) {
        if (conversationId == null) return
        openChats.compute(conversationId) { _, count ->
            when {
                count == null -> null
                count <= 1 -> null
                else -> count - 1
            }
        }
    }

    /** Test seam: forget every window's registration. */
    internal fun reset() {
        openChats.clear()
        foreground = false
    }
}
