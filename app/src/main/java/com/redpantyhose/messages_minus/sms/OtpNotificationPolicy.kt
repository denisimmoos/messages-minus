package com.redpantyhose.messages_minus.sms

import com.redpantyhose.messages_minus.data.CopyConfig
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
    fun carriesCode(body: String, region: String? = null, config: CopyConfig = CopyConfig()): Boolean =
        codeOf(body, region, config) != null

    /**
     * The code the OTP button on the notification puts on the clipboard, or
     * null when the text has none: the one [OtpDetector] ranks first (nearest
     * a keyword), so it is always one the chat underlines (#6). The space or
     * dash that groups a code is dropped ("482 913" copies as "482913").
     */
    fun codeOf(body: String, region: String? = null, config: CopyConfig = CopyConfig()): String? =
        OtpDetector.findRanges(body, region, config).firstOrNull()?.let { range ->
            body.substring(range).filter { it.isLetterOrDigit() }.takeIf { it.isNotEmpty() }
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
