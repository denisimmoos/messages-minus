package com.redpantyhose.messages_minus.sms

import com.redpantyhose.messages_minus.data.CopyConfig
import com.redpantyhose.messages_minus.ui.OtpDetector

/**
 * The one-time code a message notification offers to copy.
 *
 * Detection is [OtpDetector]'s, not a second opinion: the app already finds
 * codes there for tap-to-copy, and two patterns that disagree would offer some
 * codes and not others.
 */
object OtpNotificationPolicy {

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
}
