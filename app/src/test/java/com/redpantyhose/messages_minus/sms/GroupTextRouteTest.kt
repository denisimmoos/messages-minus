package com.redpantyhose.messages_minus.sms

import com.redpantyhose.messages_minus.data.Message
import com.redpantyhose.messages_minus.data.MmsConfig
import com.redpantyhose.messages_minus.data.MmsSupport
import com.redpantyhose.messages_minus.data.SimMmsCheck
import com.redpantyhose.messages_minus.mms.net.CarrierProfile
import com.redpantyhose.messages_minus.mms.net.MapCarrierValues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A group text on a SIM without MMS failed for the whole group instead of leaving as SMS. */
class GroupTextRouteTest {
    private fun sim(mccMnc: String?, carrierMms: Boolean? = true) = SimMmsCheck(
        subscriptionId = 1, slotIndex = 0, carrierName = null, number = null, callingCode = null, region = null,
        mmsEnabledByCarrier = carrierMms, maxMessageBytes = MmsConfig.DEFAULT_MAX_MESSAGE_SIZE, mccMnc = mccMnc
    )

    // What the send path reads on a SIM whose carrier says nothing about group MMS.
    private val silentCarrier = CarrierProfile(MapCarrierValues(emptyMap()), MapCarrierValues(emptyMap()))

    private fun asMms(check: SimMmsCheck?, operator: String?, people: Int = 3) =
        GroupTextRoute.asMms(people, silentCarrier.groupMmsEnabled(), check, operator)

    @Test
    fun `a Swiss SIM sends a group text as SMS although its carrier allows group MMS`() {
        assertTrue(silentCarrier.groupMmsEnabled())
        for (network in listOf("22801", "22802", "22803")) assertFalse(network, asMms(sim(network), network))
    }

    @Test
    fun `without access to the SIM list the network code decides`() {
        assertFalse(asMms(null, "22801"))
        assertTrue(asMms(null, "26201"))
    }

    @Test
    fun `a carrier with MMS off gets SMS, others keep the group MMS`() {
        assertFalse(asMms(sim("26201", carrierMms = false), "26201"))
        assertTrue(asMms(sim("26201"), "26201"))
        assertTrue("an unknown config still tries", asMms(sim("26201", carrierMms = null), "26201"))
        assertFalse("one person", asMms(sim("26201"), "26201", people = 1))
    }

    @Test
    fun `Retry on a failed group MMS goes out as SMS there`() {
        val failed = Message(
            1, 1, "Hi all", 0L, true, "failed", transport = MmsSupport.TRANSPORT_MMS
        )
        val shape = MessageResend.shapeOf(failed, 3, asMms(sim("22801"), "22801"))
        assertEquals(MessageResend.Shape.SMS, shape)
    }
}
