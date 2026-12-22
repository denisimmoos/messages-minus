package com.redpantyhose.messages_minus.sms

import android.content.BroadcastReceiver
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Runs [work] on an IO thread after `onReceive` returns. The broadcast stays
 * open meanwhile, or the process could be reaped before the work lands, and
 * [wakeLockTag] also keeps the phone awake for it. A failure goes to [onError]
 * and never out of the receiver. The result code is only readable inside
 * `onReceive`, so take it before calling this.
 */
internal fun BroadcastReceiver.finishInBackground(
    context: Context,
    wakeLockTag: String? = null,
    onError: (Throwable) -> Unit,
    work: suspend () -> Unit
) {
    val pendingResult = goAsync()
    val wakeLock = wakeLockTag?.let { ReceiverWakeLock.acquire(context, it) }
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
            work()
        } catch (t: Throwable) {
            onError(t)
        } finally {
            wakeLock.safeRelease()
            pendingResult.finish()
        }
    }
}
