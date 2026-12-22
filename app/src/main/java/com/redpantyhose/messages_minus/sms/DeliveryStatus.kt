package com.redpantyhose.messages_minus.sms

import android.content.Intent
import android.telephony.SmsMessage

/**
 * What a delivery report says. The broadcast that carries it always reports
 * success: the answer is in the report's own status, whose layout differs
 * between GSM and CDMA.
 */
internal object DeliveryStatus {

    enum class Report { DELIVERED, PENDING, FAILED }

    fun of(status: Int, format: String?): Report =
        if (format == SmsMessage.FORMAT_3GPP2) {
            // Error class in bits 24-25: 0 none, 2 temporary, 3 permanent.
            when ((status ushr 24) and 0x3) {
                0 -> Report.DELIVERED
                2 -> Report.PENDING
                else -> Report.FAILED
            }
        } else {
            // TP-Status: below 0x20 delivered, below 0x40 the network is still
            // trying, anything above means it has given up.
            when {
                (status and 0xFF) < 0x20 -> Report.DELIVERED
                (status and 0xFF) < 0x40 -> Report.PENDING
                else -> Report.FAILED
            }
        }

    /** Null when the broadcast carries no readable report. */
    fun fromIntent(intent: Intent): Report? = runCatching {
        val format = intent.getStringExtra("format")
        val message = SmsMessage.createFromPdu(intent.getByteArrayExtra("pdu"), format)
        of(message.status, format)
    }.getOrNull()
}
