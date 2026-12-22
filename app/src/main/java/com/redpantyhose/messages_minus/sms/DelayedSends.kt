package com.redpantyhose.messages_minus.sms

import android.content.Context
import com.redpantyhose.messages_minus.MessagesApplication
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Texts waiting out the "Delayed sending" countdown, one per chat.
 *
 * The countdown belongs to no screen: leaving the chat used to cancel it, and
 * the text silently stayed behind as a draft. Until it is sent the text is the
 * chat's draft, so a killed app loses nothing.
 */
internal object DelayedSends {

    data class Sent(val conversationId: Long, val text: String)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val jobs = ConcurrentHashMap<Long, Job>()

    private val _secondsLeft = MutableStateFlow<Map<Long, Int>>(emptyMap())
    /** Seconds left per chat; no entry means nothing is waiting there. */
    val secondsLeft: StateFlow<Map<Long, Int>> = _secondsLeft.asStateFlow()

    private val _sent = MutableSharedFlow<Sent>(extraBufferCapacity = 8)
    /** Texts that just left, for an open composer to drop. */
    val sent: SharedFlow<Sent> = _sent.asSharedFlow()

    fun start(context: Context, conversationId: Long, text: String, subId: Int, seconds: Int) {
        val app = context.applicationContext as MessagesApplication
        cancel(conversationId)
        _secondsLeft.update { it + (conversationId to seconds) }
        jobs[conversationId] = scope.launch {
            for (left in seconds downTo 1) {
                _secondsLeft.update { it + (conversationId to left) }
                delay(1_000L)
            }
            // Out of the map first: from here on it can't be cancelled.
            jobs.remove(conversationId)
            _secondsLeft.update { it - conversationId }
            app.repository.dropSentDraft(conversationId, text)
            _sent.tryEmit(Sent(conversationId, text))
            ConversationSender.sendText(app, conversationId, text, subId) {
                NotificationHelper.playSentSound(app)
            }
        }
    }

    fun cancel(conversationId: Long) {
        jobs.remove(conversationId)?.cancel()
        _secondsLeft.update { it - conversationId }
    }

    /** What is left of a draft once [sent] has gone out: anything typed after it. */
    fun remainingDraft(draft: String, sent: String): String =
        if (draft.trimStart().startsWith(sent)) draft.trimStart().removePrefix(sent).trim() else draft
}
