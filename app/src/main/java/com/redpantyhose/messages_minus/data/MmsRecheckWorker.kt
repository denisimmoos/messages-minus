package com.redpantyhose.messages_minus.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.redpantyhose.messages_minus.sms.MmsDownloader
import com.redpantyhose.messages_minus.sms.MmsTrace

/**
 * Re-checks the carrier for an announced MMS that has not been fetched yet.
 *
 * Armed by [MmsRecheckScheduler] when a download cannot run (no data network) or
 * fails transiently, so the message is fetched even if the app is never opened
 * again. Retries on WorkManager's exponential backoff, capped so a device that
 * stays offline does not retry forever.
 */
class MmsRecheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext
        // requestPending reads the announced rows itself; its count is the
        // answer, so the provider is queried once per run, not twice.
        val pending = MmsDownloader.requestPending(app)
        if (pending == 0) {
            MmsTrace.i(TAG, "MMS re-check: nothing pending, stopping")
            return Result.success()
        }
        MmsTrace.i(TAG, "MMS re-check: $pending still pending")
        return if (runAttemptCount + 1 >= MAX_ATTEMPTS) {
            MmsTrace.i(TAG, "MMS re-check: retry budget spent, stopping")
            Result.success()
        } else {
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "MmsDownload"
        const val MAX_ATTEMPTS = 6
    }
}
