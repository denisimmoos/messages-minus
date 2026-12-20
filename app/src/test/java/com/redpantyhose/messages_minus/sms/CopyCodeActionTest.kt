package com.redpantyhose.messages_minus.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Issue #1: a notification with a one-time code offers to copy it directly. */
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
    fun plainTextHasNoCode() {
        assertNull(OtpNotificationPolicy.codeOf("See you at 7 tonight"))
        assertNull(OtpNotificationPolicy.codeOf(""))
    }

    private fun read(path: String) = File(path).readText()

    @Test
    fun notificationAddsCopyFirstAndNeedsUnlock() {
        val src = read("src/main/java/com/redpantyhose/messages_minus/sms/SmsSupport.kt")
        assertTrue(src.contains("OtpNotificationPolicy.codeOf(text)"))
        assertTrue(src.contains("R.string.notif_action_copy_code, code"))
        assertTrue(src.contains(".setAuthenticationRequired(true)"))
        val copyAt = src.indexOf("builder.addAction(copyCodeAction)")
        assertTrue(copyAt in 0 until src.indexOf("builder.addAction(replyAction)"))
    }

    @Test
    fun receiverCopiesSensitiveMarksReadAndIsPrivate() {
        val src = read("src/main/java/com/redpantyhose/messages_minus/sms/CopyCodeReceiver.kt")
        assertTrue(src.contains("SensitiveClipboard.copySensitive"))
        assertTrue(src.contains("R.string.notif_code_copied"))
        assertTrue(src.contains("markReadSuspend"))
        val manifest = read("src/main/AndroidManifest.xml")
        val entry = manifest.substringAfter("android:name=\".sms.CopyCodeReceiver\"").substringBefore("</receiver>")
        assertTrue(entry.contains("android:exported=\"false\""))
    }
}
