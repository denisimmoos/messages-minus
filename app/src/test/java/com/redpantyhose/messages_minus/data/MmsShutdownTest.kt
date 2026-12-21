package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Swiss carriers switched MMS off; pictures from the + tray must not fail silently there. */
class MmsShutdownTest {

    private fun check(mccMnc: String?, carrierMms: Boolean? = true) = SimMmsCheck(
        subscriptionId = 1,
        slotIndex = 0,
        carrierName = "Swisscom",
        number = null,
        callingCode = "+41",
        region = "CH",
        mmsEnabledByCarrier = carrierMms,
        maxMessageBytes = MmsConfig.DEFAULT_MAX_MESSAGE_SIZE,
        mccMnc = mccMnc
    )

    @Test
    fun swissNetworksAreShutDownWhateverTheConfigSays() {
        listOf("22801", "22802", "22803", "228 53").forEach {
            assertEquals(it, MmsVerdict.SHUT_DOWN, check(it, carrierMms = true).verdict)
            assertFalse(it, check(it).canSendMedia)
        }
    }

    @Test
    fun otherCountriesKeepTheCarrierVerdict() {
        assertEquals(MmsVerdict.SUPPORTED, check("26201").verdict)
        assertTrue(check("26201").canSendMedia)
        assertFalse(MmsShutdown.covers("22"))
        assertFalse(MmsShutdown.covers(null))
        assertFalse(MmsShutdown.covers("12280"))
    }

    @Test
    fun onlyADefiniteNoBlocksMedia() {
        assertFalse(check("26201", carrierMms = false).canSendMedia)
        assertTrue("an unreadable config still lets the send be tried", check("26201", carrierMms = null).canSendMedia)
    }
}
