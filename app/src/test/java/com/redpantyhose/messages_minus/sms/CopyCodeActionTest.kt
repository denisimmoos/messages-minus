package com.redpantyhose.messages_minus.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Issues #1 and #2: OTP and Copy buttons under the message in the pop-up. */
class CopyCodeActionTest {

    @Test
    fun codeIsTheFirstOneFound() {
        assertEquals("482913", OtpNotificationPolicy.codeOf("Your verification code is 482913. Valid for 5 minutes."))
    }

    @Test
    fun groupedCodeCopiesWithoutTheSpace() {
        assertEquals("482913", OtpNotificationPolicy.codeOf("Your OTP: 482 913"))
    }

    @Test
    fun aLoneFourToEightDigitNumberCountsWithoutKeywords() {
        // #6: with two bare numbers there is no telling which is the code.
        assertNull(OtpNotificationPolicy.codeOf("1234 and 123456"))
        assertEquals("1234", OtpNotificationPolicy.codeOf("1234"))
        assertEquals("123456", OtpNotificationPolicy.codeOf("here: 123456"))
        assertEquals("482913", OtpNotificationPolicy.codeOf("try 482-913 please"))
    }

    @Test
    fun yearsAmountsAndShortNumbersAreNotCodes() {
        assertNull(OtpNotificationPolicy.codeOf("Happy 2026!"))
        assertNull(OtpNotificationPolicy.codeOf("You paid CHF 1250 today"))
        assertNull(OtpNotificationPolicy.codeOf("That is 1250 CHF"))
        assertNull(OtpNotificationPolicy.codeOf("Total €3400"))
        assertNull(OtpNotificationPolicy.codeOf("Room 123"))
        assertNull(OtpNotificationPolicy.codeOf("Pay 12.50 or 1,250.00"))
    }

    @Test
    fun plainTextHasNoCode() {
        assertNull(OtpNotificationPolicy.codeOf("See you at 7 tonight"))
        assertNull(OtpNotificationPolicy.codeOf(""))
    }

    private fun read(path: String) = File(path).readText()

    @Test
    fun notificationAddsCopyFirstAndNeedsUnlock() {
        val src = read("src/main/java/com/redpantyhose/messages_minus/sms/SmsSupport.kt")
        assertTrue(src.contains("OtpNotificationPolicy.codeOf(text, PhoneNumberUtils.region(), app.repository.copyConfig())"))
        assertTrue(src.contains("R.string.notif_action_copy_code, code"))
        assertTrue(src.contains(".setAuthenticationRequired(true)"))
        assertTrue(
            "the order comes from NotificationActionPlan, which pins OTP, Copy, Reply",
            src.contains("NotificationActionPlan.Action.COPY_CODE -> copyCodeAction?.let(builder::addAction)") &&
                src.contains("NotificationActionPlan.Action.COPY -> copyMessageAction?.let(builder::addAction)")
        )
        assertTrue(src.contains("copyAction(body, whole = true, label = context.getString(R.string.notif_action_copy)"))
    }

    @Test
    fun receiverCopiesSensitiveMarksReadAndIsPrivate() {
        val src = read("src/main/java/com/redpantyhose/messages_minus/sms/CopyCodeReceiver.kt")
        assertTrue(src.contains("SensitiveClipboard.copySensitive"))
        assertTrue(src.contains("R.string.notif_code_copied"))
        assertTrue(src.contains("R.string.notif_message_copied"))
        assertTrue(src.contains("markReadSuspend"))
        val manifest = read("src/main/AndroidManifest.xml")
        val entry = manifest.substringAfter("android:name=\".sms.CopyCodeReceiver\"").substringBefore("</receiver>")
        assertTrue(entry.contains("android:exported=\"false\""))
    }
}
