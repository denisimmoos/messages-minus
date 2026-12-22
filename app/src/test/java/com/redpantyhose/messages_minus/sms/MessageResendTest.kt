package com.redpantyhose.messages_minus.sms

import org.junit.Assert.assertEquals
import org.junit.Test

class MessageResendTest {
    private fun msg(type: String = "text", uri: String = "", transport: String = "sms") =
        com.redpantyhose.messages_minus.data.Message(1, 1, "hi", 0, true, "failed", type, uri, transport = transport)

    @Test
    fun aGroupTextStaysOneGroupMessage() {
        assertEquals(MessageResend.Shape.GROUP_TEXT, MessageResend.shapeOf(msg(transport = "mms"), recipients = 3))
        assertEquals(MessageResend.Shape.SMS, MessageResend.shapeOf(msg(), recipients = 3))
    }

    @Test
    fun aContactCardIsResentWithItsCard() {
        assertEquals(MessageResend.Shape.MEDIA, MessageResend.shapeOf(msg("contact", "content://mms/part/1"), 1))
        assertEquals(MessageResend.Shape.SMS, MessageResend.shapeOf(msg("image", ""), 1))
    }
}
