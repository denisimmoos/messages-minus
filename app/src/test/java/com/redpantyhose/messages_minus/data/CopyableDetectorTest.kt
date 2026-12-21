package com.redpantyhose.messages_minus.data

import com.redpantyhose.messages_minus.sms.OtpNotificationPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** #29: phone numbers, IBANs, tracking and flight numbers, and Copy automatically. */
class CopyableDetectorTest {

    private fun found(body: String, on: Set<CopyType> = CopyType.entries.toSet()) =
        CopyableDetector.find(body, "CH", on).map { it.type to it.value }

    @Test
    fun phoneNumbersCopyWithoutSpaces() {
        assertEquals(listOf(CopyType.PHONE to "0791234567"), found("Ruf mich an: 079 123 45 67"))
        assertEquals(listOf(CopyType.PHONE to "+41791234567"), found("Call +41 79 123 45 67"))
        assertEquals(listOf(CopyType.PHONE to "+33612345678"), found("Appelle +33 6 12 34 56 78"))
    }

    @Test
    fun europeanNationalNumbersNeedEightDigits() {
        assertEquals(listOf(CopyType.PHONE to "0612345678"), found("Rappelle-moi au 06 12 34 56 78"))
        assertEquals(emptyList<Pair<CopyType, String>>(), found("Hello 34343 it is in 4310 Rheinfelden"))
    }

    @Test
    fun aValidIbanCopiesWithoutSpaces() {
        assertEquals(listOf(CopyType.IBAN to "CH9300762011623852957"), found("Bitte an CH93 0076 2011 6238 5295 7 überweisen"))
        assertEquals(listOf(CopyType.IBAN to "DE89370400440532013000"), found("IBAN DE89 3704 0044 0532 0130 00"))
        assertTrue(found("CH93 0076 2011 6238 5295 8").none { it.first == CopyType.IBAN })
    }

    @Test
    fun trackingNumbers() {
        assertEquals(listOf(CopyType.TRACKING to "99.00.123456.12345678"), found("Sendung 99.00.123456.12345678 unterwegs"))
        assertEquals(listOf(CopyType.TRACKING to "RR123456785CH"), found("Track RR123456785CH"))
        assertTrue(found("Track RR123456786CH").none { it.first == CopyType.TRACKING })
        assertEquals(listOf(CopyType.TRACKING to "1Z999AA10123456784"), found("UPS 1Z999AA10123456784"))
        assertEquals(listOf(CopyType.TRACKING to "1234567890"), found("DHL Express: 1234567890"))
    }

    @Test
    fun flightNumbersNeedAFlightWord() {
        assertEquals(listOf(CopyType.FLIGHT to "LX1612"), found("Your flight LX 1612 boards at gate A52"))
        assertEquals(listOf(CopyType.FLIGHT to "EZS1234"), found("Flug EZS1234 verspätet"))
        assertTrue(found("Postcode CH 4310 Rheinfelden").none { it.first == CopyType.FLIGHT })
    }

    @Test
    fun switchedOffTypesAreNotFound() {
        assertEquals(emptyList<Pair<CopyType, String>>(), found("Call +41 79 123 45 67", setOf(CopyType.IBAN)))
    }

    @Test
    fun ibansAndTrackingNumbersAreNeverTakenForACode() {
        assertNull(OtpNotificationPolicy.codeOf("Bitte an CH93 0076 2011 6238 5295 7", "CH"))
        assertNull(OtpNotificationPolicy.codeOf("Sendung 99.00.123456.12345678", "CH"))
    }

    @Test
    fun autoCopyPicksTheCodeFirstThenTheOthers() {
        val cfg = CopyConfig(autoCopy = true)
        assertEquals("482913", CopyableDetector.autoCopyValue("Code 482913, Fragen? 079 123 45 67", "CH", cfg))
        assertEquals("CH9300762011623852957", CopyableDetector.autoCopyValue("Konto CH93 0076 2011 6238 5295 7, Tel 079 123 45 67", "CH", cfg))
        assertEquals("0791234567", CopyableDetector.autoCopyValue("Tel 079 123 45 67", "CH", cfg))
        assertNull(CopyableDetector.autoCopyValue("Tel 079 123 45 67", "CH", cfg.copy(types = emptySet())))
    }

    @Test
    fun autoCopyIsOffByDefaultAndNeverInPrivacyModeOrOnARepost() {
        assertFalse(CopyConfig().autoCopy)
        assertTrue(CopyableDetector.autoCopies(autoCopy = true, privacyMode = false, repost = false))
        assertFalse(CopyableDetector.autoCopies(autoCopy = false, privacyMode = false, repost = false))
        assertFalse(CopyableDetector.autoCopies(autoCopy = true, privacyMode = true, repost = false))
        assertFalse(CopyableDetector.autoCopies(autoCopy = true, privacyMode = false, repost = true))
    }

    @Test
    fun theNotificationCopiesAutomaticallyThroughThePolicy() {
        val src = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/sms/SmsSupport.kt") }
            .first { it.isFile }.readText()
        assertTrue(src.contains("CopyableDetector.autoCopies(copyConfig.autoCopy, privacyMode, silentRepost)"))
        assertTrue(src.contains("SensitiveClipboard.copySensitive(context, label, value)"))
    }

    @Test
    fun copyAutomaticallyRunsBeforeTheNotificationCanBeSkipped() {
        val src = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/sms/SmsSupport.kt") }
            .first { it.isFile }.readText()
        val show = src.substring(src.indexOf("    fun show("))
        val copy = show.indexOf("autoCopyNewText(context, from, body, silentRepost)")
        assertTrue(copy > 0)
        assertTrue("the open chat skip must come after the copy", copy < show.indexOf("skipForOpenThread"))
        assertTrue("notifications off must come after the copy", copy < show.indexOf("if (!canPost(context)) return"))
    }

    @Test
    fun everyTypeButPhoneShowsItsRegexes() {
        assertTrue(CopyableDetector.patternsOf(CopyType.PHONE).isEmpty())
        for (t in CopyType.entries - CopyType.PHONE) {
            assertTrue(CopyableDetector.patternsOf(t).isNotEmpty())
            CopyableDetector.patternsOf(t).forEach { Regex(it.second) }
        }
    }
}
