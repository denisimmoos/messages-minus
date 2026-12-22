package com.redpantyhose.messages_minus.sms

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The code a notification offers to copy, and what its lock-screen version may say. */
class OtpNotificationPolicyTest {

    @Test
    fun aMessageWithACodeOffersIt() {
        assertEquals("482913", OtpNotificationPolicy.codeOf("Your one-time code is 482913. Do not share it."))
        assertEquals("482913", OtpNotificationPolicy.codeOf("482913 is your verification code"))
        assertEquals("4821", OtpNotificationPolicy.codeOf("OTP: 4821"))
    }

    @Test
    fun ordinaryMessagesOfferNone() {
        assertNull(OtpNotificationPolicy.codeOf("See you at seven"))
        assertNull(OtpNotificationPolicy.codeOf("On my way, will pick up milk"))
        assertNull(OtpNotificationPolicy.codeOf(""))
        assertNull(OtpNotificationPolicy.codeOf("   "))
    }

    /** Android hides a private card on the lock screen; a public version would show its wording there. */
    @Test
    fun aMessageWithACodeIsHiddenLikeAnyOther() {
        val poster = File("src/main/java/com/redpantyhose/messages_minus/sms/SmsSupport.kt").readText()
        assertTrue(poster.contains(".setVisibility(NotificationCompat.VISIBILITY_PRIVATE)"))
        assertFalse(poster.contains("setPublicVersion"))
    }
}
