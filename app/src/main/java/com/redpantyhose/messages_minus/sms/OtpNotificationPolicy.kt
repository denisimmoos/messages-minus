package com.redpantyhose.messages_minus.sms

import com.redpantyhose.messages_minus.ui.OtpDetector

/**
 * Whether a message notification has to be treated as carrying a one-time code.
 *
 * Android 16 stops other apps reading codes out of notifications, but only for
 * notifications the app marks. A code that arrives in a text is exactly the
 * case: it is useful on the lock screen and dangerous to a notification
 * listener, so the notification is marked sensitive and its public version is
 * redacted rather than dropped — the app itself still shows the full text.
 *
 * Detection is [OtpDetector]'s, not a second opinion: the app already finds
 * codes there for tap-to-copy, and two patterns that disagree would mark some
 * codes and not others.
 */
object OtpNotificationPolicy {

    /** True when [body] contains something the app would offer to copy as a code. */
    fun carriesCode(body: String): Boolean =
        body.isNotBlank() && OtpDetector.findRanges(body).isNotEmpty()

    /**
     * The code a Copy button on the notification puts on the clipboard: the
     * first one [OtpDetector] finds, without the space or dash that groups it
     * ("482 913" copies as "482913"), or null when the text has none.
     */
    fun codeOf(body: String): String? {
        if (body.isBlank()) return null
        val range = OtpDetector.findRanges(body).minByOrNull { it.first } ?: return null
        return body.substring(range).filter { it.isLetterOrDigit() }.takeIf { it.isNotEmpty() }
    }

    /**
     * The body with every digit replaced, for the public (lock-screen) version.
     *
     * Only the code is redacted, not the sender's wording: "Your code is 482913,
     * do not share it" reads as "Your code is 000000, do not share it", which
     * still tells the reader who it is from and what it is for without giving
     * the code away.
     */
    fun redact(body: String): String {
        if (body.isEmpty()) return body
        return body.map { if (it.isDigit()) '0' else it }.joinToString("")
    }
}
