package com.redpantyhose.messages_minus.data

/** What the user has asked to be cleaned up automatically. */
enum class RetentionBucket { TRASH, BLOCKED_SENDERS }

/**
 * Retention for everything the app files away. Trash used to be the only
 * covered bucket, so blocked senders accumulated forever.
 *
 * The predicates carry no table alias on purpose: Android's SQLite rejects
 * `DELETE FROM messages m WHERE ...`, and a startup crash here would take the
 * whole purge down. Every column used is unambiguous within its own table.
 */
object RetentionPolicy {
    const val DEFAULT_DAYS = 30
    val DAY_OPTIONS = listOf(7, 30, 90, 365)

    fun normalizedDays(days: Int): Int = if (days in DAY_OPTIONS) days else DEFAULT_DAYS

    /** Trash and Blocked keep things for their own span, because the user
     *  sets each one from the folder it applies to. */
    fun daysFor(bucket: RetentionBucket, trashDays: Int, spamDays: Int): Int =
        normalizedDays(if (bucket == RetentionBucket.TRASH) trashDays else spamDays)

    /** Trashed threads: aged by when they were trashed. */
    const val TRASHED_SQL = "deleted_at>0 AND deleted_at<?"

    /** Single messages moved to Trash inside a chat that stays. */
    const val TRASHED_MESSAGE_SQL = "deleted_at>0 AND blocked_reason='' AND cleanup_archived=0 AND deleted_at<?"

    /** Blocked senders are aged from blocked_at, the moment the number was
     *  blocked, not from their last message. Ageing by activity meant a blocked
     *  sender that kept texting reset its own clock on every delivery and could
     *  never age out, so the folder only ever grew. blocked_at>0 keeps a row
     *  whose block date is unknown out of the purge. A group is never one
     *  person's spam, so it never ages out with them. */
    const val BLOCKED_CONVERSATION_SQL = "blocked=1 AND blocked_at>0 AND blocked_at<? AND id NOT IN " +
        "(SELECT conversation_id FROM conversation_recipients GROUP BY conversation_id HAVING count(*)>1)"

    fun cutoffFor(bucket: RetentionBucket, now: Long, trashDays: Int, spamDays: Int): Long =
        now - daysFor(bucket, trashDays, spamDays) * 24L * 60 * 60 * 1000

    fun sql(bucket: RetentionBucket): String = when (bucket) {
        RetentionBucket.TRASH -> TRASHED_SQL
        RetentionBucket.BLOCKED_SENDERS -> BLOCKED_CONVERSATION_SQL
    }

    /** Empty when auto-delete is off entirely, or when every bucket is off. */
    fun activeBuckets(
        enabled: Boolean,
        trash: Boolean,
        blockedSenders: Boolean
    ): Set<RetentionBucket> {
        if (!enabled) return emptySet()
        val out = mutableSetOf<RetentionBucket>()
        if (trash) out += RetentionBucket.TRASH
        if (blockedSenders) out += RetentionBucket.BLOCKED_SENDERS
        return out
    }
}
