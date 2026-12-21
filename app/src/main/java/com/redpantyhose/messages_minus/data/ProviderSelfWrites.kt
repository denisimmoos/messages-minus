package com.redpantyhose.messages_minus.data

/**
 * The provider rows this app wrote itself in the last few seconds.
 *
 * Every received or sent text is written to Android's SMS store by this
 * app, and the store then tells every observer, this app included. Each of
 * those used to start a full provider sync for a row the app already has.
 * A change notice for one of these rows is skipped; a notice without a row
 * id (a bulk change by another app) still syncs.
 */
object ProviderSelfWrites {

    /** Long enough for the notice to arrive; short enough that a later edit
     *  of the same row by another app is still seen. */
    const val WINDOW_MS = 10_000L

    private val written = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /**
     * "sms:12" for content://sms/12 and content://sms/inbox/12; null when the
     * uri names no single row.
     */
    fun key(authority: String?, segments: List<String>): String? {
        val id = segments.lastOrNull()?.toLongOrNull()?.takeIf { it > 0 } ?: return null
        val name = authority?.takeIf { it.isNotEmpty() } ?: return null
        return "$name:$id"
    }

    fun note(authority: String?, segments: List<String>, now: Long) {
        val k = key(authority, segments) ?: return
        written.entries.removeIf { now - it.value > WINDOW_MS }
        written[k] = now
    }

    fun isOwn(authority: String?, segments: List<String>, now: Long): Boolean {
        val k = key(authority, segments) ?: return false
        val at = written[k] ?: return false
        return now - at <= WINDOW_MS
    }

    fun note(uri: android.net.Uri?) {
        uri ?: return
        note(uri.authority, uri.pathSegments, android.os.SystemClock.elapsedRealtime())
    }

    fun isOwn(uri: android.net.Uri?): Boolean =
        uri != null && isOwn(uri.authority, uri.pathSegments, android.os.SystemClock.elapsedRealtime())

    internal fun clear() = written.clear()
}
