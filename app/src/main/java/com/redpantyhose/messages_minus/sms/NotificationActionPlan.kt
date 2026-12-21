package com.redpantyhose.messages_minus.sms

/**
 * Which buttons a message notification carries, in order (#11). Android shows
 * at most three, so a button that does not fit is left out here instead of
 * being dropped silently by the system. Reply and Mark read have no switch
 * (#36): they always show when there is room.
 */
object NotificationActionPlan {

    enum class Action { COPY_CODE, COPY, REPLY, MARK_READ }

    /** The most buttons Android draws on a notification. */
    const val MAX_ACTIONS = 3

    fun actions(
        hasCode: Boolean,
        canCopy: Boolean,
        canReply: Boolean
    ): List<Action> = listOfNotNull(
        Action.COPY_CODE.takeIf { hasCode },
        Action.COPY.takeIf { canCopy },
        Action.REPLY.takeIf { canReply },
        Action.MARK_READ
    ).take(MAX_ACTIONS)
}
