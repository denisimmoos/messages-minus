package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.CopyConfig
import com.redpantyhose.messages_minus.data.OtpRule
import com.redpantyhose.messages_minus.data.OwnPattern
import com.redpantyhose.messages_minus.sms.OtpNotificationPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** #3: built-in rules can be switched off, new built-ins, and own patterns. */
class OtpRulesTest {

    private fun copy(body: String, config: CopyConfig = CopyConfig()) = OtpNotificationPolicy.codeOf(body, "CH", config)
    private fun off(vararg rules: OtpRule) = CopyConfig(otpOff = rules.toSet())

    @Test
    fun googleCodeCopiesOnlyTheDigits() {
        assertEquals("752913", copy("G-752913 is your Google verification code"))
    }

    @Test
    fun mTanWithSuffixCopiesAllDigits() {
        assertEquals("482155", copy("Ihr mTAN für die Zahlung an CHF 120.00 ist 4821-55"))
    }

    @Test
    fun letterCodeWithDashNeedsAKeyword() {
        assertEquals("X7K9P2", copy("Your verification code: X7K-9P2"))
        assertNull(copy("Meet at gate B12-C3"))
    }

    @Test
    fun aSwitchedOffRuleNoLongerMatches() {
        assertEquals("1234", copy("1234"))
        assertNull(copy("1234", off(OtpRule.LONE_NUMBER)))
        assertEquals("7788", copy("Your code: 7788"))
        assertNull(copy("Your code: 7788", off(OtpRule.WEAK_BEFORE, OtpRule.LONE_NUMBER)))
    }

    @Test
    fun everyRuleHasItsPatternsToShow() {
        for (rule in OtpRule.entries) {
            val patterns = OtpDetector.patternsOf(rule)
            assertTrue(rule.name, patterns.isNotEmpty())
            patterns.forEach { Regex(it) }
            assertTrue(OtpDetector.shortPatternsOf(rule).all { it.length <= 200 })
        }
    }

    @Test
    fun ownPatternsComeFirstAndTheBracketedPartIsCopied() {
        val own = CopyConfig(own = listOf(OwnPattern(1, "Parking", "(?i)parkcode\\s+([A-Z0-9]{5})")))
        assertEquals("K7Q2M", copy("Parkcode K7Q2M, Zone 4310, OTP 482913", own))
        val body = "Parkcode K7Q2M"
        assertEquals(listOf("K7Q2M"), OtpDetector.findRanges(body, "CH", own).map { body.substring(it) })
    }

    @Test
    fun aDisabledOwnPatternIsIgnored() {
        val own = CopyConfig(own = listOf(OwnPattern(1, "Parking", "parkcode ([A-Z0-9]{5})", enabled = false)))
        assertNull(copy("parkcode K7Q2M and 1234 and 5678", own))
    }

    @Test
    fun foreignEuropeanNumbersAreNotTakenForALoneCode() {
        assertNull(copy("Rappelle-moi au 06 12 34 56 78"))
        assertNull(copy("Ruf mich an: 0151 23456789"))
        assertEquals("48291355", copy("Code 48291355"))
    }
}
