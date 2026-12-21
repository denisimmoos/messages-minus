package com.redpantyhose.messages_minus.data

/**
 * What a swipe or double-tap on one message bubble does (#33). Each of the
 * three gestures is configured on its own, like [SwipeAction] for chat rows.
 */
enum class MessageGestureAction(val storageValue: Int) {
    OFF(0),
    COPY(1),
    FORWARD(2),
    SHARE(3),
    ARCHIVE(4),
    TRASH(5),
    LOCK_UNLOCK(6),
    DETAILS(7);

    companion object {
        fun fromStorage(v: Int, fallback: MessageGestureAction): MessageGestureAction =
            entries.firstOrNull { it.storageValue == v } ?: fallback
    }
}

/** Whether a gesture's action can run on a given message, and if not, why. */
object MessageGestures {
    /** The same sides as the inbox swipe: left archives, right trashes. */
    val DEFAULT_SWIPE_LEFT = MessageGestureAction.ARCHIVE
    val DEFAULT_SWIPE_RIGHT = MessageGestureAction.TRASH
    val DEFAULT_DOUBLE_TAP = MessageGestureAction.SHARE

    enum class Outcome {
        /** Run the action. */
        RUN,
        /** Nothing happens and nothing is said: no action, or messages are being selected. */
        IGNORE,
        /** The message is locked: Trash and Archive never, Copy/Share/Forward while hidden. */
        LOCKED,
        /** Nothing to copy, share or forward. */
        EMPTY
    }

    fun outcome(
        action: MessageGestureAction,
        selecting: Boolean,
        locked: Boolean,
        hidden: Boolean,
        hasText: Boolean,
        hasMedia: Boolean
    ): Outcome = when {
        action == MessageGestureAction.OFF || selecting -> Outcome.IGNORE
        action == MessageGestureAction.TRASH || action == MessageGestureAction.ARCHIVE ->
            if (locked) Outcome.LOCKED else Outcome.RUN
        action == MessageGestureAction.COPY || action == MessageGestureAction.SHARE ->
            when {
                hidden -> Outcome.LOCKED
                !hasText -> Outcome.EMPTY
                else -> Outcome.RUN
            }
        action == MessageGestureAction.FORWARD ->
            when {
                hidden -> Outcome.LOCKED
                !hasText && !hasMedia -> Outcome.EMPTY
                else -> Outcome.RUN
            }
        else -> Outcome.RUN
    }

    /** Whether a swipe in a direction set to [action] may start at all. */
    fun swipeEnabled(action: MessageGestureAction, selecting: Boolean): Boolean =
        action != MessageGestureAction.OFF && !selecting
}
