package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A provider id is kept only when this phone's row behind it is the same message. */
class ProviderAdoptionTest {
    private val here = ProviderAdoption(
        sms = listOf(sms(10, 1_000, "hello"), sms(11, 2_000, "bye"), sms(12, 3_000, "twin"), sms(13, 3_000, "twin")),
        mmsDates = mapOf(5L to 50_000L)
    )

    private fun sms(id: Long, date: Long, body: String) =
        ProviderAdoption.Sms(id, date, isMe = false, bodyKey = ProviderAdoption.bodyKey(body))

    private fun row(key: Long, sysId: Long, date: Long, body: String) =
        ProviderAdoption.Row(key, sysId, date, isMe = false, bodyKey = ProviderAdoption.bodyKey(body))

    @Test
    fun anIdThatNamesAnotherMessageHereIsNotKept() {
        assertEquals(0L, here.sms(row(1, sysId = 10, date = 9_000, body = "from the old phone")))
        assertEquals(0L, here.sms(row(1, sysId = 9001, date = 9_000, body = "from the old phone")))
    }

    @Test
    fun theSamePhoneKeepsItsIds() {
        assertEquals(10L, here.sms(row(1, sysId = 10, date = 1_000, body = "hello")))
    }

    @Test
    fun aMessageAlreadyMirroredHereIsFoundByItsContent() {
        assertEquals(11L, here.sms(row(1, sysId = 9001, date = 2_000, body = "bye")))
    }

    @Test
    fun noRowIsHandedOutTwice() {
        val ids = here.allSms(
            listOf(row(1, 0, 3_000, "twin"), row(2, 0, 3_000, "twin"), row(3, 0, 3_000, "twin"))
        )
        assertEquals(setOf(12L, 13L), ids.values.toSet())
        assertEquals(2, ids.size)
    }

    @Test
    fun anUnreadableProviderAdoptsNothing() {
        val blind = ProviderAdoption(emptyList(), emptyMap())
        assertEquals(0L, blind.sms(row(1, 10, 1_000, "hello")))
        assertEquals(0L, blind.mms(5, 50_000, sameStore = false))
    }

    @Test
    fun theBackupsOriginIsToldFromItsMessages() {
        assertTrue(here.sameStore(listOf(row(1, 10, 1_000, "hello"), row(2, 11, 2_000, "bye"))))
        assertFalse(here.sameStore(listOf(row(1, 10, 1_000, "other"), row(2, 11, 2_000, "phone"))))
        assertFalse(here.sameStore(emptyList()))
    }

    @Test
    fun aPictureNeedsTheSamePhoneOrTheSameDate() {
        assertEquals(5L, here.mms(5, 0, sameStore = true))
        assertEquals(5L, here.mms(5, 50_500, sameStore = false))
        assertEquals(0L, here.mms(5, 900_000, sameStore = false))
        assertEquals(0L, here.mms(6, 50_000, sameStore = true))
    }

    @Test
    fun aStrangersPictureIsNotShown() {
        assertEquals("", ProviderAdoption.mediaUri("content://mms/part/7", sysId = 0))
        assertEquals("content://mms/part/7", ProviderAdoption.mediaUri("content://mms/part/7", sysId = 5))
        assertEquals("file:///own.jpg", ProviderAdoption.mediaUri("file:///own.jpg", sysId = 0))
    }
}
