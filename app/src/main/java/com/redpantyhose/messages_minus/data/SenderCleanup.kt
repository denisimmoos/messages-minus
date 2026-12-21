package com.redpantyhose.messages_minus.data

/** How one sender's messages are cleaned up on their own. */
enum class SenderCleanupMode(val key: String) {
    OFF("off"),
    AFTER_TIME("after_time"),
    KEEP_LAST("keep_last");

    companion object {
        fun fromKey(key: String?): SenderCleanupMode = entries.firstOrNull { it.key == key } ?: OFF
    }
}

/** Where a rule puts the messages it cleans up. Archive keeps them out of the
 *  chat but restorable for good; Trash empties itself on its own timer. */
enum class CleanupDestination(val key: String) {
    ARCHIVE("archive"),
    TRASH("trash"),
    DELETE("delete");

    companion object {
        val DEFAULT = ARCHIVE
        fun fromKey(key: String?): CleanupDestination = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

/**
 * A per-conversation cleanup rule. Both numbers are kept whichever mode is
 * active, so switching modes in the dialog does not lose the other value.
 */
data class SenderCleanupRule(
    val mode: SenderCleanupMode = SenderCleanupMode.OFF,
    val minutes: Int = SenderCleanupPolicy.DEFAULT_MINUTES,
    val keepCount: Int = SenderCleanupPolicy.DEFAULT_KEEP,
    val destination: CleanupDestination = CleanupDestination.DEFAULT
) {
    val active: Boolean get() = mode != SenderCleanupMode.OFF
}

/** One live message as the cleanup sees it. */
data class CleanupCandidate(val id: Long, val timestamp: Long)

object SenderCleanupPolicy {
    /** One-to-one chats only. A 1:1 chat may list its single recipient as a
     *  member, so only more than one member makes a group. */
    fun offeredFor(members: List<String>): Boolean = members.size <= 1

    /**
     * A chat whose rule has cleaned up everything, or whose every message the
     * user deleted or archived one by one, is hidden from the list instead of
     * showing as an empty row. It stays the same chat, so the sender's next
     * message lands in it and a rule keeps working. `c` is the conversations
     * row; an empty chat has timestamp 0 (see the snippet refresh).
     */
    const val HIDDEN_WHILE_EMPTY_SQL =
        "(c.timestamp=0 AND COALESCE(c.draft,'')='' " +
            "AND (c.id IN (SELECT conversation_id FROM sender_cleanup) " +
            "OR c.id IN (SELECT conversation_id FROM messages WHERE deleted_at>0)) " +
            "AND c.id NOT IN (SELECT conversation_id FROM scheduled_messages))"

    const val DEFAULT_MINUTES = 15
    const val DEFAULT_KEEP = 15
    const val MAX_DAYS = 365
    const val MINUTES_PER_DAY = 24 * 60
    const val MAX_MINUTES = MAX_DAYS * MINUTES_PER_DAY
    const val MAX_KEEP = 100_000
    private const val MINUTE_MS = 60_000L

    fun normalized(rule: SenderCleanupRule): SenderCleanupRule = rule.copy(
        minutes = rule.minutes.coerceIn(1, MAX_MINUTES),
        keepCount = rule.keepCount.coerceIn(1, MAX_KEEP)
    )

    /** The dialog's two fields as one span; 0 days 0 minutes becomes 1 minute. */
    fun totalMinutes(days: Int, minutes: Int): Int {
        val total = days.coerceIn(0, MAX_DAYS).toLong() * MINUTES_PER_DAY + minutes.coerceAtLeast(0)
        return total.coerceIn(1L, MAX_MINUTES.toLong()).toInt()
    }

    /** [totalMinutes] taken apart again for the dialog's fields. */
    fun split(totalMinutes: Int): Pair<Int, Int> =
        (totalMinutes / MINUTES_PER_DAY) to (totalMinutes % MINUTES_PER_DAY)

    /**
     * Which of a conversation's live messages the rule removes now. Newest
     * first wins a timestamp tie by the higher id, the order the chat shows.
     */
    fun toClean(rule: SenderCleanupRule, messages: List<CleanupCandidate>, now: Long): List<Long> {
        val r = normalized(rule)
        return when (r.mode) {
            SenderCleanupMode.OFF -> emptyList()
            SenderCleanupMode.AFTER_TIME -> {
                val cutoff = now - r.minutes * MINUTE_MS
                messages.filter { it.timestamp <= cutoff }.map { it.id }
            }
            SenderCleanupMode.KEEP_LAST -> messages
                .sortedWith(compareByDescending<CleanupCandidate> { it.timestamp }.thenByDescending { it.id })
                .drop(r.keepCount)
                .map { it.id }
        }
    }

    /**
     * When the next message of a time rule comes due, from the messages left
     * after a pass. Null when nothing is waiting: a count rule only acts when a
     * message arrives or is sent, never on a timer.
     */
    fun nextDueAt(rule: SenderCleanupRule, remaining: List<CleanupCandidate>): Long? {
        val r = normalized(rule)
        if (r.mode != SenderCleanupMode.AFTER_TIME) return null
        val oldest = remaining.minOfOrNull { it.timestamp } ?: return null
        return oldest + r.minutes * MINUTE_MS
    }
}
