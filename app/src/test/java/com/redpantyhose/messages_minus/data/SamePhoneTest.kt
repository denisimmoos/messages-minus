package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SamePhoneTest {
    @Test
    fun sevenEqualDigitsAreNotTheSameNumber() {
        assertFalse(ContactLookup.samePhone("+41791234567", "+41781234567"))
        assertTrue(ContactLookup.samePhone("+41791234567", "+41 79 123 45 67"))
    }
}
