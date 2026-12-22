package com.redpantyhose.messages_minus.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.redpantyhose.messages_minus.data.MmsSupport

/**
 * Receives the MMS notification-indication WAP push.
 *
 * The broadcast carries the raw `m-notification-ind` in its "data" extra and
 * nothing else: the platform does not file a message row for it when this app
 * is the default SMS app, so the notification has to be read and stored here
 * before there is anything for [MmsDownloader] to fetch. Every announced
 * message that was missed while the app was not the default handler is picked
 * up by the pending-row sweep that follows.
 */
class MmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Logged before the filter: a broadcast the app receives but does not
        // match is the difference between "the carrier never sent it" and "the
        // manifest filter never let it in", and that difference is invisible
        // anywhere else.
        MmsTrace.i("MmsDownload", "WAP push broadcast: action=${intent.action} type=${intent.type}")
        if (!MmsSupport.isMmsWapPush(intent.action, intent.type)) return
        val data = intent.getByteArrayExtra("data")
        // Same four-key extraction as SMS: platforms variously carry the
        // subscription under different extras, and a WAP push that only
        // checked "subscription" filed dual-SIM MMS against the default SIM.
        val subscriptionId = SubscriptionIdExtractor.fromIntent(intent)
        val app = context.applicationContext
        // The default SMS app has to survive every incoming broadcast.
        finishInBackground(
            context, "mms-notification",
            onError = { MmsTrace.w("MmsDownload", "incoming MMS notification failed", it) }
        ) {
            MmsDownloader.onWapPush(app, data, subscriptionId)
        }
    }
}
