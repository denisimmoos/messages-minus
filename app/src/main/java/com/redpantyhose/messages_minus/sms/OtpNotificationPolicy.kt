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
     * The code the OTP button on the notification puts on the clipboard, or
     * null when the text has none. [OtpDetector]'s code wins when it finds one;
     * otherwise any 4 to 8 digit number counts (issue #2: a test text "1234
     * and 123456" offered nothing). The space or dash that groups a code is
     * dropped ("482 913" copies as "482913").
     */
    fun codeOf(body: String): String? {
        if (body.isBlank()) return null
        OtpDetector.findRanges(body).minByOrNull { it.first }?.let { range ->
            body.substring(range).filter { it.isLetterOrDigit() }.takeIf { it.isNotEmpty() }?.let { return it }
        }
        return LOOSE_NUMBER.findAll(body).firstOrNull { m -> isCodeLike(body, m) }
            ?.value?.filter { it.isDigit() }
    }

    /** A standalone number of 4 to 8 digits, or 3+3 / 4+4 grouped by a space or dash. */
    private val LOOSE_NUMBER = Regex("""(?<![\d.,+/:])(\d{3}[ -]\d{3}|\d{4}[ -]\d{4}|\d{4,8})(?![\d.,/:]\d|\d)""")
    private val YEAR = Regex("""(19|20)\d{2}""")
    private val CURRENCY_BEFORE = Regex("""(?i)(chf|fr\.|eur|usd|inr|rs\.?|[€$£₹])\s*$""")
    private val CURRENCY_AFTER = Regex("""(?i)^\s*(chf|fr\.|eur|usd|[€$£₹])""")

    /** Not a year, and not an amount with a currency on either side. */
    private fun isCodeLike(body: String, m: MatchResult): Boolean {
        val digits = m.value.filter { it.isDigit() }
        if (digits.length == 4 && YEAR.matches(digits)) return false
        val before = body.substring(maxOf(0, m.range.first - 5), m.range.first)
        val after = body.substring(m.range.last + 1, minOf(body.length, m.range.last + 6))
        return !CURRENCY_BEFORE.containsMatchIn(before) && !CURRENCY_AFTER.containsMatchIn(after)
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
