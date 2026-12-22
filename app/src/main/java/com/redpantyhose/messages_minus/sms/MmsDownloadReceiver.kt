package com.redpantyhose.messages_minus.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsManager
import android.util.Log

/** Runs when a requested MMS transfer finishes: import it, then notify. */
class MmsDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_DISMISS) {
            val rowId = intent.getLongExtra(EXTRA_MMS_ROW, -1L)
            MmsDownloader.dismissed(context.applicationContext, rowId)
            return
        }
        if (intent.action == ACTION_RETRY) {
            val rowId = intent.getLongExtra(EXTRA_MMS_ROW, -1L)
            MmsDownloadNotice.finish(context, rowId)
            finishInBackground(
                context, "mms-download-retry",
                onError = { Log.w("MmsDownload", "retry after failure failed: ${it.message}") }
            ) {
                MmsDownloader.retryFailed(context.applicationContext, rowId)
            }
            return
        }
        if (intent.action != ACTION_DOWNLOAD_COMPLETE) return
        val uri = intent.getStringExtra(EXTRA_MMS_URI)
        // Only valid on the receiver thread; the platform reports the transfer
        // result as the PendingResult result code.
        val resultCode = resultCode
        val httpStatus = intent.getIntExtra(SmsManager.EXTRA_MMS_HTTP_STATUS, 0)
        // The announcement row carries the line, and the message it turns into
        // has to keep it.
        val subscriptionId = intent.getIntExtra(EXTRA_MMS_SUBSCRIPTION, -1)
        MmsDownloadNotice.rowIdFrom(uri).takeIf { it > 0 }?.let { MmsDownloadNotice.finish(context, it) }
        finishInBackground(
            context, "mms-download",
            onError = { Log.w("MmsDownload", "import after download failed: ${it.message}") }
        ) {
            MmsDownloader.onComplete(
                context.applicationContext, uri, resultCode, httpStatus, subscriptionId,
            )
            if (resultCode != android.app.Activity.RESULT_OK) return@finishInBackground
            val repo = (context.applicationContext as com.redpantyhose.messages_minus.MessagesApplication).repository
            for (mms in repo.importDownloadedMms()) {
                NotificationHelper.show(
                    context, mms.address, mms.body, mms.imageUri, audio = mms.isAudio,
                    contact = mms.isContact, video = mms.isVideo,
                    conversationId = mms.conversationId,
                    subId = mms.subId
                )
            }
        }
    }

    companion object {
        const val ACTION_DOWNLOAD_COMPLETE = "com.redpantyhose.messages_minus.MMS_DOWNLOAD_COMPLETE"

        /** The failure notice's tap: the user asking for the message again. */
        const val ACTION_RETRY = "com.redpantyhose.messages_minus.MMS_DOWNLOAD_RETRY"

        /** The failure notice's swipe: the user is done with it. */
        const val ACTION_DISMISS = "com.redpantyhose.messages_minus.MMS_DOWNLOAD_DISMISS"
        private const val EXTRA_MMS_URI = "mms_uri"
        internal const val EXTRA_MMS_SUBSCRIPTION = "mms_subscription_id"
        internal const val EXTRA_MMS_ROW = "mms_row_id"
    }
}
