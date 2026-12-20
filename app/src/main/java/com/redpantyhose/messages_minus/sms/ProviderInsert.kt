package com.redpantyhose.messages_minus.sms

import android.content.ContentValues
import android.provider.Telephony
import android.util.Log

/**
 * Writing a received text into Android's SMS store, as the default SMS app
 * must. Kept apart from the receiver so the values and the retry are testable.
 */
object ProviderInsert {

    /** Attempts made before giving up on one text (#20). */
    const val ATTEMPTS = 2

    /**
     * The row for an incoming text. DATE is when it arrived here and
     * DATE_SENT the network's time stamp, as Android's own app stores them
     * (#22): a sender with a wrong clock must not sort the text into the past.
     * SEEN is set when the chat is open, so no unread badge stays behind.
     */
    fun inboxValues(
        address: String,
        body: String,
        sentAt: Long,
        subId: Int,
        seen: Boolean,
        receivedAt: Long = System.currentTimeMillis()
    ): ContentValues = ContentValues().apply {
        put(Telephony.Sms.ADDRESS, address)
        put(Telephony.Sms.BODY, body)
        put(Telephony.Sms.DATE, receivedAt)
        put(Telephony.Sms.DATE_SENT, sentAt)
        put(Telephony.Sms.READ, 0)
        put(Telephony.Sms.SEEN, if (seen) 1 else 0)
        put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
        put(Telephony.Sms.SUBSCRIPTION_ID, subId)
    }

    /**
     * Runs [insert] up to [ATTEMPTS] times and returns the new row id, or 0
     * when every attempt failed. A failure is logged instead of swallowed
     * (#20); the text is still kept and notified by the app.
     */
    fun insertWithRetry(insert: () -> Long?): Long {
        repeat(ATTEMPTS) { attempt ->
            try {
                val id = insert()
                if (id != null && id > 0) return id
                Log.w(TAG, "SMS store insert returned no row (attempt ${attempt + 1})")
            } catch (e: Exception) {
                Log.w(TAG, "SMS store insert failed (attempt ${attempt + 1})", e)
            }
        }
        Log.e(TAG, "text kept only in the app: the SMS store refused it $ATTEMPTS times")
        return 0L
    }

    private const val TAG = "ProviderInsert"
}
