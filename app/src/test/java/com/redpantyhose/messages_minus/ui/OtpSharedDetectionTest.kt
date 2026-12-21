package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.sms.OtpNotificationPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** #6: the chat and the pop-up use one detection and always agree. */
class OtpSharedDetectionTest {

    private fun picked(body: String) = OtpDetector.findRanges(body, "CH").map { body.substring(it) }

    @Test
    fun keywordsInOtherLanguagesFindTheCode() {
        assertEquals(listOf("482913"), picked("Ihr Bestätigungscode lautet 482913"))
        assertEquals(listOf("4821"), picked("Ihr Code lautet 4821. Gültig 10 Minuten."))
        assertEquals(listOf("482913"), picked("Votre code de vérification est 482913"))
        assertEquals(listOf("482913"), picked("Il tuo codice è 482913"))
        assertEquals(listOf("482913"), picked("Tu código de verificación es 482913"))
        assertEquals(listOf("482913"), picked("Ваш код подтверждения: 482913"))
        assertEquals(listOf("482913"), picked("您的验证码是482913，5分钟内有效"))
        assertEquals(listOf("482913"), picked("認証コード：482913"))
        assertEquals(listOf("482913"), picked("[Web발신] 인증번호 [482913]"))
    }

    @Test
    fun theCodeNearestTheKeywordWinsOverOtherNumbers() {
        assertEquals("482913", OtpNotificationPolicy.codeOf("Konto 4310: Code 482913", "CH"))
        assertEquals("111222", OtpNotificationPolicy.codeOf("OTP 111222 backup code 333444", "CH"))
    }

    @Test
    fun aLoneNumberIsACode() {
        assertEquals(listOf("1234"), picked("1234"))
        assertEquals(listOf("48291"), picked("Order 48291 shipped"))
    }

    @Test
    fun severalBareNumbersAreNotGuessed() {
        assertEquals(emptyList<String>(), picked("Hello 34343 it is in 4310 Rheinfelden"))
        assertEquals(emptyList<String>(), picked("1234 and 123456"))
    }

    @Test
    fun phoneNumbersNeverCountAsCodes() {
        assertEquals(emptyList<String>(), picked("Call me at 079 123 45 67"))
        assertEquals(emptyList<String>(), picked("Ruf an: +41 79 123 45 67"))
        assertEquals(listOf("482913"), picked("Code 482913. Fragen? 061 831 00 00"))
    }

    @Test
    fun yearsAndAmountsStayPlain() {
        assertEquals(emptyList<String>(), picked("Meeting in 2026"))
        assertEquals(emptyList<String>(), picked("Total CHF 1299"))
        assertEquals(emptyList<String>(), picked("Total 1299 CHF"))
        assertEquals(emptyList<String>(), picked("Paid €1500"))
    }

    @Test
    fun popUpCopiesWhatTheChatUnderlines() {
        val texts = listOf(
            "Ihr Bestätigungscode lautet 482913", "Hello 34343 it is in 4310 Rheinfelden",
            "Call me at 079 123 45 67", "OTP: 482 913", "1234", "Your code: 7788",
        )
        for (t in texts) {
            val chat = OtpDetector.findRanges(t, "CH").firstOrNull()
                ?.let { t.substring(it).filter(Char::isLetterOrDigit) }
            assertEquals(t, chat, OtpNotificationPolicy.codeOf(t, "CH"))
        }
        assertNull(OtpNotificationPolicy.codeOf("Hello 34343 it is in 4310 Rheinfelden", "CH"))
    }
}
