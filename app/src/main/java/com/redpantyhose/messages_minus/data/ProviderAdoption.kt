package com.redpantyhose.messages_minus.data

import kotlin.math.abs

/**
 * Finds this phone's own provider row for a message from a backup.
 *
 * A provider id only means something on the phone that issued it. On another
 * phone the same number names a different message or none, and a row that keeps
 * it is pruned as deleted or tied to a stranger's text. So an id is kept only
 * when the row behind it is the same message; otherwise the message is looked
 * up by its content, which finds what an earlier restore already mirrored.
 */
class ProviderAdoption(
    sms: List<Sms>,
    private val mmsDates: Map<Long, Long>
) {
    data class Sms(val id: Long, val date: Long, val isMe: Boolean, val bodyKey: Int)

    /** A message of the backup; [key] is the caller's own handle for it. */
    data class Row(val key: Long, val sysId: Long, val timestamp: Long, val isMe: Boolean, val bodyKey: Int)

    private data class Content(val date: Long, val isMe: Boolean, val bodyKey: Int)

    private val byId = sms.associateBy { it.id }
    private val byContent = sms.groupBy({ Content(it.date, it.isMe, it.bodyKey) }, { it.id })

    private fun ownId(row: Row): Boolean =
        byId[row.sysId]?.let { it.isMe == row.isMe && it.bodyKey == row.bodyKey } == true

    /** The provider id of one SMS, or 0 when this phone doesn't have it. */
    fun sms(row: Row): Long =
        if (ownId(row)) row.sysId
        else byContent[Content(row.timestamp, row.isMe, row.bodyKey)]?.first() ?: 0L

    /** Provider ids for a whole history, each handed out once. */
    fun allSms(rows: List<Row>): Map<Long, Long> {
        val taken = HashSet<Long>()
        val out = HashMap<Long, Long>()
        for (row in rows) if (ownId(row) && taken.add(row.sysId)) out[row.key] = row.sysId
        for (row in rows) {
            if (row.key in out) continue
            val id = byContent[Content(row.timestamp, row.isMe, row.bodyKey)]?.firstOrNull { taken.add(it) }
            if (id != null) out[row.key] = id
        }
        return out
    }

    /**
     * True when the backup was made on this phone. Of the ids that exist here,
     * most name the same message then, and next to none on another phone.
     */
    fun sameStore(rows: List<Row>): Boolean {
        val live = rows.filter { it.sysId in byId }
        return live.isNotEmpty() && live.count(::ownId) * 2 > live.size
    }

    /** The provider id of an MMS row, or 0. Its text says too little, so the
     *  backup's origin or the date has to vouch for the id. */
    fun mms(sysId: Long, timestamp: Long, sameStore: Boolean): Long {
        val date = mmsDates[sysId] ?: return 0L
        return if (sameStore || abs(date - timestamp) < MMS_DATE_SLACK) sysId else 0L
    }

    companion object {
        /** Messages of a backup read to tell which phone it is from. */
        const val ORIGIN_SAMPLE = 5_000

        private const val MMS_DATE_SLACK = 60_000L

        fun bodyKey(body: String): Int = MessageBody.inbound(body).hashCode()

        /** A picture part of a message this phone doesn't have would show
         *  whatever picture carries that number here. */
        fun mediaUri(uri: String, sysId: Long): String =
            if (sysId <= 0 && uri.startsWith("content://mms")) "" else uri
    }
}
