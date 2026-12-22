package com.redpantyhose.messages_minus.sms

import com.redpantyhose.messages_minus.data.MmsShutdown
import com.redpantyhose.messages_minus.data.SimMmsCheck

/**
 * Whether a text to several people leaves as one group MMS or as one SMS each.
 *
 * As one MMS everyone sees the group (#448), but only where the SIM can send
 * MMS at all. A network that switched it off often still allows group MMS in
 * its carrier config, so that flag alone let every group text fail.
 */
internal object GroupTextRoute {
    fun asMms(recipients: Int, carrierAllowsGroupMms: Boolean, sim: SimMmsCheck?, simOperator: String?): Boolean =
        recipients > 1 && carrierAllowsGroupMms && sim?.canSendMedia != false && !MmsShutdown.covers(simOperator)
}
