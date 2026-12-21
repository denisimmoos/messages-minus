package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.Conversation

/**
 * The conversation-list preview line. The inbox row and both home-screen
 * widgets call this, so the draft / scheduled / "You:" rules cannot drift
 * apart.
 */
object ConversationPreview {
    fun text(
        conversation: Conversation,
        scheduled: String?,
        draftPrefix: String,
        scheduledPrefix: String,
        yourPrefix: String
    ): String {
        val snippet = conversation.snippet
        val preview = when {
            conversation.draft.isNotBlank() -> draftPrefix + conversation.draft
            !scheduled.isNullOrBlank() -> scheduledPrefix + scheduled
            conversation.isMe && snippet.isNotEmpty() -> yourPrefix + snippet
            else -> snippet
        }
        return BidiText.isolateNumberRuns(preview).text
    }
}
