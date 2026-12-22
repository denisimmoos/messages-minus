package com.redpantyhose.messages_minus.sms

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.redpantyhose.messages_minus.MessagesApplication
import com.redpantyhose.messages_minus.data.SimSelection
import java.util.concurrent.TimeUnit

/**
 * Outgoing MMS that could not leave because mobile data was off. Each is sent
 * again in the background and when the app opens, and fails after a day.
 */
internal object DeferredMms {
    private const val PREFS = "mms_deferred_sends"
    private const val WORK_NAME = "messages-mms-deferred-sends"
    private const val FIRST_RETRY_MINUTES = 15L
    val GIVE_UP_AFTER_MS: Long = TimeUnit.HOURS.toMillis(24)

    /** [waiting] is false while an attempt is with the platform, so the same message is not handed over twice. */
    data class Entry(val since: Long, val waiting: Boolean) {
        fun encode(): String = "$since:$waiting"

        companion object {
            fun decode(text: String): Entry? {
                val since = text.substringBefore(':').toLongOrNull() ?: return null
                return Entry(since, text.substringAfter(':', "true").toBoolean())
            }
        }
    }

    enum class Step { SEND, WAIT, GIVE_UP }

    fun step(entry: Entry, now: Long): Step = when {
        now - entry.since >= GIVE_UP_AFTER_MS -> Step.GIVE_UP
        entry.waiting -> Step.SEND
        else -> Step.WAIT
    }

    /** The first refusal sets the deadline; later ones keep it. */
    fun deferred(previous: Entry?, now: Long): Entry = Entry(previous?.since ?: now, waiting = true)

    @Synchronized
    fun defer(context: Context, messageId: Long) {
        put(context, messageId, deferred(entries(context)[messageId], System.currentTimeMillis()))
        val request = OneTimeWorkRequestBuilder<DeferredMmsWorker>()
            .setInitialDelay(FIRST_RETRY_MINUTES, TimeUnit.MINUTES)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, FIRST_RETRY_MINUTES, TimeUnit.MINUTES)
            .build()
        // KEEP: a repeated refusal must not reset the backoff.
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    @Synchronized
    fun forget(context: Context, messageId: Long) {
        prefs(context).edit().remove(messageId.toString()).commit()
    }

    /** Tries every waiting message once. Returns whether any is still unsettled. */
    suspend fun resendWaiting(context: Context): Boolean {
        val repo = (context.applicationContext as MessagesApplication).repository
        for (id in entries(context).keys) {
            val message = repo.messageByIdSuspend(id)
            if (message == null || message.status != "sending") {
                forget(context, id)
                continue
            }
            when (claim(context, id)) {
                Step.WAIT -> Unit
                Step.GIVE_UP -> {
                    forget(context, id)
                    MessageResend.fail(context, message)
                }
                Step.SEND -> {
                    val subId = SimSelection.effectiveForContext(message.subId, context)
                    if (!MessageResend.handOff(context, message, subId)) {
                        forget(context, id)
                        MessageResend.fail(context, message)
                    }
                }
            }
        }
        return entries(context).isNotEmpty()
    }

    /** Takes [messageId] for one attempt; a second caller at the same moment is told to wait. */
    @Synchronized
    private fun claim(context: Context, messageId: Long): Step {
        val entry = entries(context)[messageId] ?: return Step.WAIT
        val step = step(entry, System.currentTimeMillis())
        if (step == Step.SEND) put(context, messageId, entry.copy(waiting = false))
        return step
    }

    private fun entries(context: Context): Map<Long, Entry> =
        prefs(context).all.mapNotNull { (key, value) ->
            val id = key.toLongOrNull() ?: return@mapNotNull null
            Entry.decode(value.toString())?.let { id to it }
        }.toMap()

    private fun put(context: Context, messageId: Long, entry: Entry) {
        prefs(context).edit().putString(messageId.toString(), entry.encode()).commit()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

class DeferredMmsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        if (DeferredMms.resendWaiting(applicationContext)) Result.retry() else Result.success()
    } catch (t: Throwable) {
        Log.w("DeferredMms", "could not send a waiting MMS again", t)
        Result.retry()
    }
}
