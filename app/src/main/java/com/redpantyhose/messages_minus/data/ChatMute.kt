package com.redpantyhose.messages_minus.data

/**
 * A chat's own mute (#5), stored as `conversations.muted_until`: 0 is not
 * muted, [ALWAYS] has no end, anything else is the epoch millis it ends at.
 * A muted chat still posts its notifications, silently.
 */
object ChatMute {
    const val OFF = 0L
    const val ALWAYS = Long.MAX_VALUE

    enum class Duration(val millis: Long) {
        HOUR(60 * 60_000L),
        EIGHT_HOURS(8 * 60 * 60_000L),
        WEEK(7 * 24 * 60 * 60_000L),
        ALWAYS(-1L)
    }

    val DEFAULT = Duration.EIGHT_HOURS

    fun until(duration: Duration, now: Long): Long =
        if (duration == Duration.ALWAYS) ALWAYS else now + duration.millis

    fun isMuted(mutedUntil: Long, now: Long): Boolean = mutedUntil > now

    /**
     * How long until a timed mute ends, so a page showing "Until 15:42" can
     * wake once at that moment instead of ticking. Null when there is
     * nothing to wait for: not muted, or muted with no end.
     */
    fun msUntilExpiry(mutedUntil: Long, now: Long): Long? =
        if (!isMuted(mutedUntil, now) || mutedUntil == ALWAYS) null else mutedUntil - now

    sealed interface Label {
        object Off : Label
        object Always : Label
        /** Ends today: show the time only. */
        data class UntilTime(val at: Long) : Label
        /** Ends on a later day: show the day too. */
        data class UntilDay(val at: Long) : Label
    }

    fun label(mutedUntil: Long, now: Long, sameDay: (Long, Long) -> Boolean): Label = when {
        !isMuted(mutedUntil, now) -> Label.Off
        mutedUntil == ALWAYS -> Label.Always
        sameDay(mutedUntil, now) -> Label.UntilTime(mutedUntil)
        else -> Label.UntilDay(mutedUntil)
    }

    enum class BulkAction { UNMUTE, CHOOSE }

    /** Select mode's button: unmutes when every selected chat is muted, otherwise asks for a time. */
    fun bulkAction(selectedMutedUntil: Collection<Long>, now: Long): BulkAction =
        if (selectedMutedUntil.isNotEmpty() && selectedMutedUntil.all { isMuted(it, now) }) {
            BulkAction.UNMUTE
        } else {
            BulkAction.CHOOSE
        }

    /** The time the dialog preselects: the default for an unmuted chat, else the closest match. */
    fun preselect(mutedUntil: Long, now: Long): Duration = when {
        !isMuted(mutedUntil, now) -> DEFAULT
        mutedUntil == ALWAYS -> Duration.ALWAYS
        else -> Duration.entries.filter { it != Duration.ALWAYS }
            .minBy { kotlin.math.abs(it.millis - (mutedUntil - now)) }
    }
}
