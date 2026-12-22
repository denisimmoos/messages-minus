package com.redpantyhose.messages_minus.data

/**
 * Deleting one attachment of a picture message for good.
 *
 * Every attachment is a row of its own, but they share one MMS in Android's
 * store, which also holds their files. That MMS may only go with the last of
 * them. Until then a deleted row stays behind, empty and out of every list, so
 * that the next sync does not import its attachment again.
 */
internal object MmsParts {
    /** `blocked_reason` of a row that stays behind; every folder skips a row that has one. */
    const val HIDDEN_REASON = "part_deleted"

    data class Row(val id: Long, val sysId: Long, val hidden: Boolean)

    /** [delete] goes together with its MMS, [hide] stays behind. */
    data class Plan(val delete: List<Long>, val hide: List<Long>)

    /** Every row of the MMS that own the message ids in `IN (…)`. */
    const val SIBLINGS_SQL =
        "SELECT id, sys_id, blocked_reason FROM messages WHERE transport='mms' AND sys_id>0 AND sys_id IN " +
            "(SELECT sys_id FROM messages WHERE transport='mms' AND id"

    /** [siblings] are all the rows of the MMS that [doomed] messages belong to. */
    fun plan(doomed: List<Long>, siblings: List<Row>): Plan {
        val going = doomed.toSet()
        val byMms = siblings.distinctBy { it.id }.groupBy { it.sysId }.values
        val (kept, gone) = byMms.partition { rows -> rows.any { it.id !in going && !it.hidden } }
        val hide = kept.flatten().filter { it.id in going }.map { it.id }
        val leftovers = gone.flatten().filter { it.hidden }.map { it.id }
        return Plan(delete = (doomed - hide.toSet() + leftovers).distinct(), hide = hide)
    }
}
