package com.redpantyhose.messages_minus.sms

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeliveryStatusTest {
    @Test
    fun aGsmReportIsReadByItsStatus() {
        assertEquals(DeliveryStatus.Report.DELIVERED, DeliveryStatus.of(0x00, "3gpp"))
        assertEquals(DeliveryStatus.Report.PENDING, DeliveryStatus.of(0x20, "3gpp"))
        assertEquals("unreachable, given up", DeliveryStatus.Report.FAILED, DeliveryStatus.of(0x41, "3gpp"))
        assertEquals(DeliveryStatus.Report.FAILED, DeliveryStatus.of(0x60, null))
    }

    @Test
    fun aCdmaReportIsReadByItsErrorClass() {
        assertEquals(DeliveryStatus.Report.DELIVERED, DeliveryStatus.of(0x0002_0000, "3gpp2"))
        assertEquals(DeliveryStatus.Report.PENDING, DeliveryStatus.of(0x0204_0000, "3gpp2"))
        assertEquals(DeliveryStatus.Report.FAILED, DeliveryStatus.of(0x0305_0000, "3gpp2"))
    }

    /** Android fills the report in; an immutable intent would drop it. */
    @Test
    fun theDeliveryIntentCanCarryTheReport() {
        val sms = File("src/main/java/com/redpantyhose/messages_minus/sms/SmsSupport.kt").readText()
        val intent = sms.substringAfter("fun partIntent(").substringBefore("if (parts.size <= 1)")
        assertTrue(intent.contains("if (delivered) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE"))
        assertTrue(
            "Android 14 refuses a mutable intent without a target",
            intent.contains("ComponentName(context, SmsStatusReceiver::class.java)")
        )
    }
}
