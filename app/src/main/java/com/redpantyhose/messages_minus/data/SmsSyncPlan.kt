package com.redpantyhose.messages_minus.data

import android.provider.Telephony

/** Which provider SMS rows a sync has to read in full. */
object SmsSyncPlan {

    /** Rows per `_id IN (...)` query, well under SQLite's bound-argument limit. */
    const val CHUNK = 500

    /** Drafts and the outbox are not messages yet; everything else is imported. */
    fun imports(type: Int): Boolean =
        type != Telephony.Sms.MESSAGE_TYPE_DRAFT && type != Telephony.Sms.MESSAGE_TYPE_OUTBOX

    /** Provider ids not stored locally, in provider order and without repeats. */
    fun missing(providerIds: List<Long>, stored: Set<Long>): List<Long> =
        providerIds.asSequence().filter { it !in stored }.distinct().toList()
}
